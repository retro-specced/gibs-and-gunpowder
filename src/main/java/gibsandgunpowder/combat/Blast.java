package gibsandgunpowder.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Explosions made by weapons. */
public final class Blast {
	private static final float OWNER_DAMAGE = 0.35F;
	private static final float OWNER_KNOCKBACK = 1.7F;

	private Blast() {
	}

	/**
	 * Blows up and removes the entity. Everyone's explosions break blocks, but a mob's still obey the
	 * mobGriefing game rule, as creepers do. The shooter takes less damage and more push, so rocket
	 * jumping works.
	 */
	public static void explode(ServerLevel level, Entity bomb, @Nullable Entity owner, float power) {
		explode(level, bomb, owner, power, Float.MAX_VALUE);
	}

	/** @param playerLimit the most it may do to any player, before armour */
	public static void explode(ServerLevel level, Entity bomb, @Nullable Entity owner, float power, float playerLimit) {
		boolean byMob = owner != null && !(owner instanceof Player);
		ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
			@Override
			public float getEntityDamageAmount(Explosion explosion, Entity entity, float exposure) {
				float damage = super.getEntityDamageAmount(explosion, entity, exposure) * (entity == owner ? OWNER_DAMAGE : 1.0F);
				return entity instanceof Player ? Math.min(damage, playerLimit) : damage;
			}

			@Override
			public float getKnockbackMultiplier(Entity entity) {
				return super.getKnockbackMultiplier(entity) * (entity == owner ? OWNER_KNOCKBACK : 1.0F);
			}
		};
		bomb.discard();
		level.explode(
				bomb, level.damageSources().explosion(bomb, owner), calculator, bomb.position().add(0.0, bomb.getBbHeight() / 2.0, 0.0),
				power, false, byMob ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.BLOCK
		);
	}
}
