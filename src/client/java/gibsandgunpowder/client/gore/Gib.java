package gibsandgunpowder.client.gore;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A loose body part. It exists only on this player's screen and can't affect the game. */
final class Gib {
	private static final RenderType FLESH = RenderTypes.entityCutout(GibsAndGunpowder.id("textures/gore/flesh.png"));
	private static final RenderType BONE = RenderTypes.entityCutout(GibsAndGunpowder.id("textures/gore/bone_end.png"));
	private static final double GRAVITY = 0.05;
	private static final double BOUNCE = 0.42;
	private static final int LIFETIME = 400;
	private static final int SHRINK_TICKS = 20;

	private final BodyParts.Piece piece;
	private final BloodStyle style;
	private final Vector3f middle;
	private final double radius;
	private final Vector3f spinAxis;
	private float spinSpeed;
	private Vec3 position;
	private Vec3 lastPosition;
	private Vec3 velocity;
	private Quaternionf rotation;
	private Quaternionf lastRotation;
	private boolean landed;
	private boolean resting;
	private int age;

	Gib(BodyParts.Piece piece, BloodStyle style, Vec3 feet, Vec3 velocity, RandomSource random) {
		this.piece = piece;
		this.style = style;
		this.middle = piece.bounds().centre().div(16.0F);
		// Collide as a small cube, so limbs settle on the floor and don't hover on their longest side.
		Vector3f size = piece.bounds().size();
		this.radius = Math.clamp(Math.min(size.x, Math.min(size.y, size.z)) / 32.0F * piece.scale(), 0.04F, 0.6F);
		this.position = feet.add(piece.centre().x, piece.centre().y, piece.centre().z);
		this.lastPosition = this.position;
		this.velocity = velocity;
		this.rotation = new Quaternionf(piece.rotation());
		this.lastRotation = new Quaternionf(this.rotation);
		this.spinAxis = new Vector3f(random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.5F).normalize();
		this.spinSpeed = 0.2F + random.nextFloat() * 0.35F;
	}

	BloodStyle style() {
		return this.style;
	}

	boolean isBleeding() {
		return !this.resting && this.age < 40;
	}

	Vec3 position() {
		return this.position;
	}

	double radius() {
		return this.radius;
	}

	/** True once, on the tick it first hits the floor. */
	boolean justLanded() {
		return this.landed;
	}

	/** Moves the part one tick. Returns false once it should disappear. */
	boolean tick(ClientLevel level) {
		this.age++;
		this.lastPosition = this.position;
		this.lastRotation = new Quaternionf(this.rotation);
		boolean hadLanded = this.landed || this.resting;
		this.landed = false;

		this.velocity = this.velocity.add(0.0, -GRAVITY, 0.0).scale(0.98);
		AABB box = AABB.ofSize(this.position, this.radius * 2.0, this.radius * 2.0, this.radius * 2.0);
		Vec3 moved = Entity.collideBoundingBox(CollisionContext.empty(), this.velocity, box, level, List.of());
		this.position = this.position.add(moved);

		boolean hitX = !Mth.equal(moved.x, this.velocity.x);
		boolean hitY = !Mth.equal(moved.y, this.velocity.y);
		boolean hitZ = !Mth.equal(moved.z, this.velocity.z);
		boolean onGround = hitY && this.velocity.y < 0.0;
		this.landed = onGround && !hadLanded && this.velocity.y < -0.12;
		double friction = onGround ? 0.7 : 1.0;
		double bounceY = hitY ? -this.velocity.y * BOUNCE : this.velocity.y;
		if (onGround && bounceY < 0.08) {
			bounceY = 0.0;
		}

		this.velocity = new Vec3(
				(hitX ? -this.velocity.x * BOUNCE : this.velocity.x) * friction,
				bounceY,
				(hitZ ? -this.velocity.z * BOUNCE : this.velocity.z) * friction
		);
		if (onGround) {
			this.spinSpeed *= 0.55F;
		}

		this.resting = onGround && this.velocity.lengthSqr() < 0.0004;
		if (!this.resting) {
			this.rotation = new Quaternionf().rotationAxis(this.spinSpeed, this.spinAxis).mul(this.rotation);
		}

		return this.age < LIFETIME;
	}

	void submit(PoseStack poseStack, SubmitNodeCollector collector, ClientLevel level, Vec3 camera, float partialTicks) {
		float shrink = Math.min(1.0F, (LIFETIME - this.age - partialTicks) / SHRINK_TICKS);
		if (shrink <= 0.0F) {
			return;
		}

		Vec3 at = this.lastPosition.lerp(this.position, partialTicks);
		float size = this.piece.scale() * shrink;
		int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(at));
		poseStack.pushPose();
		poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		poseStack.rotate(new Quaternionf(this.lastRotation).slerp(this.rotation, partialTicks));
		// Mob models are built upside down and mirrored, so flip them the way the mob renderer does.
		poseStack.scale(-size, -size, size);
		poseStack.translate(-this.middle.x, -this.middle.y, -this.middle.z);
		collector.submitModelPart(this.piece.part(), poseStack, this.piece.skin(), light, OverlayTexture.NO_OVERLAY, null);
		if (this.style.flesh() && this.piece.stump() != null) {
			collector.submitModelPart(this.piece.stump().flesh(), poseStack, FLESH, light, OverlayTexture.NO_OVERLAY, null, 0xFF000000 | this.style.accent());
			collector.submitModelPart(this.piece.stump().bone(), poseStack, BONE, light, OverlayTexture.NO_OVERLAY, null);
		}

		poseStack.popPose();
	}
}
