package gibsandgunpowder.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws a rocket, grenade or chicken as a 3D model that points where it's going. */
final class GunProjectileRenderer<T extends Entity> extends EntityRenderer<T, GunProjectileRenderer.State> {
	static final class State extends EntityRenderState {
		final ItemStackRenderState model = new ItemStackRenderState();
		float yaw;
		float pitch;
		float tumble;
	}

	private final ItemModelResolver resolver;
	private final String modelName;
	private @Nullable ItemStack stack;
	private final float scale;
	private final float tumbleSpeed;

	GunProjectileRenderer(EntityRendererProvider.Context context, String model, float scale, float tumbleSpeed) {
		super(context);
		this.resolver = context.getItemModelResolver();
		this.modelName = model;
		this.scale = scale;
		this.tumbleSpeed = tumbleSpeed;
	}

	/** Never leaves this renderer: it's only a way to ask for a model by name. Made on first use, because items aren't ready when renderers load. */
	private ItemStack modelStack() {
		if (this.stack == null) {
			this.stack = new ItemStack(Items.STICK);
			this.stack.set(DataComponents.ITEM_MODEL, GibsAndGunpowder.id(this.modelName));
		}

		return this.stack;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		this.resolver.updateForNonLiving(state.model, this.modelStack(), ItemDisplayContext.NONE, entity);
		Vec3 motion = entity.getDeltaMovement();
		if (motion.horizontalDistanceSqr() > 1.0E-4) {
			state.yaw = (float) Math.toDegrees(Mth.atan2(motion.x, motion.z)) + 180.0F;
		}

		state.pitch = this.tumbleSpeed == 0.0F ? (float) Math.toDegrees(Mth.atan2(motion.y, motion.horizontalDistance())) : 0.0F;
		state.tumble = (entity.tickCount + partialTicks) * this.tumbleSpeed;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);
		poseStack.rotateDegrees(Axis.YP, state.yaw);
		poseStack.rotateDegrees(Axis.XP, state.pitch - state.tumble);
		poseStack.scale(this.scale, this.scale, this.scale);
		state.model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
