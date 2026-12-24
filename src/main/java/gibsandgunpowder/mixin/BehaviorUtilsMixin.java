package gibsandgunpowder.mixin;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.mob.GunAttackGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BehaviorUtils.class)
abstract class BehaviorUtilsMixin {
	/** Tells mobs like piglins how close they need to be with a gun, so they stop and shoot. */
	@Inject(method = "isWithinAttackRange", at = @At("HEAD"), cancellable = true)
	private static void gibs$gunRange(Mob body, LivingEntity target, int margin, CallbackInfoReturnable<Boolean> info) {
		if (body.getMainHandItem().getItem() instanceof GunItem) {
			info.setReturnValue(body.closerThan(target, GunAttackGoal.rangeAgainst(target) - margin));
		}
	}
}
