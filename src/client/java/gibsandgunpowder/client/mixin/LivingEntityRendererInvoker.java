package gibsandgunpowder.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The parts of drawing a mob that depend on its type, such as turning, toppling and resizing. */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker {
	@Invoker("setupRotations")
	void gibs$setupRotations(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale);

	@Invoker("scale")
	void gibs$scale(LivingEntityRenderState state, PoseStack poseStack);
}
