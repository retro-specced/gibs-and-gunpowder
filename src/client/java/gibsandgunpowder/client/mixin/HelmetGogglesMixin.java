package gibsandgunpowder.client.mixin;

import gibsandgunpowder.client.GogglesView;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class HelmetGogglesMixin {
	@Shadow
	@Final
	protected ItemModelResolver itemModelResolver;

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL")
	)
	private void gibs$addGoggles(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo info) {
		ItemStack goggles = GogglesView.onHelmet(entity.getItemBySlot(EquipmentSlot.HEAD));
		if (goggles != null) {
			this.itemModelResolver.updateForLiving(state.headItem, goggles, ItemDisplayContext.HEAD, entity);
		}
	}
}
