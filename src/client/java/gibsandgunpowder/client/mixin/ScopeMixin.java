package gibsandgunpowder.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gibsandgunpowder.client.GunFeel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class ScopeMixin {
	/** Counts as using a spyglass, which brings the scope overlay, steadier mouse and hidden gun with it. */
	@ModifyReturnValue(method = "isScoping", at = @At("RETURN"))
	private boolean gibs$lookThroughScope(boolean original) {
		return original || (Object) this instanceof LocalPlayer player && GunFeel.isScoped(player);
	}
}
