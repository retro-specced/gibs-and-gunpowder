package gibsandgunpowder.projectile;

import gibsandgunpowder.combat.Blast;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public class Grenade extends BouncingBomb {
	public static final float SPEED = 1.1F;
	private static final float POWER = 2.7F;
	private static final int FUSE = 50;

	public Grenade(EntityType<? extends Grenade> type, Level level) {
		super(type, level, FUSE, 0.45);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.4, this.getZ(), 0.0, 0.02, 0.0);
		}
	}

	@Override
	protected void explode(ServerLevel level) {
		Blast.explode(level, this, this.getOwner(), POWER);
	}
}
