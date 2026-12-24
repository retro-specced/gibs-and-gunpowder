package gibsandgunpowder.projectile;

import gibsandgunpowder.combat.Blast;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Flies dead straight until it hits something. */
public class Rocket extends ThrowableProjectile {
	public static final float SPEED = 1.8F;
	private static final float POWER = 3.5F;
	private static final int LIFETIME = 100;

	/** The most it can do to a player, before armour. Only mobs' rockets are limited. */
	private float damageLimit = Float.MAX_VALUE;

	public Rocket(EntityType<? extends Rocket> type, Level level) {
		super(type, level);
	}

	public void limitDamage(float limit) {
		this.damageLimit = limit;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected float getAirDrag() {
		return 1.0F;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			if (this.isAlive() && this.tickCount > LIFETIME) {
				Blast.explode(level, this, this.getOwner(), POWER, this.damageLimit);
			}
		} else {
			Vec3 back = this.getDeltaMovement().scale(-0.5);
			for (int i = 0; i < 3; i++) {
				Vec3 at = this.position().add(back.scale(i / 1.5)).add(0.0, this.getBbHeight() / 2.0, 0.0);
				this.level().addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 0.0, 0.01, 0.0);
			}

			Vec3 flame = this.position().add(back).add(0.0, this.getBbHeight() / 2.0, 0.0);
			this.level().addParticle(ParticleTypes.FLAME, flame.x, flame.y, flame.z, back.x * 0.1, back.y * 0.1, back.z * 0.1);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level && this.isAlive()) {
			Blast.explode(level, this, this.getOwner(), POWER, this.damageLimit);
		}
	}
}
