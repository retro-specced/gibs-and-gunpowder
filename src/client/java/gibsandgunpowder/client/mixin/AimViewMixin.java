package gibsandgunpowder.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gibsandgunpowder.client.GunFeel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayer.class)
abstract class AimViewMixin {
	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	private float gibs$zoomWhenAiming(float original, boolean firstPerson, float effectScale) {
		return firstPerson && (Object) this instanceof LocalPlayer player ? original * GunFeel.viewScale(player) : original;
	}
}
