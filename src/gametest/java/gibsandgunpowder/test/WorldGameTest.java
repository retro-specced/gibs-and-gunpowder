package gibsandgunpowder.test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import gibsandgunpowder.combat.Blast;
import gibsandgunpowder.gear.GogglesItem;
import gibsandgunpowder.gear.NightVision;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.mob.MobArming;
import gibsandgunpowder.registry.ModComponents;
import gibsandgunpowder.registry.ModItems;
import gibsandgunpowder.projectile.Rocket;
import gibsandgunpowder.registry.ModEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Guns out in the world: who carries them, what they drop, what's in chests, and the gear. */
public class WorldGameTest {
	private static final int CHESTS = 2000;

	@GameTest
	public void onlyCrossbowMobsAreArmedAndNeverMoreThanHalf(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int guns = 0;
		int crossbows = 0;
		for (int round = 0; round < 150; round++) {
			int armed = 0;
			java.util.ArrayList<Mob> group = new java.util.ArrayList<>();
			for (int i = 0; i < 6; i++) {
				Mob mob = spawn(helper, EntityTypes.PILLAGER);
				group.add(mob);
				armed += mob.getMainHandItem().getItem() instanceof GunItem ? 1 : 0;
			}

			helper.assertTrue(armed <= 3, armed + " of 6 pillagers had guns");
			guns += armed;
			crossbows += 6 - armed;
			group.forEach(Mob::discard);
		}

		float share = guns / (float) (guns + crossbows);
		float expected = MobArming.chance(level.getCurrentDifficultyAt(helper.absolutePos(BlockPos.ZERO)).getEffectiveDifficulty());
		helper.assertTrue(Math.abs(share - expected) < 0.035F, "armed " + share + " of pillagers, not about " + expected);
		for (EntityType<? extends Mob> type : List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.HUSK, EntityTypes.STRAY, EntityTypes.VINDICATOR, EntityTypes.PIGLIN_BRUTE)) {
			for (int i = 0; i < 60; i++) {
				Mob mob = spawn(helper, type);
				helper.assertTrue(!(mob.getMainHandItem().getItem() instanceof GunItem), type + " spawned with a gun");
				mob.discard();
			}
		}

