package gibsandgunpowder.client.gore;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A flying drop that stains whatever it hits, or a bone shard or bolt that clatters to the floor. */
final class BloodDrop extends SingleQuadParticle {
	private static final int DROP_LIFETIME = 80;
	private static final int DEBRIS_LIFETIME = 140;

	private final int colour;
	private final float stainSize;
	private final float spin;

	/** A stain size of zero means solid debris, which comes to rest instead of leaving a mark. */
	BloodDrop(ClientLevel level, Vec3 at, Vec3 velocity, TextureAtlasSprite sprite, int colour, float size, float stainSize) {
		super(level, at.x, at.y, at.z, sprite);
		this.colour = colour;
		this.stainSize = stainSize;
		this.setColor((colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F);
		this.setSize(0.06F, 0.06F);
		this.setPos(at.x, at.y, at.z);
		this.setParticleSpeed(velocity.x, velocity.y, velocity.z);
		this.gravity = 1.0F;
		this.quadSize = size;
		this.lifetime = stainSize > 0.0F ? DROP_LIFETIME : DEBRIS_LIFETIME;
		this.roll = this.random.nextFloat() * 6.28F;
		this.oRoll = this.roll;
		this.spin = stainSize > 0.0F ? 0.0F : (this.random.nextFloat() - 0.5F) * 0.8F;
	}

	@Override
	protected Layer getLayer() {
		return Layer.OPAQUE;
	}

	@Override
	public void tick() {
		double xBefore = this.xd;
		double zBefore = this.zd;
		super.tick();
		this.oRoll = this.roll;
		if (!this.onGround) {
			this.roll += this.spin;
		}

		if (this.removed || this.stainSize <= 0.0F) {
			return;
		}

		Direction face = null;
		Vec3 at = new Vec3(this.x, this.y, this.z);
		if (this.onGround) {
			face = Direction.UP;
		} else if (xBefore != 0.0 && this.xd == 0.0) {
			face = xBefore > 0.0 ? Direction.WEST : Direction.EAST;
			at = at.add(xBefore > 0.0 ? 0.03 : -0.03, 0.0, 0.0);
		} else if (zBefore != 0.0 && this.zd == 0.0) {
			face = zBefore > 0.0 ? Direction.NORTH : Direction.SOUTH;
			at = at.add(0.0, 0.0, zBefore > 0.0 ? 0.03 : -0.03);
		}

		if (face != null) {
			Splats.add(this.level, at, face, this.stainSize, this.colour, this.random);
			this.remove();
		}
	}

	/** These are only ever made directly by GoreManager. Registering them is how the game loads their pictures. */
	static final class Sprites implements ParticleProvider<SimpleParticleType> {
		static @Nullable SpriteSet drop;
		static @Nullable SpriteSet bone;
		static @Nullable SpriteSet bolt;

		private final SpriteSet sprites;

		private Sprites(SpriteSet sprites) {
			this.sprites = sprites;
		}

		static Sprites drop(SpriteSet sprites) {
			drop = sprites;
			return new Sprites(sprites);
		}

		static Sprites bone(SpriteSet sprites) {
			bone = sprites;
			return new Sprites(sprites);
		}

		static Sprites bolt(SpriteSet sprites) {
			bolt = sprites;
			return new Sprites(sprites);
		}

		@Override
		public Particle createParticle(
				SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random
		) {
			return new BloodDrop(level, new Vec3(x, y, z), new Vec3(xd, yd, zd), this.sprites.get(random), 0xFFFFFF, 0.08F, 0.0F);
		}
	}
}
