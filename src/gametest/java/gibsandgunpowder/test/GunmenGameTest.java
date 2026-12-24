package gibsandgunpowder.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import gibsandgunpowder.combat.Ballistics;
import gibsandgunpowder.mob.GunAttackGoal;
import gibsandgunpowder.mob.MobGunStats;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** The rules armed mobs play by, and how dangerous they are compared with vanilla. */
public class GunmenGameTest {
	private static final int PADDING = 24;
	/** One fight is mostly luck, so take the average of several. */
	private static final int FIGHTS = 5;
	private static final int FIGHT_TICKS = 400;
	/** An armed group may hurt a moving target this much more than the same number of crossbows. */
	private static final double TOUGHEST = 1.5;
	private static final Map<String, List<Double>> RESULTS = new TreeMap<>();

	/** One hurt on a target: when, how much, and by whom. */
	private record Hit(long tick, float damage, int shooter) {
	}

	private static final Map<UUID, List<Hit>> LOGS = new HashMap<>();

	static {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			List<Hit> log = LOGS.get(victim.getUUID());
			if (log != null) {
				log.add(new Hit(victim.level().getServer().getTickCount(), taken, source.getEntity() == null ? -1 : source.getEntity().getId()));
			}
		});
	}

	static void arena(GameTestHelper helper, int size) {
		// Tests run at a random place each time. Without this, mobs across a chunk border sometimes stand frozen.
		ChunkPos middle = ChunkPos.containing(helper.absolutePos(new BlockPos(4, 0, 4)));
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				helper.getLevel().setChunkForced(middle.x() + x, middle.z() + z, true);
			}
		}

		for (int x = -size; x <= size; x++) {
			for (int z = -size; z <= size; z++) {
				helper.setBlock(new BlockPos(4 + x, 0, 4 + z), Blocks.SMOOTH_STONE);
				// The framework walls its own small plot in with barriers, so clear those as well.
				boolean edge = Math.abs(x) == size || Math.abs(z) == size;
				for (int y = 1; y <= 4; y++) {
					helper.setBlock(new BlockPos(4 + x, y, 4 + z), edge && y <= 2 ? Blocks.GLASS : Blocks.AIR);
				}
			}
		}
	}

	private static Mob dummy(GameTestHelper helper, Vec3 at) {
		return dummy(helper, EntityTypes.VILLAGER, at);
	}

	/** Something that stands still, takes a thousand damage and keeps a record of it. */
	static Mob dummy(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
		Mob target = helper.spawn(type, at);
		target.setNoAi(true);
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
		target.setHealth(1000.0F);
		LOGS.put(target.getUUID(), new ArrayList<>());
		return target;
	}

	private static Pillager pillager(GameTestHelper helper, Vec3 at, Item weapon, LivingEntity target) {
		Pillager pillager = helper.spawn(EntityTypes.PILLAGER, at);
		pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
		pillager.setTarget(target);
		return pillager;
	}

	private static List<Hit> hits(LivingEntity target) {
		return LOGS.get(target.getUUID());
	}

	@GameTest(maxTicks = 420, setupTicks = 10, padding = PADDING)
	public void crowdsFireTogetherButEachOneRests(GameTestHelper helper) {
		arena(helper, 11);
		Mob target = dummy(helper, new Vec3(4.5, 1.0, 4.5));
		for (int i = 0; i < 10; i++) {
			double angle = Math.PI * 2.0 * i / 10.0;
			pillager(helper, new Vec3(4.5 + Math.cos(angle) * 7.0, 1.0, 4.5 + Math.sin(angle) * 7.0), ModItems.PISTOL, target);
		}

		helper.runAfterDelay(400, () -> {
			Map<Integer, Long> lastHit = new HashMap<>();
			boolean together = false;
			Hit previous = null;
			for (Hit hit : hits(target)) {
				Long before = lastHit.put(hit.shooter, hit.tick);
				helper.assertTrue(before == null || hit.tick - before >= GunAttackGoal.REST_TICKS + GunAttackGoal.WARNING_TICKS, "one gunman didn't rest or warn between shots");
				together |= previous != null && hit.shooter != previous.shooter && hit.tick - previous.tick < 10;
				previous = hit;
			}

			helper.assertTrue(together, "gunmen still wait for each other");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 220, setupTicks = 10, padding = PADDING)
	public void burstsAreQuickAndLimited(GameTestHelper helper) {
		arena(helper, 11);
		Mob target = dummy(helper, new Vec3(4.5, 1.0, 4.5));
		for (int i = 0; i < 4; i++) {
			pillager(helper, new Vec3(1.5 + i * 2.0, 1.0, 11.5), ModItems.SMG, target);
		}

		helper.runAfterDelay(200, () -> {
			helper.assertTrue(hits(target).size() >= 3, "SMG bursts landed only " + hits(target).size() + " bullets");
			Map<Integer, List<Hit>> byShooter = new HashMap<>();
			hits(target).forEach(hit -> byShooter.computeIfAbsent(hit.shooter, id -> new ArrayList<>()).add(hit));
			int quick = 0;
			for (List<Hit> hits : byShooter.values()) {
				float burst = 0.0F;
				for (int i = 0; i < hits.size(); i++) {
					boolean sameBurst = i > 0 && hits.get(i).tick - hits.get(i - 1).tick < GunAttackGoal.REST_TICKS;
					quick += sameBurst ? 1 : 0;
					burst = sameBurst ? burst + hits.get(i).damage : hits.get(i).damage;
					helper.assertTrue(burst <= 6.01F, "one burst took " + burst);
				}
			}

			helper.assertTrue(quick >= 2, "SMGs aren't firing bursts");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100, setupTicks = 10, padding = PADDING)
	public void hidingCancelsTheShot(GameTestHelper helper) {
		arena(helper, 11);
		Mob target = dummy(helper, new Vec3(4.5, 1.0, 1.5));
		Pillager gunman = pillager(helper, new Vec3(4.5, 1.0, 9.5), ModItems.PISTOL, target);
		long start = helper.getLevel().getServer().getTickCount();
		boolean[] hidden = {false};
		helper.onEachTick(() -> {
			// The moment it takes aim, put a wall in the way.
			if (!hidden[0] && helper.getLevel().getServer().getTickCount() - start > 5 && gunman.isAggressive()) {
				hidden[0] = true;
				for (int x = -6; x <= 14; x++) {
					for (int y = 1; y <= 4; y++) {
						helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
					}
				}
			}
		});
		helper.runAfterDelay(GunAttackGoal.WARNING_TICKS + 25, () -> {
			helper.assertTrue(hidden[0], "the gunman never took aim");
			helper.assertTrue(hits(target).isEmpty(), "shot through cover, or without a full warning");
			helper.succeed();
		});
	}

	@GameTest
	public void everyGunTakesTheRightHearts(GameTestHelper helper) {
		float[] expected = {1.0F, 2.0F, 4.0F, 1.0F, 2.0F, 0.0F};
		for (int i = 0; i < MobGunStats.all().size(); i++) {
			MobGunStats gun = MobGunStats.all().get(i);
			Mob target = dummy(helper, new Vec3(4.5, 1.0, 2.5));
			Pillager gunman = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new Vec3(4.5, 1.0, 3.8));
			float most = 0.0F;
			for (int shot = 0; shot < 30; shot++) {
				most = Math.max(most, Ballistics.fireFromMob(helper.getLevel(), gunman, target, target.getBoundingBox().getCenter(), gun, gun.turnLimit()));
			}

			helper.assertTrue(Math.abs(most - expected[i]) < 0.01F, gun.gun() + " took " + most + " half-hearts, not " + expected[i]);
			float refused = Ballistics.fireFromMob(helper.getLevel(), gunman, target, target.getBoundingBox().getCenter(), gun, 0.0F);
			helper.assertTrue(refused == 0.0F, gun.gun() + " went over its limit");
			target.discard();
			gunman.discard();
		}

		helper.succeed();
	}

	@GameTest
	public void gunmenDoNotShootEachOther(GameTestHelper helper) {
		Pillager front = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new Vec3(4.5, 1.0, 3.5));
		Pillager behind = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new Vec3(4.5, 1.0, 6.5));
		Mob target = dummy(helper, new Vec3(4.5, 1.0, 1.0));
		float dealt = 0.0F;
		for (int i = 0; i < 10; i++) {
			dealt += Ballistics.fireFromMob(helper.getLevel(), behind, target, target.getBoundingBox().getCenter(), MobGunStats.all().getFirst(), 1.0F);
		}

		helper.assertTrue(front.getHealth() == front.getMaxHealth() && dealt > 0.0F, "a pillager was shot by its friend");
		helper.succeed();
	}

	@SuppressWarnings("removal")
	@GameTest(maxTicks = 60)
	public void shieldsStopBullets(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(helper.absoluteVec(new Vec3(4.5, 1.0, 2.0)));
		player.setNoGravity(true);
		player.getAbilities().invulnerable = false;
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		Pillager gunman = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new Vec3(4.5, 1.0, 5.0));
		player.lookAt(EntityAnchorArgument.Anchor.EYES, gunman.getEyePosition());
		MobGunStats revolver = MobGunStats.all().get(1);
		Ballistics.fireFromMob(helper.getLevel(), gunman, player, player.getBoundingBox().getCenter(), revolver, 2.0F);
		float bare = player.getMaxHealth() - player.getHealth();
		player.setHealth(player.getMaxHealth());
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		player.startUsingItem(InteractionHand.OFF_HAND);
		// Stand-in players have no real connection to tick them, and a shield takes a moment to raise.
		for (int tick = 1; tick < 15; tick++) {
			helper.runAfterDelay(tick, player::doTick);
		}

		helper.runAfterDelay(15, () -> {
			for (int i = 0; i < 5; i++) {
				Ballistics.fireFromMob(helper.getLevel(), gunman, player, player.getBoundingBox().getCenter(), revolver, 2.0F);
			}

			float shielded = player.getMaxHealth() - player.getHealth();
			boolean blocking = player.isBlocking();
			player.connection.disconnect(Component.literal("test over"));
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.assertTrue(Math.abs(bare - 2.0F) < 0.01F, "a revolver took " + bare + " half-hearts from a player, not 2");
			helper.assertTrue(blocking && shielded == 0.0F, "blocking=" + blocking + " but bullets still took " + shielded);
			helper.succeed();
		});
	}

	@GameTest
	public void mobsLeaveGunsAlone(GameTestHelper helper) {
		for (var type : List.of(EntityTypes.ZOMBIE, EntityTypes.PIGLIN, EntityTypes.SKELETON, EntityTypes.PILLAGER)) {
			Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(2, 1, 2));
			helper.assertTrue(!mob.wantsToPickUp(helper.getLevel(), new ItemStack(ModItems.PISTOL)), type + " would pick up a gun");
			mob.discard();
		}

		helper.succeed();
	}

	// The next four measure the same 20-second fight, so the numbers can be compared.

	@GameTest(maxTicks = FIGHTS * FIGHT_TICKS + 60, setupTicks = 10, padding = PADDING + 8)
	public void fightCrossbowsStandingStill(GameTestHelper helper) {
		this.fight(helper, "crossbows, standing", false, false);
	}

	@GameTest(maxTicks = FIGHTS * FIGHT_TICKS + 60, setupTicks = 10, padding = PADDING + 8)
	public void fightCrossbowsStrafing(GameTestHelper helper) {
		this.fight(helper, "crossbows, strafing", false, true);
	}

	@GameTest(maxTicks = FIGHTS * FIGHT_TICKS + 60, setupTicks = 10, padding = PADDING + 8)
	public void fightGunmenStandingStill(GameTestHelper helper) {
		this.fight(helper, "half armed, standing", true, false);
	}

	@GameTest(maxTicks = FIGHTS * FIGHT_TICKS + 60, setupTicks = 10, padding = PADDING + 8)
	public void fightGunmenStrafing(GameTestHelper helper) {
		this.fight(helper, "half armed, strafing", true, true);
	}

	private void fight(GameTestHelper helper, String name, boolean armed, boolean strafing) {
		arena(helper, 15);
		Mob target = dummy(helper, new Vec3(4.5, 1.0, 0.5));
		Vec3 home = target.position();
		List<Pillager> group = new ArrayList<>();
		int[] tick = {0};
		helper.onEachTick(() -> {
			int round = tick[0] / FIGHT_TICKS;
			if (tick[0] % FIGHT_TICKS == 0 && round <= FIGHTS) {
				if (round > 0) {
					double hearts = (target.getMaxHealth() - target.getHealth()) / 2.0;
					RESULTS.computeIfAbsent(name, key -> new ArrayList<>()).add(hearts);
					group.forEach(Pillager::discard);
					group.clear();
					target.setHealth(target.getMaxHealth());
				}

				if (round == FIGHTS) {
					this.compareFights(helper);
					helper.succeed();
				} else {
					for (int i = 0; i < 8; i++) {
						Item weapon = armed && i % 2 == 0 ? i % 4 == 0 ? ModItems.PISTOL : ModItems.SMG : Items.CROSSBOW;
						group.add(pillager(helper, new Vec3(-0.5 + i * 1.4, 1.0, 10.5), weapon, target));
					}
				}
			}

			tick[0]++;
			if (strafing) {
				// Back and forth at walking speed, 5 blocks each way.
				double along = Math.abs((tick[0] * 0.216 + 5.0) % 20.0 - 10.0) - 5.0;
				target.setPos(home.add(along, 0.0, 0.0));
			}
		});
	}

	private void compareFights(GameTestHelper helper) {
		if (RESULTS.size() < 4 || RESULTS.values().stream().anyMatch(fights -> fights.size() < FIGHTS)) {
			return;
		}

		Map<String, Double> averages = new TreeMap<>();
		RESULTS.forEach((name, fights) -> averages.put(name, fights.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
		System.out.println("FIGHT average hearts lost in 20 seconds to a group of eight: " + averages);
		double ratio = averages.get("half armed, strafing") / averages.get("crossbows, strafing");
		helper.assertTrue(ratio <= TOUGHEST, "armed groups do " + ratio + " times the damage of crossbows to a moving target");
	}
}
