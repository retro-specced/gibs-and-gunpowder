package gibsandgunpowder.projectile;

import gibsandgunpowder.combat.Blast;
import gibsandgunpowder.registry.ModSounds;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A furious chicken. It explodes on contact, and hops after the nearest creature if it misses. */
public class ChickenBomb extends BouncingBomb {
	public static final float SPEED = 1.3F;
	private static final float POWER = 2.2F;
	private static final int FUSE = 100;
	private static final double SIGHT = 12.0;

	public ChickenBomb(EntityType<? extends ChickenBomb> type, Level level) {
		super(type, level, FUSE, 0.4);
	}

	private boolean isPrey(LivingEntity entity) {
		return entity != this.getOwner() && entity.isAlive() && !entity.isSpectator() && !(entity instanceof Player player && player.hasInfiniteMaterials());
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level && this.isAlive()
				&& !level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.35), this::isPrey).isEmpty()) {
			this.explode(level);
		}
	}

	@Override
	protected void onLanded() {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		LivingEntity prey = this.nearestPrey(level);
		Vec3 hop = new Vec3(this.random.nextGaussian() * 0.1, 0.35, this.random.nextGaussian() * 0.1);
		if (prey != null) {
			Vec3 towards = prey.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
			hop = new Vec3(towards.x * 0.42, 0.35, towards.z * 0.42);
		}

		this.setDeltaMovement(hop);
		this.needsSync = true;
		this.playSound(ModSounds.CHICKEN_BOMB_CLUCK, 1.0F, 1.2F + this.random.nextFloat() * 0.4F);
	}

	private @Nullable LivingEntity nearestPrey(ServerLevel level) {
		LivingEntity nearest = null;
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SIGHT, 5.0, SIGHT), this::isPrey)) {
			if (nearest == null || entity.distanceToSqr(this) < nearest.distanceToSqr(this)) {
				nearest = entity;
			}
		}

		return nearest;
	}

	@Override
	protected void explode(ServerLevel level) {
		level.sendParticles(
				new ItemParticleOption(ParticleTypes.ITEM, new ItemStackTemplate(Items.FEATHER)), this.getX(), this.getY() + 0.4, this.getZ(), 40, 0.4, 0.4, 0.4, 0.25
		);
		Entity owner = this.getOwner();
		Blast.explode(level, this, owner, POWER);
	}
}
