package gibsandgunpowder.client;

import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.network.ShotPayload;
import gibsandgunpowder.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class ShotEffects {
	private ShotEffects() {
	}

	static void play(Minecraft minecraft, ShotPayload shot) {
		ClientLevel level = minecraft.level;
		if (level == null || !(level.getEntity(shot.shooterId()) instanceof LivingEntity shooter)) {
			return;
		}

		boolean isMe = shooter == minecraft.player;
		if (isMe && minecraft.player.getMainHandItem().getItem() instanceof GunItem gun) {
			GunFeel.fired(gun.stats());
			playOwnShot(minecraft, gun.stats().fireSound());
		}

		GunFeel.sawShot(shooter);
		Vec3 eye = shooter.getEyePosition();
		Vec3 look = shooter.getLookAngle();
		Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
		boolean firstPerson = isMe && minecraft.options.getCameraType().isFirstPerson();
		Vec3 muzzle = eye.add(look.scale(1.4)).add(right.scale(0.25)).add(0.0, -0.15, 0.0);
		// In first person the flash is drawn on the gun itself, and smoke would only block the view.
		if (!firstPerson) {
			level.addParticle(ModParticles.MUZZLE_FLASH, muzzle.x, muzzle.y, muzzle.z, 0.0, 0.0, 0.0);
			level.addParticle(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, look.x * 0.05, 0.02, look.z * 0.05);
		}

		// Share the tracers out, so a shotgun blast isn't a wall of particles.
		double spacing = shot.impacts().size() > 1 ? 7.0 : 4.0;
		for (ShotPayload.Impact impact : shot.impacts()) {
			drawImpact(level, eye, impact, spacing);
		}
	}

	/** Plays the shot at full volume inside the player's head, not at a spot in the world. */
	private static void playOwnShot(Minecraft minecraft, SoundEvent sound) {
		float pitch = 0.95F + minecraft.level.getRandom().nextFloat() * 0.1F;
		minecraft.getSoundManager().play(new SimpleSoundInstance(
				sound.location(), SoundSource.PLAYERS, 1.0F, pitch, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true
		));
	}

	private static void drawImpact(ClientLevel level, Vec3 eye, ShotPayload.Impact impact, double spacing) {
		Vec3 path = impact.end().subtract(eye);
		double length = path.length();
		if (length < 0.01) {
			return;
		}

		Vec3 direction = path.scale(1.0 / length);
		// The tracer starts a little way out, so it never blocks the shooter's view.
		for (double distance = 3.0 + level.getRandom().nextDouble() * 2.0; distance < Math.min(length, 64.0); distance += spacing) {
			Vec3 point = eye.add(direction.scale(distance));
			level.addParticle(ParticleTypes.CRIT, point.x, point.y, point.z, direction.x, direction.y, direction.z);
		}

		if (impact.hitBlock()) {
			BlockPos pos = BlockPos.containing(impact.end().add(direction.scale(0.05)));
			BlockState block = level.getBlockState(pos);
			if (!block.isAir()) {
				for (int i = 0; i < 6; i++) {
					level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), impact.end().x, impact.end().y, impact.end().z, 0.0, 0.0, 0.0);
				}
			}
		}
	}
}
