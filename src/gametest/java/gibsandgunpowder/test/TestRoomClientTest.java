package gibsandgunpowder.test;

import java.util.List;

import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Visits the test room as a player would, and checks it cleans up after itself. */
@SuppressWarnings("UnstableApiUsage")
public class TestRoomClientTest implements FabricClientGameTest {
	private static final int MOBS = 19;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (TestFilter.skips(this)) {
			return;
		}

		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamemode survival @a");
			Vec3 before = server.computeOnServer(minecraft -> player(minecraft).position());
			server.runCommand("execute as @p run gibs testroom");
			context.waitTicks(10);
			game.getConnection().waitForChunksRender();
			context.waitTicks(10);
			context.takeScreenshot("testroom");
			check(server.computeOnServer(minecraft -> mobs(minecraft).size()) == MOBS, "wrong number of mobs");
			check(server.computeOnServer(minecraft -> ModItems.GUNS.stream().allMatch(gun -> player(minecraft).getInventory().countItem(gun) == 1)), "didn't get every gun");

			check(server.computeOnServer(TestRoomClientTest::chestHasEverything), "the chest is missing something");
			context.getInput().lookAt(-25.0F, 25.0F);
			context.waitTicks(5);
			context.takeScreenshot("testroom-chest");

			server.runOnServer(minecraft -> mobs(minecraft).forEach(mob -> mob.kill(player(minecraft).level())));
			context.waitTicks(40);
			check(server.computeOnServer(minecraft -> mobs(minecraft).size()) < MOBS, "mobs came back too soon");
			context.waitTicks(50);
			check(server.computeOnServer(minecraft -> mobs(minecraft).size()) >= MOBS, "mobs didn't come back");

			server.runCommand("execute as @p run gibs testroom awake");
			check(server.computeOnServer(minecraft -> mobs(minecraft).stream().noneMatch(Mob::isNoAi)), "mobs didn't wake up");
			server.runCommand("execute as @p run gibs testroom reset");
			server.runCommand("execute as @p run gibs testroom leave");
			context.waitTicks(5);
			ServerPlayer player = server.computeOnServer(TestRoomClientTest::player);
			check(player.position().distanceTo(before) < 1.0 && player.gameMode() == GameType.SURVIVAL, "didn't go back to where they were");
			check(server.computeOnServer(minecraft -> {
				int y = minecraft.overworld().getMaxY() - 20;
				return minecraft.overworld().getBlockState(new BlockPos(0, y, 0)).isAir() && mobs(minecraft).isEmpty()
						&& minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(0, y, 0, 33, y + 11, 56)).isEmpty();
			}), "room wasn't cleared away");
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("test room: " + message);
		}
	}

	private static boolean chestHasEverything(MinecraftServer server) {
		BlockPos pos = new BlockPos(19, server.overworld().getMaxY() - 19, 7);
		return server.overworld().getBlockEntity(pos) instanceof Container chest
				&& ModItems.GUNS.stream().allMatch(gun -> chest.countItem(gun) == 1) && ModItems.GEAR.stream().allMatch(gear -> chest.countItem(gear) == 1);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static List<Mob> mobs(MinecraftServer server) {
		int y = server.overworld().getMaxY() - 20;
		return server.overworld().getEntitiesOfClass(Mob.class, new AABB(0, y, 0, 33, y + 11, 56), Mob::isAlive);
	}
}
