package gibsandgunpowder.mob;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;

import gibsandgunpowder.combat.Ballistics;
import gibsandgunpowder.combat.Gore;
import gibsandgunpowder.network.AimWarningPayload;
import gibsandgunpowder.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Fighting with a gun. Every shot or burst starts with a short warning that hiding cancels, and
 * lands where the target was, not where it is. That's what makes an instant bullet fair. Each mob
 * acts for itself, so a whole group can open fire together.
 */
public class GunAttackGoal<T extends PathfinderMob & CrossbowAttackMob> extends Goal {
	public static final int WARNING_TICKS = 10;
	/** Rest between one mob's own shots or bursts. A little of it is random, so groups don't fire in step. */
	public static final int REST_TICKS = 40;
	private static final int REST_VARIATION = 12;
	public static final double RANGE = 14.0;
	/** Targets standing in the dark are safe from further away, because they can't see what's shooting. */
	public static final double DARK_RANGE = 8.0;
	private static final int DARK = 5;
	private static final double TOO_CLOSE = 5.0;
	private static final int REACTION_TICKS = 7;
	private static final int RELOAD_TICKS = 60;
	private static final int LOST_SIGHT_TICKS = 5;
	/** How fast a burst sweeps towards its target, in blocks a tick. A walking player covers 0.22. */
	private static final double SWEEP_SPEED = 0.15;
	/** How far to the side a burst starts, so there's time to react to the first bullets. */
	private static final double SWEEP_START = 1.8;

	private enum Phase {
		READY, WARNING, FIRING, RELOADING
	}

	private final T mob;
	private final boolean moves;
	/** Where the target has been lately, oldest first. */
	private final Deque<Vec3> trail = new ArrayDeque<>();
	private Phase phase = Phase.READY;
	private int timer;
	private int roundsLeft;
	private int turnsUsed;
	private int rest;
	private float turnDamage;
	private int outOfSight;
	private boolean strafesLeft;
	private Vec3 sweep = Vec3.ZERO;
	private @Nullable LivingEntity lastTarget;

