package gibsandgunpowder.client.mixin;

import gibsandgunpowder.client.gore.GoreManager;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class NoPoofMixin {
	/** Skips the puff of smoke that would otherwise appear where a burst mob used to be. */
	@Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
	private void gibs$noPoof(CallbackInfo info) {
		if (GoreManager.hasBurst((LivingEntity) (Object) this)) {
			info.cancel();
		}
	}
}
