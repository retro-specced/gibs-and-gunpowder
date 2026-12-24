package gibsandgunpowder.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gibsandgunpowder.client.gore.GoreManager;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class HideBurstMobsMixin {
	/** The body stays in the game for a second after death. Once it has burst, there's nothing left to draw. */
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean gibs$hideBurstMobs(boolean original, Entity entity) {
		return original && !GoreManager.hasBurst(entity);
	}
}
