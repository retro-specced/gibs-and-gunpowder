package gibsandgunpowder.test;

import java.util.Locale;

import gibsandgunpowder.client.GunFeel;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Fires every gun with real key presses, and photographs it fired, aimed and held by someone else. */
@SuppressWarnings("UnstableApiUsage")
public class ArsenalClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (TestFilter.skips(this)) {
			return;
		}

		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("time set noon");
			server.runCommand("effect give @a minecraft:resistance infinite 4 true");
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
			game.getConnection().waitForChunksRender();
			for (GunItem gun : ModItems.GUNS) {
				this.tryGun(context, server, gun);
			}
		}
	}

	private void tryGun(ClientGameTestContext context, TestServerContext server, GunItem gun) {
		String name = BuiltInRegistries.ITEM.getKey(gun).getPath();
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ItemStack stack = new ItemStack(gun);
			GunItem.setLoaded(stack, gun.stats().clip());
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		});
		context.getInput().lookAt(0.0F, 0.0F);
		context.waitTicks(12);
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(gun.stats().spinUp() + 3);
		context.takeScreenshot("fire-" + name);
		context.waitTicks(3);
		if (gun == ModItems.ROCKET_LAUNCHER || gun == ModItems.CLUCK_CANNON) {
			context.takeScreenshot("flight-" + name);
		}

		context.getInput().releaseKey(options -> options.keyAttack);
		int loaded = server.computeOnServer(minecraft -> GunItem.loaded(minecraft.getPlayerList().getPlayers().getFirst().getMainHandItem()));
		if (loaded >= gun.stats().clip()) {
			throw new AssertionError(name + " didn't fire");
		}

		context.waitTicks(15);
		context.getInput().lookAt(0.0F, 0.0F);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(14);
		boolean aiming = context.computeOnClient(minecraft -> GunFeel.isAiming());
		boolean scoped = context.computeOnClient(minecraft -> minecraft.player.isScoping());
		if (gun.stats().canAim()) {
			context.takeScreenshot("aim-" + name);
		}

		context.getInput().releaseKey(options -> options.keyUse);
		if (aiming != gun.stats().canAim() || scoped != gun.stats().isScoped()) {
			throw new AssertionError(String.format(Locale.ROOT, "%s: aiming=%s scoped=%s", name, aiming, scoped));
		}

		context.waitTicks(4);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 40 0");
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(8);
		context.takeScreenshot("held-" + name);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
