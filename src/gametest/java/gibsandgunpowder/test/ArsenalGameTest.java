package gibsandgunpowder.test;

import java.util.Collections;

import gibsandgunpowder.combat.Ballistics;
import gibsandgunpowder.combat.Blast;
import gibsandgunpowder.combat.Gore;
import gibsandgunpowder.combat.Headshots;
import gibsandgunpowder.gun.GunController;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.gun.GunStats;
import gibsandgunpowder.network.GorePayload;
import gibsandgunpowder.projectile.ChickenBomb;
import gibsandgunpowder.projectile.Grenade;
import gibsandgunpowder.projectile.Rocket;
import gibsandgunpowder.registry.ModEntities;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Behaviour that's particular to one weapon. */
public class ArsenalGameTest {
	/** Keeps explosions away from neighbouring tests, which run at the same time. */
	private static final int PADDING = 16;

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
			}
		}
	}

	@SuppressWarnings("removal")
	private static ServerPlayer holding(GameTestHelper helper, GunItem gun, int loaded) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(helper.absoluteVec(new Vec3(4.0, 1.0, 4.0)));
		player.setNoGravity(true);
		// Straight down, so stray bullets stay out of other tests.
		player.setXRot(90.0F);
		ItemStack stack = new ItemStack(gun);
		GunItem.setLoaded(stack, loaded);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		return player;
	}

	private static int loaded(ServerPlayer player) {
		return GunItem.loaded(player.getMainHandItem());
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		GunController.setTrigger(player, false);
		player.connection.disconnect(Component.literal("test over"));
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	private static void check(GameTestHelper helper, ServerPlayer player, boolean condition, String message) {
		if (!condition) {
			leave(helper, player);
		}

		helper.assertTrue(condition, message);
	}

	@GameTest(maxTicks = 40)
	public void automaticsKeepFiringAndTheRestDoNot(GameTestHelper helper) {
		floor(helper);
		this.fireRate(helper, ModItems.SMG, 10, 11);
		this.fireRate(helper, ModItems.ASSAULT_RIFLE, 7, 8);
		this.fireRate(helper, ModItems.REVOLVER, 1, 1);
		this.fireRate(helper, ModItems.PUMP_SHOTGUN, 1, 1);
		this.fireRate(helper, ModItems.SNIPER_RIFLE, 1, 1);
		helper.runAfterDelay(25, helper::succeed);
	}

	private void fireRate(GameTestHelper helper, GunItem gun, int least, int most) {
		int clip = gun.stats().clip();
		ServerPlayer player = holding(helper, gun, clip);
		GunController.setTrigger(player, true);
		helper.runAfterDelay(20, () -> {
			int fired = clip - loaded(player);
			check(helper, player, fired >= least && fired <= most, gun + " fired " + fired + " shots in a second");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 60)
	public void gatlingSpinsUpFirst(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = holding(helper, ModItems.GATLING_GUN, 200);
		GunController.setTrigger(player, true);
		helper.runAfterDelay(15, () -> check(helper, player, loaded(player) == 200, "gatling gun fired before it was up to speed"));
		helper.runAfterDelay(40, () -> {
			int fired = 200 - loaded(player);
			check(helper, player, fired >= 15 && fired <= 22, "gatling gun fired " + fired + " in its first second at speed");
			leave(helper, player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void shotgunLoadsShellsAndCanBeInterrupted(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = holding(helper, ModItems.PUMP_SHOTGUN, 0);
		GunController.requestReload(player);
		helper.runAfterDelay(26, () -> {
			check(helper, player, loaded(player) == 2, "had " + loaded(player) + " shells after 26 ticks, not 2");
			GunController.setTrigger(player, true);
			check(helper, player, loaded(player) == 1, "couldn't fire a half-loaded shotgun");
			GunController.setTrigger(player, false);
		});
		helper.runAfterDelay(70, () -> {
			check(helper, player, loaded(player) == 1, "firing didn't stop the reload");
			leave(helper, player);
			helper.succeed();
		});
	}

	@GameTest
	public void pelletsAddUp(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
		Mob target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 5));
		Vec3 from = shooter.getEyePosition();
		Vec3 direction = target.position().add(0.0, 0.8, 0.0).subtract(from).normalize();
		Ballistics.fireBullets(helper.getLevel(), shooter, from, Collections.nCopies(8, direction), GunStats.PUMP_SHOTGUN);
		float dealt = target.getMaxHealth() - target.getHealth();
		helper.assertTrue(Math.abs(dealt - 28.0F) < 0.01F, "eight pellets did " + dealt);
		helper.succeed();
	}

	@GameTest(padding = PADDING)
	public void rocketBreaksBlocks(GameTestHelper helper) {
		BlockPos wall = new BlockPos(4, 3, 7);
		helper.setBlock(wall, Blocks.STONE);
		Rocket rocket = new Rocket(ModEntities.ROCKET, helper.getLevel());
		rocket.setPos(helper.absoluteVec(new Vec3(4.5, 3.4, 1.0)));
		Vec3 path = helper.absoluteVec(new Vec3(4.5, 3.4, 7.0)).subtract(rocket.position());
		rocket.shoot(path.x, path.y, path.z, Rocket.SPEED, 0.0F);
		helper.getLevel().addFreshEntity(rocket);
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(rocket.isRemoved(), "rocket didn't explode");
			helper.assertBlockPresent(Blocks.AIR, wall);
			helper.succeed();
		});
	}

	@GameTest(padding = PADDING)
	public void mobExplosionsObeyMobGriefing(GameTestHelper helper) {
		BlockPos block = new BlockPos(4, 2, 4);
		helper.setBlock(block, Blocks.STONE);
		Mob mob = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(0, 1, 0));
		GameRules rules = helper.getLevel().getGameRules();
		boolean before = rules.get(GameRules.MOB_GRIEFING);
		// All in one tick, so no other test sees the changed rule.
		rules.set(GameRules.MOB_GRIEFING, false, helper.getLevel().getServer());
		this.explodeAt(helper, block, mob);
		boolean survived = helper.getBlockState(block).is(Blocks.STONE);
		rules.set(GameRules.MOB_GRIEFING, true, helper.getLevel().getServer());
		this.explodeAt(helper, block, mob);
		boolean destroyed = helper.getBlockState(block).isAir();
		rules.set(GameRules.MOB_GRIEFING, before, helper.getLevel().getServer());
		helper.assertTrue(survived, "a mob's rocket broke blocks with mobGriefing off");
		helper.assertTrue(destroyed, "a mob's rocket didn't break blocks with mobGriefing on");
		helper.succeed();
	}

	private void explodeAt(GameTestHelper helper, BlockPos block, Entity owner) {
		Rocket rocket = new Rocket(ModEntities.ROCKET, helper.getLevel());
		rocket.setPos(helper.absoluteVec(Vec3.atCenterOf(block).add(0.0, 0.8, 0.0)));
		Blast.explode(helper.getLevel(), rocket, owner, 3.5F);
	}

	@GameTest(maxTicks = 80, padding = PADDING)
	public void grenadeBouncesThenExplodes(GameTestHelper helper) {
		floor(helper);
		Grenade grenade = new Grenade(ModEntities.GRENADE, helper.getLevel());
		grenade.setPos(helper.absoluteVec(new Vec3(4.0, 4.0, 4.0)));
		helper.getLevel().addFreshEntity(grenade);
		boolean[] bounced = {false};
		for (int tick = 1; tick < 40; tick++) {
			helper.runAfterDelay(tick, () -> bounced[0] |= grenade.getDeltaMovement().y > 0.1);
		}

		helper.runAfterDelay(44, () -> helper.assertTrue(bounced[0] && !grenade.isRemoved(), "grenade didn't bounce, or went off early"));
		helper.runAfterDelay(56, () -> {
			helper.assertTrue(grenade.isRemoved(), "grenade never exploded");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 120, padding = PADDING)
	public void chickenHuntsItsTarget(GameTestHelper helper) {
		floor(helper);
		Mob target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(6, 1, 6));
		ChickenBomb chicken = new ChickenBomb(ModEntities.CHICKEN_BOMB, helper.getLevel());
		chicken.setPos(helper.absoluteVec(new Vec3(1.0, 2.0, 1.0)));
		helper.getLevel().addFreshEntity(chicken);
		helper.succeedWhen(() -> helper.assertTrue(chicken.isRemoved() && target.getHealth() < target.getMaxHealth() - 5.0F, "chicken hasn't found its target"));
	}

	@GameTest
	public void gunsCanBeEnchantedAndRepaired(GameTestHelper helper) {
		for (GunItem gun : ModItems.GUNS) {
			ItemStack stack = new ItemStack(gun);
			helper.assertTrue(stack.is(ItemTags.DURABILITY_ENCHANTABLE), gun + " can't take Unbreaking or Mending");
			helper.assertTrue(stack.isValidRepairItem(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)), gun + " can't be repaired with iron");
		}

		helper.succeed();
	}

	/** A cow's head sticks out in front of its hitbox. This shot crosses only the head. */
	@GameTest
	public void cowHeadsCanBeShot(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 5));
		cow.setYBodyRot(-90.0F);
		AABB head = Headshots.headBox(cow);
		helper.assertTrue(head != null && head.maxX > cow.getBoundingBox().maxX, "cow's head isn't where it should be: " + head);
		Vec3 target = new Vec3(head.maxX - 0.05, head.getCenter().y, head.getCenter().z);
		Vec3 from = target.add(0.0, 0.0, -3.0);
		Ballistics.fireBullets(helper.getLevel(), shooter, from, java.util.List.of(new Vec3(0.0, 0.0, 1.0)), GunStats.PISTOL);
		float dealt = cow.getMaxHealth() - cow.getHealth();
		helper.assertTrue(dealt >= cow.getMaxHealth() || Math.abs(dealt - 11.0F) < 0.01F, "shot to a cow's head did " + dealt);
		helper.succeed();
	}

	@GameTest
	public void onlyOverkillBursts(GameTestHelper helper) {
		Mob zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
		helper.assertTrue(Gore.kindOf(zombie, GunStats.PUMP_SHOTGUN, true, 100.0F, 20.0F) == GorePayload.Kind.HIT, "burst a zombie that's still alive");
		zombie.setHealth(0.0F);
		helper.assertTrue(Gore.kindOf(zombie, GunStats.SNIPER_RIFLE, true, 22.0F, 20.0F) == GorePayload.Kind.HEADSHOT, "a sniper headshot burst the whole zombie");
		helper.assertTrue(Gore.kindOf(zombie, GunStats.PISTOL, true, 5.5F, 1.0F) == GorePayload.Kind.HEADSHOT, "a pistol burst a zombie");
		helper.assertTrue(Gore.kindOf(zombie, GunStats.PUMP_SHOTGUN, false, 7.0F, 5.0F) == GorePayload.Kind.HIT, "two stray pellets burst a zombie");
		helper.assertTrue(Gore.kindOf(zombie, GunStats.PUMP_SHOTGUN, false, 21.0F, 20.0F) == GorePayload.Kind.BURST, "a close shotgun blast didn't burst a zombie");
		helper.succeed();
	}
}