	/** @param moves whether this also decides where the mob walks. Piglins do that for themselves. */
	public GunAttackGoal(T mob, boolean moves) {
		this.mob = mob;
		this.moves = moves;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private @Nullable MobGunStats gun() {
		return MobGunStats.of(this.mob.getMainHandItem());
	}

	@Override
	public boolean canUse() {
		LivingEntity target = this.mob.getTarget();
		return target != null && target.isAlive() && this.gun() != null;
	}

	@Override
	public void start() {
		this.mob.setAggressive(true);
		this.trail.clear();
		this.outOfSight = 0;
	}

	@Override
	public void stop() {
		this.endTurn();
		this.mob.setAggressive(false);
		this.mob.setChargingCrossbow(false);
		if (this.moves) {
			this.mob.getNavigation().stop();
		}
	}

	/** How close a mob has to be to shoot at this target. */
	public static double rangeAgainst(LivingEntity target) {
		return target.level().getMaxLocalRawBrightness(target.blockPosition()) < DARK ? DARK_RANGE : RANGE;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		LivingEntity target = this.mob.getTarget();
		MobGunStats gun = this.gun();
		if (target == null || gun == null || !(this.mob.level() instanceof ServerLevel level)) {
			return;
		}

		if (this.lastTarget != target) {
			this.endTurn();
			this.trail.clear();
			this.lastTarget = target;
		}

		this.rest--;

		this.trail.addLast(target.getBoundingBox().getCenter());
		if (this.trail.size() > REACTION_TICKS) {
			this.trail.removeFirst();
		}

		boolean canSee = this.mob.getSensing().hasLineOfSight(target);
		this.outOfSight = canSee ? 0 : this.outOfSight + 1;
		double range = rangeAgainst(target);
		boolean inRange = canSee && this.mob.distanceToSqr(target) <= range * range;
		switch (this.phase) {
			case READY -> {
				if (inRange && this.rest <= 0) {
					this.phase = Phase.WARNING;
					this.timer = gun.warningTicks();
					this.warn(level, gun);
				}
			}
			case WARNING -> {
				if (this.outOfSight >= LOST_SIGHT_TICKS) {
					this.endTurn();
				} else if (--this.timer <= 0) {
					// Never open fire on something that's just ducked behind cover.
					if (canSee) {
						this.openFire(gun, target);
					}
				}
			}
			case FIRING -> {
				if (--this.timer <= 0) {
					this.fireRound(level, gun, target);
				}
			}
			case RELOADING -> {
				if (--this.timer <= 0) {
					this.playSound(level, ModSounds.MAGAZINE_IN);
					this.mob.setChargingCrossbow(false);
					this.turnsUsed = 0;
					this.phase = Phase.READY;
				}
			}
		}

		this.moveAndLook(target, inRange);
	}

	private void warn(ServerLevel level, MobGunStats gun) {
		this.playSound(level, ModSounds.MOB_AIM);
		AimWarningPayload warning = new AimWarningPayload(this.mob.getId(), gun.warningTicks());
		Gore.watching(this.mob).forEach(player -> ServerPlayNetworking.send(player, warning));
	}

	private void openFire(MobGunStats gun, LivingEntity target) {
		this.phase = Phase.FIRING;
		this.timer = 0;
		this.turnDamage = 0.0F;
		this.roundsLeft = gun.rounds();
		Vec3 aim = this.trail.getFirst();
		if (gun.isAutomatic()) {
			Vec3 path = aim.subtract(this.mob.getEyePosition()).multiply(1.0, 0.0, 1.0).normalize();
			// Start on the side the target came from, or either side if it's standing still.
			Vec3 side = new Vec3(-path.z, 0.0, path.x);
			double drift = side.dot(target.getBoundingBox().getCenter().subtract(aim));
			double sign = Math.abs(drift) > 0.05 ? -Math.signum(drift) : this.mob.getRandom().nextBoolean() ? 1.0 : -1.0;
			aim = aim.add(side.scale(SWEEP_START * sign));
		}

		this.sweep = aim;
	}

	private void fireRound(ServerLevel level, MobGunStats gun, LivingEntity target) {
		if (gun.isAutomatic()) {
			Vec3 gap = target.getBoundingBox().getCenter().subtract(this.sweep);
			double step = SWEEP_SPEED * gun.interval();
			this.sweep = gap.length() <= step ? this.sweep.add(gap) : this.sweep.add(gap.normalize().scale(step));
		}

		this.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, this.sweep);
		this.turnDamage += Ballistics.fireFromMob(level, this.mob, target, this.sweep, gun, Math.max(0.0F, gun.turnLimit() - this.turnDamage));
		this.timer = gun.interval();
		if (--this.roundsLeft <= 0) {
			this.endTurn();
			if (++this.turnsUsed >= gun.turns()) {
				this.phase = Phase.RELOADING;
				this.timer = RELOAD_TICKS;
				this.mob.setChargingCrossbow(true);
				this.playSound(level, ModSounds.MAGAZINE_OUT);
			}
		}
	}

	private void endTurn() {
		if (this.phase == Phase.WARNING || this.phase == Phase.FIRING) {
			this.phase = Phase.READY;
			this.rest = REST_TICKS + this.mob.getRandom().nextInt(REST_VARIATION);
		}
	}

	private void playSound(ServerLevel level, SoundEvent sound) {
		level.playSound(null, this.mob, sound, SoundSource.HOSTILE, 1.5F, 1.0F);
	}

	private void stopWalking() {
		this.mob.getNavigation().stop();
	}

	private void moveAndLook(LivingEntity target, boolean inRange) {
		if (this.phase == Phase.FIRING) {
			// Planted, and facing wherever the burst has got to.
			this.stopWalking();
			this.mob.getLookControl().setLookAt(this.sweep);
			return;
		}

		this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (this.phase == Phase.WARNING) {
			this.stopWalking();
			return;
		}

		if (!this.moves) {
			return;
		}

		if (!inRange) {
			this.mob.getNavigation().moveTo(target, 1.0);
			return;
		}

		this.mob.getNavigation().stop();
		if (this.mob.getRandom().nextInt(30) == 0) {
			this.strafesLeft = !this.strafesLeft;
		}

		float forwards = this.mob.distanceToSqr(target) < TOO_CLOSE * TOO_CLOSE ? -0.5F : 0.0F;
		this.mob.getMoveControl().strafe(forwards, this.strafesLeft ? 0.35F : -0.35F);
		this.mob.lookAt(target, 30.0F, 30.0F);
	}
}
