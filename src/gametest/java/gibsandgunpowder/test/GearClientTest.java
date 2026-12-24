package gibsandgunpowder.test;

import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import gibsandgunpowder.client.AimWarnings;
import gibsandgunpowder.client.GunFeel;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.illager.Pillager;

/** Photographs the tactical gear and the gunmen. */
@SuppressWarnings("UnstableApiUsage")
public class GearClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (TestFilter.skips(this)) {
			return;
		}

		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	context.getInput().resizeWindow(1600, 900);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("time set noon");
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 100.5 100.3 100.6 0 8");
			context.waitTicks(20);
			server.runCommand("fill 85 99 95 116 99 110 minecraft:smooth_stone");
			server.runCommand("fill 85 100 107 116 107 107 minecraft:light_gray_concrete");
			model(server, 103.0, 205, "tactical_helmet", true);
			model(server, 101.4, 205, "tactical_helmet_goggles[gibs_and_gunpowder:goggles_on={}]", true);
			model(server, 99.6, 155, "night_vision_goggles[gibs_and_gunpowder:goggles_on={}]", false);
			model(server, 98.0, 155, "night_vision_goggles", false);
			context.getInput().pressKey(InputConstants.KEY_F1);
			context.waitTicks(40);
			context.takeScreenshot("gear-worn");
			server.runCommand("time set midnight");
			context.waitTicks(20);
			context.takeScreenshot("gear-night");
			context.getInput().pressKey(InputConstants.KEY_F1);

			server.runCommand("gamemode survival @a");
			String[] icons = {"tactical_helmet", "tactical_helmet_goggles", "tactical_vest", "tactical_trousers", "tactical_boots", "tactical_plating", "night_vision_goggles"};
			for (int i = 0; i < icons.length; i++) {
				server.runCommand("item replace entity @p hotbar." + i + " with gibs_and_gunpowder:" + icons[i]);
			}

			context.waitTicks(10);
			context.takeScreenshot("gear-icons");
			this.goggles(context, server);
			this.gunmen(context, game, server);
		}
	}

	private static void model(TestServerContext server, double x, int yaw, String head, boolean armour) {
		String tag = "model" + Math.round(x * 10.0);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:mannequin %.2f 100 103.0 {Rotation:[%df,0f],Tags:[\"%s\"]}", x, yaw, tag));
		server.runCommand("item replace entity @e[tag=" + tag + "] armor.head with gibs_and_gunpowder:" + head);
		if (armour) {
			server.runCommand("item replace entity @e[tag=" + tag + "] armor.chest with gibs_and_gunpowder:tactical_vest");
			server.runCommand("item replace entity @e[tag=" + tag + "] armor.legs with gibs_and_gunpowder:tactical_trousers");
			server.runCommand("item replace entity @e[tag=" + tag + "] armor.feet with gibs_and_gunpowder:tactical_boots");
		}
	}

	private static boolean hasNightVision(TestServerContext server) {
		return server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().hasEffect(MobEffects.NIGHT_VISION));
	}

	/** Switches the goggles on and off with the real key. */
	private void goggles(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @p armor.head with gibs_and_gunpowder:night_vision_goggles");
		context.waitTicks(10);
		context.takeScreenshot("goggles-view-off");
		check(!hasNightVision(server), "goggles worked before they were switched on");
		context.getInput().pressKey(InputConstants.KEY_N);
		context.waitTicks(20);
		check(hasNightVision(server), "goggles didn't switch on");
		context.takeScreenshot("goggles-view-on");
		context.getInput().pressKey(InputConstants.KEY_N);
		context.waitTicks(10);
		check(!hasNightVision(server), "goggles didn't switch off");
		server.runCommand("item replace entity @p armor.head with minecraft:air");
		server.runCommand("clear @p");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static boolean seesGunfire(Minecraft minecraft) {
		return minecraft.level.getEntitiesOfClass(Pillager.class, minecraft.player.getBoundingBox().inflate(40.0)).stream().anyMatch(gunman -> GunFeel.lastShot(gunman) > 0L);
	}

	private void gunmen(ClientGameTestContext context, TestSingleplayerContext game, TestServerContext server) {
		server.runCommand("execute as @p run gibs testroom gunmen");
		server.runCommand("effect give @a minecraft:resistance infinite 4 true");
		context.getInput().lookAt(0.0F, 0.0F);
		game.getConnection().waitForChunksRender();
		boolean aimed = false;
		boolean fired = false;
		for (int tick = 0; tick < 400 && !(aimed && fired); tick++) {
			context.waitTick();
			if (!aimed && context.computeOnClient(minecraft -> AimWarnings.isAnyoneAiming())) {
				aimed = true;
				context.waitTicks(4);
				context.takeScreenshot("gunman-warning");
			}

			if (!fired && context.computeOnClient(GearClientTest::seesGunfire)) {
				fired = true;
				context.takeScreenshot("gunman-firing");
			}
		}

		if (!aimed || !fired) {
			throw new AssertionError("gunmen in the test room: aimed=" + aimed + " fired=" + fired);
		}

		server.runCommand("execute as @p run gibs testroom dark");
		context.waitTicks(60);
		for (int tick = 0; tick < 400 && !context.computeOnClient(minecraft -> AimWarnings.isAnyoneAiming()); tick++) {
			context.waitTick();
		}

		context.waitTicks(4);
		context.takeScreenshot("gunman-dark");
		server.runCommand("execute as @p run gibs testroom piglins");
		context.getInput().lookAt(0.0F, 0.0F);
		context.waitTicks(20);
		for (int tick = 0; tick < 400 && !context.computeOnClient(minecraft -> AimWarnings.isAnyoneAiming()); tick++) {
			context.waitTick();
		}

		context.waitTicks(4);
		check(context.computeOnClient(minecraft -> AimWarnings.isAnyoneAiming()), "no piglin took aim");
		context.takeScreenshot("piglins");
		server.runCommand("execute as @p run gibs testroom leave");
		context.getInput().resizeWindow(854, 480);
	}
}
