package gibsandgunpowder.test;

import com.mojang.blaze3d.platform.InputConstants;
import gibsandgunpowder.client.gore.GoreManager;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Kills the middle one of three zombies with headshots, using real key presses, then tries recoil and reloading. */
@SuppressWarnings("UnstableApiUsage")
public class PistolClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (TestFilter.skips(this)) {
			return;
		}

		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("time set midnight");
			server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
			for (int x = -1; x <= 1; x++) {
				server.runCommand("execute at @p run summon minecraft:zombie ~" + x * 1.4 + " ~ ~4 {NoAI:1b,PersistenceRequired:1b,IsBaby:0b,Rotation:[180f,0f]}");
			}

			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				ItemStack pistol = new ItemStack(ModItems.PISTOL);
				GunItem.setLoaded(pistol, 12);
				player.setItemInHand(InteractionHand.MAIN_HAND, pistol);
			});
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("pistol-before");

			int shots = 0;
			while (living(server) == 3 && shots < 6) {
				// Pull the aim back down after the last shot's recoil, as a player would.
				context.getInput().lookAt(0.0F, 0.0F);
				context.waitTicks(2);
				context.getInput().pressKey(options -> options.keyAttack);
				context.waitTicks(6);
				shots++;
			}

			context.takeScreenshot("headshot-kill");
			context.waitTicks(40);
			context.takeScreenshot("headshot-after");
			int gibs = context.computeOnClient(minecraft -> GoreManager.gibCount());
			int splats = context.computeOnClient(minecraft -> GoreManager.splatCount());
			if (shots > 3 || living(server) != 2 || gibs != 0 || splats == 0) {
				throw new AssertionError("after " + shots + " shots: alive=" + living(server) + " gibs=" + gibs + " splats=" + splats);
			}

			holdingTheTriggerFiresOnce(context, server);
			recoilClimbsThenSettles(context, server);
			emptyGunWaitsForReload(context, server);
			reloadingUsesAmmo(context, server);
			context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(5);
			context.takeScreenshot("pistol-third-person");
		}
	}

	/** The pistol is semi-automatic, so one long press is one shot. */
	private static void holdingTheTriggerFiresOnce(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(minecraft -> GunItem.setLoaded(player(minecraft).getMainHandItem(), 12));
		context.getInput().holdKeyFor(options -> options.keyAttack, 20);
		context.waitTicks(5);
		int loaded = server.computeOnServer(minecraft -> GunItem.loaded(player(minecraft).getMainHandItem()));
		if (loaded != 11) {
			throw new AssertionError("held the trigger for a second and had " + loaded + " rounds left, not 11");
		}
	}

	private static void recoilClimbsThenSettles(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(minecraft -> GunItem.setLoaded(player(minecraft).getMainHandItem(), 12));
		context.getInput().lookAt(0.0F, 0.0F);
		context.waitTicks(30);
		float before = pitch(context);
		context.getInput().pressKey(options -> options.keyAttack);
		float peak = before;
		for (int tick = 0; tick < 8; tick++) {
			context.waitTick();
			if (tick == 0) {
				context.takeScreenshot("pistol-recoil");
			}

			peak = Math.min(peak, pitch(context));
		}

		context.waitTicks(30);
		float climbed = before - peak;
		float left = before - pitch(context);
		// A shot asks for about 7.5 degrees, and 65% of it should settle back.
		if (climbed < 3.5F || climbed > 8.7F || left < 1.8F || left > 3.6F || left >= climbed) {
			throw new AssertionError("recoil climbed " + climbed + " degrees and left " + left);
		}
	}

	private static float pitch(ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> minecraft.player.getXRot());
	}

	/** Firing an empty gun must click, not reload, even with spare ammo in the bag. */
	private static void emptyGunWaitsForReload(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(minecraft -> {
			GunItem.setLoaded(player(minecraft).getMainHandItem(), 1);
			player(minecraft).getInventory().add(new ItemStack(ModItems.LIGHT_ROUND, 20));
		});
		context.waitTicks(2);
		for (int i = 0; i < 3; i++) {
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(6);
		}

		context.takeScreenshot("pistol-empty");
		context.waitTicks(40);
		int loaded = server.computeOnServer(minecraft -> GunItem.loaded(player(minecraft).getMainHandItem()));
		int spare = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(ModItems.LIGHT_ROUND));
		server.runCommand("clear @a gibs_and_gunpowder:light_round");
		if (loaded != 0 || spare != 20) {
			throw new AssertionError("empty gun didn't wait for a reload: loaded=" + loaded + " spare=" + spare);
		}
	}

	private static void reloadingUsesAmmo(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(minecraft -> {
			GunItem.setLoaded(player(minecraft).getMainHandItem(), 9);
			player(minecraft).getInventory().add(new ItemStack(ModItems.LIGHT_ROUND, 5));
		});
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_R);
		context.waitTicks(13);
		context.takeScreenshot("pistol-reloading");
		context.waitTicks(22);
		int loaded = server.computeOnServer(minecraft -> GunItem.loaded(player(minecraft).getMainHandItem()));
		int spare = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(ModItems.LIGHT_ROUND));
		if (loaded != 12 || spare != 2) {
			throw new AssertionError("after reloading 9 + 5 rounds: loaded=" + loaded + " spare=" + spare);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static int living(TestServerContext server) {
		return server.computeOnServer(minecraft -> player(minecraft).level().getEntitiesOfClass(
				Zombie.class, AABB.ofSize(player(minecraft).position(), 32.0, 32.0, 32.0), Zombie::isAlive
		).size());
	}
}
