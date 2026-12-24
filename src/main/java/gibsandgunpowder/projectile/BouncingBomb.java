package gibsandgunpowder.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Something thrown that bounces around until its fuse runs out. */
public abstract class BouncingBomb extends Projectile {
	private final int fuse;
	private final double bounce;

	protected BouncingBomb(EntityType<? extends BouncingBomb> type, Level level, int fuse, double bounce) {
		super(type, level);
		this.fuse = fuse;
		this.bounce = bounce;
	}

	protected abstract void explode(ServerLevel level);

	/** Called on both sides after each bounce off the ground. */
	protected void onLanded() {
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	public void tick() {
		super.tick();
		this.applyGravity();
		Vec3 before = this.getDeltaMovement();
		this.move(MoverType.SELF, before);
		// The game stops movement dead on collision, so work out the rebound from the speed before it.
		Vec3 after = this.getDeltaMovement();
		boolean landed = this.verticalCollision && before.y < 0.0;
		double x = after.x != before.x && this.horizontalCollision ? -before.x * this.bounce : before.x;
		double z = after.z != before.z && this.horizontalCollision ? -before.z * this.bounce : before.z;
		double y = this.verticalCollision ? -before.y * this.bounce : before.y;
		if (landed) {
			x *= 0.75;
			z *= 0.75;
			y = y < 0.1 ? 0.0 : y;
		}

		this.setDeltaMovement(new Vec3(x, y, z).scale(this.isInWater() ? 0.8 : 0.99));
		if (landed) {
			this.onLanded();
		}

		if (this.level() instanceof ServerLevel level && this.isAlive() && this.tickCount >= this.fuse) {
			this.explode(level);
		}
	}
}
