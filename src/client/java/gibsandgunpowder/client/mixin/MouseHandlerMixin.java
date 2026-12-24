package gibsandgunpowder.client.mixin;

import gibsandgunpowder.client.GunFeel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	/** Runs once per frame, right after the player's own mouse movement has been applied. */
	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void gibs$applyRecoil(CallbackInfo info) {
		GunFeel.frame(Minecraft.getInstance());
	}
}