		helper.succeed();
	}

	private static Mob spawn(GameTestHelper helper, EntityType<? extends Mob> type) {
		ServerLevel level = helper.getLevel();
		Mob mob = type.create(level, EntitySpawnReason.NATURAL);
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		mob.snapTo(at, 0.0F, 0.0F);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(mob);
		return mob;
	}

	@GameTest
	public void gunsGetWorseWithDifficulty(GameTestHelper helper) {
		RandomSource random = RandomSource.create(7);
		for (int i = 0; i < 300; i++) {
			helper.assertTrue(MobArming.choose(false, 1.5F, random) == ModItems.PISTOL, "a new world's pillager had more than a pistol");
			helper.assertTrue(MobArming.choose(true, 3.0F, random) != ModItems.ROCKET_LAUNCHER, "rockets appeared too early");
			for (float difficulty = 0.75F; difficulty <= 6.75F; difficulty += 0.5F) {
				for (boolean piglin : new boolean[] {true, false}) {
					GunItem gun = MobArming.choose(piglin, difficulty, random);
					helper.assertTrue(gun != ModItems.SNIPER_RIFLE && gun != ModItems.GATLING_GUN && gun != ModItems.CLUCK_CANNON, "a mob got " + gun);
					helper.assertTrue(piglin || gun != ModItems.ROCKET_LAUNCHER, "a pillager got a rocket launcher");
				}
			}
		}

		helper.assertTrue(Math.abs(MobArming.chance(0.75F) - 0.05F) < 0.001F && Math.abs(MobArming.chance(6.75F) - 0.30F) < 0.001F, "spawn chances are off");
		helper.succeed();
	}

	@GameTest(maxTicks = 200, setupTicks = 10, padding = 24)
	public void piglinsShoot(GameTestHelper helper) {
		GunmenGameTest.arena(helper, 11);
		// Piglins hate wither skeletons, so they'll fight one without any prompting.
		Mob target = GunmenGameTest.dummy(helper, EntityTypes.WITHER_SKELETON, new Vec3(4.5, 1.0, 0.5));
		Piglin piglin = helper.spawn(EntityTypes.PIGLIN, new Vec3(4.5, 1.0, 9.5));
		piglin.setImmuneToZombification(true);
		piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.REVOLVER));
		double[] closest = {100.0};
		helper.onEachTick(() -> closest[0] = Math.min(closest[0], piglin.distanceTo(target)));
		helper.runAfterDelay(180, () -> {
			float lost = target.getMaxHealth() - target.getHealth();
			helper.assertTrue(lost >= 2.0F, "an armed piglin took only " + lost + " half-hearts in 9 seconds, from " + closest[0] + " blocks away");
			helper.assertTrue(closest[0] > 3.0, "the piglin ran up to punch instead of shooting");
			helper.succeed();
		});
	}

	@SuppressWarnings("removal")
	private static ServerPlayer survivor(GameTestHelper helper, Vec3 at) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(helper.absoluteVec(at));
		player.getAbilities().invulnerable = false;
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		return player;
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		player.connection.disconnect(Component.literal("test over"));
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	@GameTest(padding = 16)
	public void mobRocketsAreLimited(GameTestHelper helper) {
		ServerPlayer player = survivor(helper, new Vec3(4.5, 1.0, 4.5));
		Mob mob = helper.spawnWithNoFreeWill(EntityTypes.PIGLIN, new BlockPos(1, 1, 1));
		Rocket rocket = new Rocket(ModEntities.ROCKET, helper.getLevel());
		rocket.setPos(player.position().add(0.0, 0.5, 0.0));
		Blast.explode(helper.getLevel(), rocket, mob, 3.5F, 10.0F);
		float lost = player.getMaxHealth() - player.getHealth();
		leave(helper, player);
		helper.assertTrue(lost > 5.0F && lost <= 10.01F, "a direct hit from a mob's rocket took " + lost + " half-hearts");
		helper.succeed();
	}

	@GameTest
	public void armedMobsDropAmmoAndSometimesTheGun(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = survivor(helper, new Vec3(1.0, 1.0, 1.0));
		helper.setBlock(new BlockPos(4, 0, 4), Blocks.STONE);
		int guns = 0;
		int kills = 300;
		for (int i = 0; i < kills; i++) {
			Mob mob = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(4, 1, 4));
			MobArming.arm(mob, ModItems.PISTOL, level.getRandom());
			mob.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
			AABB area = mob.getBoundingBox().inflate(3.0);
			List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, area);
			boolean ammo = drops.stream().anyMatch(drop -> drop.getItem().is(ModItems.LIGHT_ROUND));
			guns += drops.stream().anyMatch(drop -> drop.getItem().is(ModItems.PISTOL)) ? 1 : 0;
			drops.forEach(ItemEntity::discard);
			mob.discard();
			if (!ammo) {
				leave(helper, player);
				helper.fail("an armed pillager dropped no ammo");
			}
		}

		leave(helper, player);
		double share = guns / (double) kills;
		helper.assertTrue(Math.abs(share - 0.35) < 0.1, "guns dropped " + share + " of the time, not about 0.35");
		helper.succeed();
	}

	@GameTest
	public void chestsHoldWhatTheyShould(GameTestHelper helper) {
		// The chance of finding at least one in a chest, from the weights in loot_additions.json.
		check(helper, "village/village_weaponsmith", Map.of(ModItems.PISTOL, 0.08));
		check(helper, "pillager_outpost", Map.of(ModItems.PISTOL, 0.20, ModItems.REVOLVER, 0.10));
		check(helper, "simple_dungeon", Map.of(ModItems.NIGHT_VISION_GOGGLES, 0.04, ModItems.GUN_BARREL, 3.0 / 31.0));
		check(helper, "abandoned_mineshaft", Map.of(ModItems.NIGHT_VISION_GOGGLES, 0.04));
		check(helper, "shipwreck_supply", Map.of(ModItems.PUMP_SHOTGUN, 0.05, ModItems.HAND_GRENADE, 4.0 / 18.0));
		check(helper, "jungle_temple", Map.of(ModItems.PUMP_SHOTGUN, 0.05));
		check(helper, "desert_pyramid", Map.of(ModItems.PUMP_SHOTGUN, 0.05));
		check(helper, "bastion_other", Map.of(ModItems.REVOLVER, 0.07, ModItems.PUMP_SHOTGUN, 0.05));
		check(helper, "nether_bridge", Map.of(ModItems.REVOLVER, 0.07));
		check(helper, "stronghold_corridor", Map.of(ModItems.ASSAULT_RIFLE, 0.07, ModItems.TACTICAL_VEST, 0.01));
		check(helper, "woodland_mansion", Map.of(ModItems.ASSAULT_RIFLE, 0.07, ModItems.NIGHT_VISION_GOGGLES, 0.06));
		check(helper, "end_city_treasure", Map.of(ModItems.SNIPER_RIFLE, 0.06, ModItems.ROCKET_LAUNCHER, 0.05, ModItems.TACTICAL_HELMET, 0.03));
		helper.succeed();
	}

	private static void check(GameTestHelper helper, String chest, Map<Item, Double> expected) {
		ServerLevel level = helper.getLevel();
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/" + chest));
		LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
		Map<Item, Integer> found = new HashMap<>();
		boolean vanillaLoot = false;
		RandomSource random = RandomSource.create(chest.hashCode());
		for (int i = 0; i < CHESTS; i++) {
			java.util.Set<Item> inThisChest = new java.util.HashSet<>();
			for (ItemStack stack : table.getRandomItems(params, random)) {
				inThisChest.add(stack.getItem());
				vanillaLoot |= BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft");
			}

			inThisChest.forEach(item -> found.merge(item, 1, Integer::sum));
		}

		helper.assertTrue(vanillaLoot, chest + " lost its normal loot");
		Map<String, Double> rates = new TreeMap<>();
		expected.forEach((item, rate) -> {
			double actual = found.getOrDefault(item, 0) / (double) CHESTS;
			rates.put(item.toString(), actual);
			// Four standard deviations, so a fair result practically never fails.
			double tolerance = 4.0 * Math.sqrt(rate * (1.0 - rate) / CHESTS);
			helper.assertTrue(Math.abs(actual - rate) <= tolerance, chest + " had " + item + " in " + actual + " of chests, not about " + rate);
		});
		System.out.println("LOOT " + chest + " " + rates);
	}

	@GameTest
	public void tacticalArmourMatchesDiamond(GameTestHelper helper) {
		Map<Item, Item> pairs = Map.of(
				ModItems.TACTICAL_HELMET, Items.DIAMOND_HELMET, ModItems.TACTICAL_HELMET_GOGGLES, Items.DIAMOND_HELMET, ModItems.TACTICAL_VEST, Items.DIAMOND_CHESTPLATE,
				ModItems.TACTICAL_TROUSERS, Items.DIAMOND_LEGGINGS, ModItems.TACTICAL_BOOTS, Items.DIAMOND_BOOTS
		);
		pairs.forEach((ours, diamond) -> {
			ItemStack mine = new ItemStack(ours);
			ItemStack theirs = new ItemStack(diamond);
			helper.assertTrue(mine.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(theirs.get(DataComponents.ATTRIBUTE_MODIFIERS)), ours + " protects differently from diamond");
			helper.assertTrue(mine.getMaxDamage() == theirs.getMaxDamage(), ours + " wears out differently from diamond");
			for (var tag : List.of(ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR, ItemTags.TRIMMABLE_ARMOR, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE)) {
				helper.assertTrue(mine.is(tag) == theirs.is(tag), ours + " differs from diamond in " + tag.location());
			}

			helper.assertTrue(mine.isValidRepairItem(new ItemStack(ModItems.TACTICAL_PLATING)), ours + " can't be repaired with plating");
		});
		helper.succeed();
	}

	@GameTest
	public void addingGogglesKeepsTheHelmetsEnchantmentsAndWear(GameTestHelper helper) {
		ItemStack helmet = new ItemStack(ModItems.TACTICAL_HELMET);
		helmet.setDamageValue(50);
		helmet.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 3);
		var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(helmet, new ItemStack(ModItems.NIGHT_VISION_GOGGLES)));
		ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel())
				.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(ModItems.TACTICAL_HELMET_GOGGLES) && made.getDamageValue() == 50 && made.isEnchanted(), "made " + made + " with damage " + made.getDamageValue());
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void gogglesRunOnTheirBattery(GameTestHelper helper) {
		ServerPlayer player = survivor(helper, new Vec3(3.0, 1.0, 3.0));
		player.setNoGravity(true);
		player.getAbilities().instabuild = false;
		ItemStack goggles = new ItemStack(ModItems.NIGHT_VISION_GOGGLES);
		goggles.set(ModComponents.BATTERY, 100);
		player.setItemSlot(EquipmentSlot.HEAD, goggles);
		helper.runAfterDelay(22, () -> verify(helper, player, GogglesItem.battery(goggles) == 100 && !player.hasEffect(MobEffects.NIGHT_VISION), "goggles ran while switched off"));
		helper.runAfterDelay(23, () -> NightVision.toggle(player));
		helper.runAfterDelay(68, () -> {
			verify(helper, player, player.hasEffect(MobEffects.NIGHT_VISION), "no night vision while switched on");
			int used = 100 - GogglesItem.battery(goggles);
			verify(helper, player, used == 2 || used == 3 || player.hasInfiniteMaterials(), "used " + used + " seconds of battery in 2 seconds");
			NightVision.toggle(player);
			verify(helper, player, !player.hasEffect(MobEffects.NIGHT_VISION), "night vision stayed on");

			// A potion's effect belongs to the player, so switching goggles on and off mustn't end it.
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3600));
			NightVision.toggle(player);
			NightVision.toggle(player);
			verify(helper, player, player.hasEffect(MobEffects.NIGHT_VISION), "goggles cancelled a potion");
			leave(helper, player);
			helper.succeed();
		});
	}

	private static void verify(GameTestHelper helper, ServerPlayer player, boolean condition, String message) {
		if (!condition) {
			leave(helper, player);
		}

		helper.assertTrue(condition, message);
	}
}
