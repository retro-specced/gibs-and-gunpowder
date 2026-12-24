package gibsandgunpowder.client.gore;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import gibsandgunpowder.client.mixin.LivingEntityRendererInvoker;
import gibsandgunpowder.client.mixin.ModelPartAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Takes the game's own mob models apart. It works on any mob, because it reads the model instead of knowing each one. */
public final class BodyParts {
	/** A child part this much smaller than its parent is a nose or an ear, and stays attached. */
	private static final float LIMB_VOLUME = 0.12F;

	private BodyParts() {
	}

	/** The smallest and largest corner of a part's own cubes, in model pixels. */
	public record Bounds(Vector3f min, Vector3f max) {
		public Vector3f centre() {
			return new Vector3f(this.min).add(this.max).mul(0.5F);
		}

		Vector3f size() {
			return new Vector3f(this.max).sub(this.min);
		}

		float volume() {
			Vector3f size = this.size();
			return size.x * size.y * size.z;
		}

		boolean contains(Vector3f point) {
			return point.x > this.min.x && point.y > this.min.y && point.z > this.min.z && point.x < this.max.x && point.y < this.max.y && point.z < this.max.z;
		}
	}

	/** Raw ends for a severed part, both in the part's own space. */
	record Stump(ModelPart flesh, ModelPart bone) {
	}

	/**
	 * @param centre   where the piece's middle was, in blocks from the mob's feet
	 * @param rotation which way it was turned
	 */
	record Piece(ModelPart part, Bounds bounds, RenderType skin, @Nullable Stump stump, Vector3f centre, Quaternionf rotation, float scale) {
	}

	/** Called for each part with cubes, along with where it sits relative to the mob's feet. */
	public interface Visitor {
		void visit(String name, ModelPart part, Bounds bounds, Matrix4f pose);
	}

