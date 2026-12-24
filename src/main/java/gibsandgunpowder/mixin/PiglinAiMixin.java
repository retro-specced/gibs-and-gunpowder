package gibsandgunpowder.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gibsandgunpowder.gun.GunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PiglinAi.class)
abstract class PiglinAiMixin {
	/** Only used to decide whether to back away from someone who gets too close. */
	@ModifyReturnValue(method = "hasCrossbow", at = @At("RETURN"))
	private static boolean gibs$orGun(boolean original, LivingEntity body) {
		return original || body.getMainHandItem().getItem() instanceof GunItem;
	}
}
