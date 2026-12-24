package gibsandgunpowder.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A burst of fire at the muzzle that lasts a tenth of a second. */
final class MuzzleFlashParticle extends SingleQuadParticle {
	private static final int FULL_BRIGHT = 0xF000F0;

	private MuzzleFlashParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
		super(level, x, y, z, sprites.get(random));
		this.lifetime = 2;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		this.quadSize = 0.16F + random.nextFloat() * 0.05F;
		this.roll = random.nextFloat() * (float) (Math.PI * 2.0);
		this.oRoll = this.roll;
	}

	@Override
	protected Layer getLayer() {
		return Layer.OPAQUE;
	}

	@Override
	protected int getLightCoords(float partialTicks) {
		return FULL_BRIGHT;
	}

	record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(
				SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random
		) {
			return new MuzzleFlashParticle(level, x, y, z, this.sprites, random);
		}
	}
}
