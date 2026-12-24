package gibsandgunpowder.mixin;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.mob.GunAttackGoal;
import gibsandgunpowder.mob.MobArming;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Pillager.class)
abstract class PillagerMixin extends AbstractIllager {
	private PillagerMixin(EntityType<? extends AbstractIllager> type, Level level) {
		super(type, level);
	}

	/** Only does anything while the pillager is holding a gun, so crossbow pillagers are unchanged. */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void gibs$learnToShoot(CallbackInfo info) {
		this.goalSelector.addGoal(3, new GunAttackGoal<>((Pillager) (Object) this, true));
	}

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void gibs$maybeArm(
			ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group, CallbackInfoReturnable<SpawnGroupData> info
	) {
		MobArming.onSpawn((Pillager) (Object) this, level, difficulty);
	}

	@Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
	private void gibs$holdGun(CallbackInfoReturnable<IllagerArmPose> info) {
		Pillager self = (Pillager) (Object) this;
		if (self.getMainHandItem().getItem() instanceof GunItem && !self.isChargingCrossbow()) {
			info.setReturnValue(IllagerArmPose.CROSSBOW_HOLD);
		}
	}
}
