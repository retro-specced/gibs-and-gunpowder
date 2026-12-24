package gibsandgunpowder.mob;

import java.util.List;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.gun.GunStats;
import gibsandgunpowder.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * How each gun behaves in a mob's hands. Players' own numbers are in GunStats and don't apply here,
 * because a mob's bullet can't be dodged and has to be survivable in a crowd.
 *
 * @param damage     half-hearts per bullet or pellet, on Normal and before armour
 * @param turnLimit  the most half-hearts one turn can take, however many bullets land
 * @param rounds     bullets fired in one turn
 * @param interval   ticks between those bullets
 * @param spread     random aim error in degrees
 * @param turns      turns before the mob has to stop and reload
 */
public record MobGunStats(GunItem gun, float damage, float turnLimit, int rounds, int interval, float spread, int turns) {
	private static final List<MobGunStats> ALL = List.of(
			new MobGunStats(ModItems.PISTOL, 1.0F, 1.0F, 1, 1, 4.0F, 6),
			new MobGunStats(ModItems.REVOLVER, 2.0F, 2.0F, 1, 1, 3.5F, 4),
			new MobGunStats(ModItems.PUMP_SHOTGUN, 0.5F, 4.0F, 1, 1, 7.0F, 3),
			new MobGunStats(ModItems.SMG, 1.0F, 6.0F, 10, 2, 5.0F, 3),
			new MobGunStats(ModItems.ASSAULT_RIFLE, 2.0F, 8.0F, 8, 3, 4.0F, 3),
			new MobGunStats(ModItems.ROCKET_LAUNCHER, 10.0F, 10.0F, 1, 1, 2.0F, 1)
	);

	public static @Nullable MobGunStats of(ItemStack stack) {
		for (MobGunStats stats : ALL) {
			if (stack.is(stats.gun)) {
				return stats;
			}
		}

		return null;
	}

	public static List<MobGunStats> all() {
		return ALL;
	}

	/** A rocket gets a much longer warning than a bullet. */
	public int warningTicks() {
		return this.isRocket() ? 40 : GunAttackGoal.WARNING_TICKS;
	}

	public boolean isRocket() {
		return this.gun.stats().shot() == GunStats.Shot.ROCKET;
	}

	/** Automatic guns spray and sweep. The rest fire one aimed shot. */
	public boolean isAutomatic() {
		return this.rounds > 1;
	}
}
