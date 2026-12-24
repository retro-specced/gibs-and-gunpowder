package gibsandgunpowder.mob;

import java.util.List;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.registry.ModItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Hands out guns as pillagers and piglins spawn. Only mobs that would have carried a crossbow get
 * one, so caves and ordinary nights stay as they were.
 */
public final class MobArming {
	private static final float CHANCE_AT_FIRST = 0.05F;
	private static final float CHANCE_AT_WORST = 0.30F;
	/** Local difficulty runs from about 0.75 on Easy to 6.75 on Hard in a well-worn place. */
	private static final float CHANCE_RISES_FROM = 1.5F;
	private static final float CHANCE_PEAKS_AT = 5.0F;
	private static final double GROUP_RADIUS = 16.0;
	private static final float DROP_CHANCE = 0.35F;

	/** A gun, how often it's picked compared with the others, and the local difficulty it first appears at. */
	private record Option(GunItem gun, int weight, float from) {
	}

	private static final List<Option> PILLAGERS = List.of(
			new Option(ModItems.PISTOL, 10, 0.0F), new Option(ModItems.REVOLVER, 6, 1.8F), new Option(ModItems.SMG, 6, 2.0F),
			new Option(ModItems.PUMP_SHOTGUN, 5, 2.75F), new Option(ModItems.ASSAULT_RIFLE, 4, 3.5F)
	);
	private static final List<Option> PIGLINS = List.of(
			new Option(ModItems.REVOLVER, 8, 0.0F), new Option(ModItems.PISTOL, 3, 0.0F), new Option(ModItems.PUMP_SHOTGUN, 6, 2.0F),
			new Option(ModItems.SMG, 3, 2.75F), new Option(ModItems.ROCKET_LAUNCHER, 1, 3.5F)
	);

	private MobArming() {
	}

	public static float chance(float difficulty) {
		float worsening = Math.clamp((difficulty - CHANCE_RISES_FROM) / (CHANCE_PEAKS_AT - CHANCE_RISES_FROM), 0.0F, 1.0F);
		return CHANCE_AT_FIRST + (CHANCE_AT_WORST - CHANCE_AT_FIRST) * worsening;
	}

	/** Called once a pillager or piglin has been given its usual weapon. */
	public static void onSpawn(Mob mob, ServerLevelAccessor level, DifficultyInstance difficulty) {
		RandomSource random = level.getRandom();
		float danger = difficulty.getEffectiveDifficulty();
		if (mob.isBaby() || !mob.getMainHandItem().is(Items.CROSSBOW) || random.nextFloat() >= chance(danger) || !roomForAnotherGun(mob, level)) {
			return;
		}

		arm(mob, choose(mob instanceof Piglin, danger, random), random);
	}

	public static void arm(Mob mob, GunItem gun, RandomSource random) {
		ItemStack stack = new ItemStack(gun);
		GunItem.setLoaded(stack, random.nextInt(gun.stats().clip() + 1));
		mob.setItemSlot(EquipmentSlot.MAINHAND, stack);
		// The game wears dropped equipment down by itself.
		mob.setDropChance(EquipmentSlot.MAINHAND, DROP_CHANCE);
	}

	public static GunItem choose(boolean piglin, float difficulty, RandomSource random) {
		List<Option> options = (piglin ? PIGLINS : PILLAGERS).stream().filter(option -> difficulty >= option.from).toList();
		int roll = random.nextInt(options.stream().mapToInt(Option::weight).sum());
		for (Option option : options) {
			roll -= option.weight;
			if (roll < 0) {
				return option.gun;
			}
		}

		return options.getFirst().gun;
	}

	/** At most half of a group may be armed. One on its own always may be. */
	private static boolean roomForAnotherGun(Mob mob, ServerLevelAccessor level) {
		List<Mob> group = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(GROUP_RADIUS), other -> other != mob && other.getType() == mob.getType());
		long armed = group.stream().filter(other -> other.getMainHandItem().getItem() instanceof GunItem).count();
		return armed == 0 || (armed + 1) * 2 <= group.size() + 1;
	}
}
