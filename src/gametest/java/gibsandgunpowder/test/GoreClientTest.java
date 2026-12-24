package gibsandgunpowder.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gibsandgunpowder.client.gore.BodyParts;
import gibsandgunpowder.client.gore.GoreLevel;
import gibsandgunpowder.client.gore.GoreManager;
import gibsandgunpowder.combat.Headshots;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Bursts every kind of mob in the game, and keeps the table of head positions honest. */
@SuppressWarnings("UnstableApiUsage")
public class GoreClientTest implements FabricClientGameTest {
	/** Drawn in their own special way, so they bleed but don't come apart. */
	private static final List<String> NO_PIECES = List.of("minecraft:ender_dragon", "minecraft:player", "minecraft:mannequin");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (TestFilter.skips(this)) {
			return;
		}

		context.runOnClient(minecraft -> {
			minecraft.options.setCameraType(CameraType.FIRST_PERSON);
			GoreLevel.set(GoreLevel.COMICAL);
		});
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("time set noon");
			server.runCommand("effect give @a minecraft:resistance infinite 4 true");
			game.getConnection().waitForChunksRender();
			context.runOnClient(GoreClientTest::checkHeads);
			context.runOnClient(GoreClientTest::burstEverything);
			context.waitTicks(30);
			this.photographKills(context, server);
			this.checkSetting(context);
		}
	}

	private static List<LivingEntity> oneOfEach(Minecraft minecraft) {
		List<LivingEntity> mobs = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			if (type.create(minecraft.level, EntitySpawnReason.COMMAND) instanceof LivingEntity mob) {
				mob.setId(-1000 - mobs.size());
				mob.setPos(minecraft.player.position().add(0.0, 0.0, 8.0));
				mob.setYRot(0.0F);
				mob.setYBodyRot(0.0F);
				mob.setYHeadRot(0.0F);
				mobs.add(mob);
			}
		}

		mobs.add(minecraft.player);
		return mobs;
	}

	/** Measures where each mob's head is from its real model. The server uses a saved copy, which must match. */
	private static void checkHeads(Minecraft minecraft) {
		Map<String, String> measured = new TreeMap<>();
		List<String> headless = new ArrayList<>();
		for (LivingEntity mob : oneOfEach(minecraft)) {
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
			if (mob == minecraft.player) {
				mob.setYBodyRot(0.0F);
				mob.setYHeadRot(0.0F);
				mob.yBodyRotO = 0.0F;
				mob.yHeadRotO = 0.0F;
				mob.setXRot(0.0F);
				mob.xRotO = 0.0F;
			}

			if (minecraft.getEntityRenderDispatcher().getRenderer(mob) instanceof LivingEntityRenderer<?, ?, ?> renderer) {
				BodyParts.walk(renderer, mob, skin -> {
				}, (name, part, bounds, pose) -> {
					if (name.equals("head") || name.equals("center_head")) {
						measured.putIfAbsent(id, describe(bounds, pose));
					}
				});
			}

			if (!measured.containsKey(id)) {
				headless.add(id);
			}
		}

		StringBuilder json = new StringBuilder("{\n");
		measured.forEach((id, box) -> json.append(json.length() > 2 ? ",\n" : "").append("\t\"").append(id).append("\": ").append(box));
		json.append("\n}\n");
		System.out.println("GORE heads measured: " + measured.size() + ", none found: " + headless);
		try (InputStream saved = Headshots.class.getResourceAsStream("/head_boxes.json")) {
			Files.writeString(Path.of("head_boxes.json"), json);
			if (saved == null || !matches(new String(saved.readAllBytes(), StandardCharsets.UTF_8), json.toString())) {
				throw new AssertionError("head_boxes.json is out of date. Copy the new one from build/run/clientGameTest to src/main/resources");
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Some mobs bob about while idle, so allow a little movement. */
	private static boolean matches(String saved, String measured) {
		JsonObject before = JsonParser.parseString(saved).getAsJsonObject();
		JsonObject now = JsonParser.parseString(measured).getAsJsonObject();
		return before.keySet().equals(now.keySet()) && now.keySet().stream().allMatch(id -> {
			for (int i = 0; i < 4; i++) {
				if (Math.abs(before.getAsJsonArray(id).get(i).getAsDouble() - now.getAsJsonArray(id).get(i).getAsDouble()) > 0.08) {
					return false;
				}
			}

			return true;
		});
	}

	private static String describe(BodyParts.Bounds bounds, org.joml.Matrix4f pose) {
		Vector3f min = new Vector3f(Float.MAX_VALUE);
		Vector3f max = new Vector3f(-Float.MAX_VALUE);
		for (int corner = 0; corner < 8; corner++) {
			Vector3f point = new Vector3f(
					(corner & 1) == 0 ? bounds.min().x : bounds.max().x, (corner & 2) == 0 ? bounds.min().y : bounds.max().y, (corner & 4) == 0 ? bounds.min().z : bounds.max().z
			).div(16.0F);
			pose.transformPosition(point);
			min.min(point);
			max.max(point);
		}

		double halfWidth = Math.max(max.x - min.x, max.z - min.z) / 2.0;
		return String.format(Locale.ROOT, "[%.2f, %.2f, %.2f, %.2f]", (min.z + max.z) / 2.0 + 0.0, (min.y + max.y) / 2.0, halfWidth, (max.y - min.y) / 2.0).replace("-0.00", "0.00");
	}

	private static void burstEverything(Minecraft minecraft) {
		List<String> report = new ArrayList<>();
		List<String> whole = new ArrayList<>();
		for (LivingEntity mob : oneOfEach(minecraft)) {
			if (mob == minecraft.player) {
				continue;
			}

			String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
			int pieces = GoreManager.burst(minecraft.level, mob, new Vec3(0.0, 0.2, 0.5));
			report.add(id.substring(10) + "=" + pieces);
			if (pieces == 0 && !NO_PIECES.contains(id)) {
				whole.add(id);
			}
		}

		System.out.println("GORE pieces: " + report);
		if (!whole.isEmpty()) {
			throw new AssertionError("these didn't come apart: " + whole);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void hold(TestServerContext server, GunItem gun) {
		server.runOnServer(minecraft -> {
			ItemStack stack = new ItemStack(gun);
			GunItem.setLoaded(stack, gun.stats().clip());
			player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, stack);
		});
	}

	private void photographKills(ClientGameTestContext context, TestServerContext server) {
		// The scene is built around the player, because light only settles in chunks that are already loaded.
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 100.5 100 100.5 0 8");
		context.waitTicks(20);
		server.runCommand("fill 80 99 80 120 99 120 minecraft:smooth_stone");
		server.runCommand("fill 90 100 108 111 104 108 minecraft:white_concrete");
		server.runCommand("gamemode survival @a");
		context.waitTicks(40);
		String[] mobs = {"husk", "cow", "enderman", "creeper", "skeleton", "iron_golem"};
		for (String mob : mobs) {
			context.runOnClient(minecraft -> GoreLevel.set(GoreLevel.OFF));
			context.runOnClient(minecraft -> GoreLevel.set(GoreLevel.COMICAL));
			server.runCommand("summon minecraft:" + mob + " 100.5 100 105.5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
			hold(server, mob.equals("iron_golem") ? ModItems.ROCKET_LAUNCHER : ModItems.PUMP_SHOTGUN);
			// Close enough to death that whatever hits them is overkill.
			server.runCommand("execute as @e[type=" + mob + "] run data merge entity @s {Health:4f}");

			context.getInput().lookAt(0.0F, mob.equals("enderman") ? 0.0F : 9.0F);
			context.waitTicks(14);
			Entity target = context.computeOnClient(minecraft -> {
				for (Entity entity : minecraft.level.entitiesForRendering()) {
					if (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath().equals(mob)) {
						return entity;
					}
				}

				return null;
			});
			if (target == null) {
				throw new AssertionError("no " + mob + " to shoot");
			}

			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(mob.equals("iron_golem") ? 9 : 6);
			context.takeScreenshot("burst-" + mob);
			int gibs = context.computeOnClient(minecraft -> GoreManager.gibCount());
			context.waitTicks(30);
			context.takeScreenshot("burst-after-" + mob);
			if (gibs == 0) {
				throw new AssertionError(mob + " didn't burst");
			}

			server.runCommand("kill @e[type=!player]");
			context.waitTicks(3);
		}
	}

	private void checkSetting(ClientGameTestContext context) {
		context.runOnClient(minecraft -> {
			GoreLevel.set(GoreLevel.MILD);
			LivingEntity mob = oneOfEach(minecraft).getFirst();
			int pieces = GoreManager.burst(minecraft.level, mob, Vec3.ZERO);
			GoreLevel.set(GoreLevel.COMICAL);
			if (pieces != 0) {
				throw new AssertionError("mild gore still made gibs");
			}
		});
	}
}
