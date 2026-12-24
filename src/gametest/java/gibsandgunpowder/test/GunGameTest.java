package gibsandgunpowder.test;

import gibsandgunpowder.combat.Ballistics;
import gibsandgunpowder.combat.Headshots;
import gibsandgunpowder.gun.GunController;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.gun.GunStats;
import gibsandgunpowder.registry.ModItems;
import java.util.Arrays;
import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;

public class GunGameTest {
	private static final BlockPos SHOOTER = new BlockPos(1, 1, 1);
	private static final BlockPos TARGET = new BlockPos(1, 1, 6);

	private static void shoot(GameTestHelper helper, Mob shooter, Vec3 at) {
		Vec3 from = shooter.getEyePosition();
		Ballistics.fireBullets(helper.getLevel(), shooter, from, List.of(at.subtract(from).normalize()), GunStats.PISTOL);
	}

	@GameTest
	public void headshotDoublesDamage(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, SHOOTER);
		Mob target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, TARGET);
		float full = target.getHealth();
		shoot(helper, shooter, target.position().add(0.0, 0.8, 0.0));
		float body = full - target.getHealth();
		float before = target.getHealth();
		shoot(helper, shooter, Headshots.headBox(target).getCenter());
		float head = before - target.getHealth();
		helper.assertTrue(body > 0.0F, "body shot did no damage");
		helper.assertTrue(Math.abs(head - body * 2.0F) < 0.01F, "headshot did " + head + ", body shot did " + body);
		helper.succeed();
	}

	@GameTest
	public void zombieTakesTwoHeadshotsOrFourBodyShots(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, SHOOTER);
		helper.assertTrue(shotsToKill(helper, shooter, true) == 2, "headshots to kill a zombie wasn't 2");
		helper.assertTrue(shotsToKill(helper, shooter, false) == 4, "body shots to kill a zombie wasn't 4");
		helper.succeed();
	}

	private static int shotsToKill(GameTestHelper helper, Mob shooter, boolean head) {
		Mob zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, TARGET);
		zombie.setBaby(false);
		int shots = 0;
		while (zombie.isAlive() && shots < 10) {
			shoot(helper, shooter, head ? Headshots.headBox(zombie).getCenter() : zombie.position().add(0.0, 0.8, 0.0));
			shots++;
		}

		zombie.discard();
		return shots;
	}

	/** Without the bypasses_cooldown tag, only the first of these would count. */
	@GameTest
	public void rapidShotsAllCount(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, SHOOTER);
		Mob target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, TARGET);
		float full = target.getHealth();
		for (int i = 0; i < 5; i++) {
			shoot(helper, shooter, target.position().add(0.0, 0.8, 0.0));
		}

		float dealt = full - target.getHealth();
		helper.assertTrue(Math.abs(dealt - 5 * GunStats.PISTOL.damage()) < 0.01F, "five shots did " + dealt);
		helper.succeed();
	}

	@GameTest
	public void wallsStopBullets(GameTestHelper helper) {
		Mob shooter = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, SHOOTER);
		Mob target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, TARGET);
		for (int y = 1; y <= 3; y++) {
			helper.setBlock(new BlockPos(1, y, 3), net.minecraft.world.level.block.Blocks.STONE);
		}

		shoot(helper, shooter, target.position().add(0.0, 0.8, 0.0));
		helper.assertTrue(target.getHealth() == target.getMaxHealth(), "bullet went through a wall");
		helper.succeed();
	}

	/** A cheating client could send trigger clicks as fast as it likes. Only one may fire per interval. */
	@SuppressWarnings("removal")
	@GameTest
	public void fireRateIsEnforced(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack pistol = new ItemStack(ModItems.PISTOL);
		GunItem.setLoaded(pistol, 12);
		player.setItemInHand(InteractionHand.MAIN_HAND, pistol);
		for (int i = 0; i < 50; i++) {
			GunController.setTrigger(player, true);
			GunController.setTrigger(player, false);
		}

		int used = 12 - GunItem.loaded(player.getMainHandItem());
		player.connection.disconnect(net.minecraft.network.chat.Component.literal("test over"));
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.assertTrue(used == 1, "50 clicks in one tick fired " + used + " shots");
		helper.succeed();
	}

	@GameTest
	public void recipesCraft(GameTestHelper helper) {
		Item iron = Items.IRON_INGOT;
		Item barrel = ModItems.GUN_BARREL;
		Item mechanism = ModItems.FIRING_MECHANISM;
		Item none = Items.AIR;
		crafts(helper, barrel, 1, 1, iron, iron, iron);
		crafts(helper, mechanism, 1, 3, Items.FLINT, Items.REDSTONE, Items.IRON_NUGGET);
		crafts(helper, ModItems.LIGHT_ROUND, 12, 2, Items.COPPER_INGOT, Items.GUNPOWDER);
		crafts(helper, ModItems.HEAVY_ROUND, 8, 3, Items.COPPER_INGOT, Items.IRON_NUGGET, Items.GUNPOWDER);
		crafts(helper, ModItems.SHOTGUN_SHELL, 6, 3, Items.PAPER, Items.IRON_NUGGET, Items.GUNPOWDER);
		crafts(helper, ModItems.ROCKET, 2, 3, Items.TNT, iron, Items.PAPER);
		crafts(helper, ModItems.HAND_GRENADE, 1, 3, iron, Items.GUNPOWDER, Items.STRING);
		crafts(helper, ModItems.PISTOL, 1, 2, barrel, mechanism, none, Items.OAK_PLANKS);
		crafts(helper, ModItems.REVOLVER, 1, 3, barrel, Items.GOLD_INGOT, none, none, mechanism, Items.GOLD_INGOT, none, none, Items.LEATHER);
		crafts(helper, ModItems.PUMP_SHOTGUN, 1, 3, barrel, barrel, none, none, mechanism, Items.BIRCH_PLANKS, none, none, Items.BIRCH_PLANKS);
		crafts(helper, ModItems.SMG, 1, 3, barrel, iron, iron, none, mechanism, iron);
		crafts(helper, ModItems.ASSAULT_RIFLE, 1, 3, barrel, barrel, iron, iron, mechanism, Items.OAK_LOG, none, iron, none);
		crafts(helper, ModItems.SNIPER_RIFLE, 1, 3, none, Items.SPYGLASS, Items.DIAMOND, barrel, barrel, mechanism, none, Items.DIAMOND, Items.SPRUCE_LOG);
		crafts(helper, ModItems.GATLING_GUN, 1, 3, barrel, barrel, barrel, barrel, barrel, barrel, Items.IRON_BLOCK, mechanism, Items.REDSTONE_BLOCK);
		crafts(helper, ModItems.ROCKET_LAUNCHER, 1, 3, Items.DISPENSER, Items.IRON_BLOCK, Items.IRON_BLOCK, Items.BLAZE_ROD, mechanism, none);
		crafts(helper, ModItems.CLUCK_CANNON, 1, 3, none, Items.HOPPER, none, barrel, Items.COPPER_INGOT, Items.HAY_BLOCK, none, mechanism, Items.COPPER_INGOT);
		Item plating = ModItems.TACTICAL_PLATING;
		crafts(helper, ModItems.NIGHT_VISION_GOGGLES, 1, 3, Items.COPPER_INGOT, Items.LEATHER, Items.COPPER_INGOT, Items.GLASS_PANE, Items.REDSTONE, Items.GLASS_PANE);
		crafts(helper, plating, 2, 2, Items.DIAMOND, iron, Items.LEATHER, Items.DYE.pick(net.minecraft.world.item.DyeColor.BLACK));
		crafts(helper, ModItems.TACTICAL_HELMET, 1, 3, plating, plating, plating, plating, none, plating);
		crafts(helper, ModItems.TACTICAL_VEST, 1, 3, plating, none, plating, plating, plating, plating, plating, plating, plating);
		crafts(helper, ModItems.TACTICAL_TROUSERS, 1, 3, plating, plating, plating, plating, none, plating, plating, none, plating);
		crafts(helper, ModItems.TACTICAL_BOOTS, 1, 3, plating, none, plating, plating, none, plating);
		crafts(helper, ModItems.TACTICAL_HELMET_GOGGLES, 1, 2, ModItems.TACTICAL_HELMET, ModItems.NIGHT_VISION_GOGGLES);
		helper.succeed();
	}

	private static void crafts(GameTestHelper helper, Item result, int count, int width, Item... grid) {
		List<ItemStack> stacks = Arrays.stream(grid).map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList();
		CraftingInput input = CraftingInput.of(width, grid.length / width, stacks);
		ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
				.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(result) && made.getCount() == count, "expected " + count + " " + result + " but crafted " + made);
	}
}
