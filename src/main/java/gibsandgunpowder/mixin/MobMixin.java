package gibsandgunpowder.mixin;

import gibsandgunpowder.gun.GunItem;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class MobMixin {
	/** Mobs leave guns on the ground, so dying near them doesn't hand over your arsenal. */
	@Inject(method = "canHoldItem", at = @At("HEAD"), cancellable = true)
	private void gibs$leaveGuns(ItemStack stack, CallbackInfoReturnable<Boolean> info) {
		if (stack.getItem() instanceof GunItem) {
			info.setReturnValue(false);
		}
	}
}