	/** Cuts a mob into pieces, posed exactly as it is now. Empty if it isn't drawn with a normal mob model. */
	static List<Piece> cut(LivingEntity mob) {
		List<Piece> pieces = new ArrayList<>();
		if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob) instanceof LivingEntityRenderer<?, ?, ?> renderer) {
			cut(renderer, mob, pieces);
		}

		return pieces;
	}

	private static void cut(LivingEntityRenderer<?, ?, ?> renderer, LivingEntity mob, List<Piece> pieces) {
		RenderType[] skin = new RenderType[1];
		walk(renderer, mob, texture -> skin[0] = texture, (name, part, bounds, pose) -> {
			Vector3f centre = pose.transformPosition(bounds.centre().div(16.0F));
			Vector3f scale = pose.getScale(new Vector3f());
			// Gib flips models over the way the mob renderer does, so take that half turn back out here.
			Quaternionf rotation = pose.getNormalizedRotation(new Quaternionf()).rotateZ((float) Math.PI);
			pieces.add(new Piece(detach(part, limbsOf(part, bounds)), bounds, skin[0], stump(bounds), centre, rotation, (scale.x + scale.y + scale.z) / 3.0F));
		});
	}

	/** Visits every separate body part of a mob in its current pose. */
	public static void walk(LivingEntityRenderer<?, ?, ?> renderer, LivingEntity mob, java.util.function.Consumer<RenderType> skin, Visitor visitor) {
		walkTyped(renderer, mob, skin, visitor);
	}

	@SuppressWarnings("unchecked")
	private static <T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> void walkTyped(
			LivingEntityRenderer<?, ?, ?> rawRenderer, LivingEntity mob, java.util.function.Consumer<RenderType> skin, Visitor visitor
	) {
		LivingEntityRenderer<T, S, M> renderer = (LivingEntityRenderer<T, S, M>) rawRenderer;
		// Adults and babies use different models, and taking a snapshot selects the right one.
		S state = renderer.createRenderState((T) mob, 1.0F);
		state.deathTime = 0.0F;
		M model = renderer.getModel();
		model.setupAnim(state);
		skin.accept(model.renderType(renderer.getTextureLocation(state)));

		// The same steps, in the same order, as LivingEntityRenderer.submit.
		LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;
		PoseStack poseStack = new PoseStack();
		poseStack.scale(state.scale, state.scale, state.scale);
		invoker.gibs$setupRotations(state, poseStack, state.bodyRot, state.scale);
		poseStack.scale(-1.0F, -1.0F, 1.0F);
		invoker.gibs$scale(state, poseStack);
		poseStack.translate(0.0F, EntityModel.MODEL_Y_OFFSET, 0.0F);
		visit("root", model.root(), poseStack, visitor);
	}

	private static void visit(String name, ModelPart part, PoseStack poseStack, Visitor visitor) {
		if (!part.visible) {
			return;
		}

		poseStack.pushPose();
		part.translateAndRotate(poseStack);
		Bounds bounds = part.skipDraw ? null : bounds(part);
		Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).gibs$children();
		Set<ModelPart> separate = bounds == null ? new HashSet<>(children.values()) : limbsOf(part, bounds);
		if (bounds != null) {
			visitor.visit(name, part, bounds, new Matrix4f(poseStack.last().pose()));
		}

		children.forEach((childName, child) -> {
			if (separate.contains(child)) {
				visit(childName, child, poseStack, visitor);
			}
		});
		poseStack.popPose();
	}

	/** Children big enough, and far enough out, to come off as pieces of their own. */
	private static Set<ModelPart> limbsOf(ModelPart part, Bounds bounds) {
		Set<ModelPart> limbs = new HashSet<>();
		for (ModelPart child : ((ModelPartAccessor) (Object) part).gibs$children().values()) {
			Bounds own = bounds(child);
			if (own == null) {
				if (!child.isEmpty() || child.getAllParts().stream().anyMatch(inner -> !inner.isEmpty())) {
					limbs.add(child);
				}
			} else if (own.volume() > bounds.volume() * LIMB_VOLUME && !bounds.contains(own.centre().add(child.x, child.y, child.z))) {
				limbs.add(child);
			}
		}

		return limbs;
	}

	/**
	 * Copies a part so it can be drawn on its own. The game shares one model between every mob of a
	 * type and re-poses it constantly, so drawing the original would copy whichever mob came last.
	 */
	private static ModelPart detach(ModelPart part, Set<ModelPart> without) {
		Map<String, ModelPart> children = new LinkedHashMap<>();
		((ModelPartAccessor) (Object) part).gibs$children().forEach((name, child) -> {
			if (!without.contains(child)) {
				ModelPart copy = detach(child, Set.of());
				copy.loadPose(child.storePose());
				copy.visible = child.visible;
				children.put(name, copy);
			}
		});
		ModelPart copy = new ModelPart(((ModelPartAccessor) (Object) part).gibs$cubes(), children);
		copy.skipDraw = part.skipDraw;
		return copy;
	}

	public static @Nullable Bounds bounds(ModelPart part) {
		List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).gibs$cubes();
		if (cubes.isEmpty()) {
			return null;
		}

		Vector3f min = new Vector3f(Float.MAX_VALUE);
		Vector3f max = new Vector3f(-Float.MAX_VALUE);
		for (ModelPart.Cube cube : cubes) {
			min.min(new Vector3f(cube.minX, cube.minY, cube.minZ));
			max.max(new Vector3f(cube.maxX, cube.maxY, cube.maxZ));
		}

		return new Bounds(min, max);
	}

	/** A part's joint is at its origin, so the face nearest the origin is where it was attached. */
	private static @Nullable Stump stump(Bounds bounds) {
		Vector3f centre = bounds.centre();
		Vector3f size = bounds.size();
		if (Math.min(size.x, Math.min(size.y, size.z)) < 1.5F) {
			return null;
		}

		int axis = -1;
		float strongest = 0.5F;
		for (int i = 0; i < 3; i++) {
			float pull = Math.abs(centre.get(i)) / (size.get(i) / 2.0F);
			if (pull > strongest) {
				strongest = pull;
				axis = i;
			}
		}

		if (axis < 0) {
			return null;
		}

		boolean atMin = centre.get(axis) > 0.0F;
		float edge = atMin ? bounds.min.get(axis) : bounds.max.get(axis);
		int across = (axis + 1) % 3;
		int along = (axis + 2) % 3;
		float boneWidth = Math.min(size.get(across), size.get(along)) * 0.3F;
		Vector3f fleshMin = new Vector3f(bounds.min).add(0.6F, 0.6F, 0.6F);
		Vector3f fleshSize = new Vector3f(size).sub(1.2F, 1.2F, 1.2F);
		fleshMin.setComponent(axis, atMin ? edge - 0.3F : edge - 0.2F);
		fleshSize.setComponent(axis, 0.5F);
		Vector3f boneMin = new Vector3f(centre).sub(boneWidth / 2.0F, boneWidth / 2.0F, boneWidth / 2.0F);
		Vector3f boneSize = new Vector3f(boneWidth);
		boneMin.setComponent(axis, atMin ? edge - 1.4F : edge);
		boneSize.setComponent(axis, 1.4F);
		return new Stump(cube(fleshMin, fleshSize), cube(boneMin, boneSize));
	}

	private static ModelPart cube(Vector3f min, Vector3f size) {
		return new ModelPart(List.of(new ModelPart.Cube(
				0, 0, min.x, min.y, min.z, size.x, size.y, size.z, 0.0F, 0.0F, 0.0F, false, 64.0F, 64.0F, EnumSet.allOf(Direction.class)
		)), Map.of());
	}
}
