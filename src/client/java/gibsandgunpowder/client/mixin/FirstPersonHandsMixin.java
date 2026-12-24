package gibsandgunpowder.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import gibsandgunpowder.client.GunFeel;
import gibsandgunpowder.gun.GunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsMixin {
	@Inject(
			method = "submitArmWithItem",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V")
	)
	private void gibs$moveGun(
			CallbackInfo info, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true) PoseStack poseStack,
			@Local(argsOnly = true) SubmitNodeCollector collector
	) {
		if (hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof GunItem gun) {
			GunFeel.applyToHand(poseStack, gun, Minecraft.getInstance().player.getMainArm());
			GunFeel.submitFlash(poseStack, collector, gun);
		}
	}
}
