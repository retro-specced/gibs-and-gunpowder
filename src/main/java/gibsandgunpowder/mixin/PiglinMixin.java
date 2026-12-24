package gibsandgunpowder.mixin;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.mob.GunAttackGoal;
import gibsandgunpowder.mob.MobArming;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Piglin.class)
abstract class PiglinMixin extends AbstractPiglin {
	private PiglinMixin(EntityType<? extends AbstractPiglin> type, Level level) {
		super(type, level);
	}

	@Shadow
	private boolean isChargingCrossbow() {
		throw new AssertionError();
	}

	/** Piglins walk around by a newer system than pillagers, so the gun only takes over their aim. */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void gibs$learnToShoot(EntityType<? extends AbstractPiglin> type, Level level, CallbackInfo info) {
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(0, new GunAttackGoal<>((Piglin) (Object) this, false));
		}
	}

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void gibs$maybeArm(
			ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group, CallbackInfoReturnable<SpawnGroupData> info
	) {
		MobArming.onSpawn((Piglin) (Object) this, level, difficulty);
	}

	/** Stops them running up to punch while they're holding a gun. */
	@Inject(method = "canUseNonMeleeWeapon", at = @At("HEAD"), cancellable = true)
	private void gibs$knowGuns(ItemStack stack, CallbackInfoReturnable<Boolean> info) {
		if (stack.getItem() instanceof GunItem) {
			info.setReturnValue(true);
		}
	}

	@Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
	private void gibs$holdGun(CallbackInfoReturnable<PiglinArmPose> info) {
		Piglin self = (Piglin) (Object) this;
		if (self.getMainHandItem().getItem() instanceof GunItem && self.isAggressive() && !this.isChargingCrossbow()) {
			info.setReturnValue(PiglinArmPose.CROSSBOW_HOLD);
		}
	}

	/** Piglins judge items by their own rules, so they need telling separately. */
	@Inject(method = "wantsToPickUp", at = @At("HEAD"), cancellable = true)
	private void gibs$leaveGuns(ServerLevel level, ItemStack stack, CallbackInfoReturnable<Boolean> info) {
		if (stack.getItem() instanceof GunItem) {
			info.setReturnValue(false);
		}
	}
}
