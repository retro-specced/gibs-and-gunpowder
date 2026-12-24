package gibsandgunpowder.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.gun.GunStats;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Recoil, aiming, spinning barrels and reload movement. Updated every frame, so it stays smooth at any frame rate. */
public final class GunFeel {
	/** Share of each kick the aim recovers by itself. The rest is the player's job to pull back down. */
	private static final float RECOVERED = 0.65F;
	private static final float RISE_SPEED = 32.0F;
	private static final float RECOVERY_SPEED = 6.0F;
	private static final float KICK_FADE_SPEED = 9.0F;
	/** How far repeated shots can stack up, relative to one shot and overall. */
	private static final float MAX_KICK = 1.6F;
	private static final float KICK_LIMIT = 2.6F;
	private static final float AIM_SPEED = 14.0F;
	private static final float AIMED_RECOIL = 0.7F;
	/** A scope magnifies recoil as much as everything else, so it needs far less. */
	private static final float SCOPED_RECOIL = 0.25F;
	private static final float AIMED_VIEW = 0.8F;
	private static final float SCOPED_VIEW = 0.12F;
	private static final float FLASH_SECONDS = 0.07F;
	private static final float FLASH_SIZE = 0.13F;
	private static final RenderType[] FLASHES = {flash(0), flash(1)};
	/** Where the game puts the hand, in blocks from the eye. */
	private static final float HAND_X = 0.56F;
	private static final float HAND_Y = -0.52F;
	private static final int BARREL_FRAMES = 4;
	private static final float BARREL_FRAMES_PER_SECOND = 60.0F;
	private static final long OTHERS_SPIN_MILLIS = 300;
	/** Player.turn multiplies mouse movement by this to get degrees. */
	private static final double DEGREES_PER_MOUSE_UNIT = 0.15;

	/** Where the aim should be pushed to, in degrees up and sideways. */
	private static float climbTarget;
	private static float swayTarget;
	/** The part of that push that fades away again. */
	private static float climbFading;
	private static float swayFading;
	/** How much of the push has reached the camera so far. */
	private static float climbApplied;
	private static float swayApplied;
	private static float kick;
	private static float flashSeconds;
	private static int flashSprite;
	private static float flashRoll;
	private static float reloadSeconds;
	private static float reloadElapsed;
	private static boolean aiming;
	private static float aim;
	private static boolean triggerHeld;
	private static float spin;
	private static float barrels;
	private static final Int2LongMap LAST_SHOT = new Int2LongOpenHashMap();
	private static long lastFrame;

	private GunFeel() {
	}

	public static void reset() {
		climbTarget = swayTarget = climbFading = swayFading = climbApplied = swayApplied = kick = flashSeconds = aim = spin = 0.0F;
		reloadSeconds = 0.0F;
		aiming = triggerHeld = false;
		LAST_SHOT.clear();
	}

	public static void fired(GunStats stats) {
		GunStats.Recoil recoil = stats.recoil();
		float control = !aiming ? 1.0F : stats.isScoped() ? SCOPED_RECOIL : AIMED_RECOIL;
		float climb = recoil.climb() * control * (0.85F + (float) Math.random() * 0.3F);
		float sway = recoil.sway() * control * ((float) Math.random() * 2.0F - 1.0F);
		climbTarget += climb;
		swayTarget += sway;
		climbFading += climb * RECOVERED;
		swayFading += sway * RECOVERED;
		kick = Math.min(Math.min(MAX_KICK * recoil.kick(), KICK_LIMIT), kick + recoil.kick());
		flashSeconds = FLASH_SECONDS;
		flashSprite = 1 - flashSprite;
		flashRoll = (float) Math.random() * 360.0F;
	}

	/** Remembers that someone fired, so their gatling gun can be shown turning. */
	static void sawShot(LivingEntity shooter) {
		LAST_SHOT.put(shooter.getId(), System.currentTimeMillis());
	}

	/** When this creature was last seen firing, or 0 if it hasn't been. */
	public static long lastShot(LivingEntity shooter) {
		return LAST_SHOT.getOrDefault(shooter.getId(), 0L);
	}

	public static void setReloading(int ticks) {
		reloadSeconds = ticks / 20.0F;
		reloadElapsed = 0.0F;
	}

	static void setInput(boolean isAiming, boolean isTriggerHeld) {
		aiming = isAiming;
		triggerHeld = isTriggerHeld;
	}

	public static boolean isAiming() {
		return aiming;
	}

	/** Progress from 0 to 1, or -1 when not reloading. */
	public static float reloadProgress() {
		return reloadSeconds > 0.0F ? Math.min(1.0F, reloadElapsed / reloadSeconds) : -1.0F;
	}

	/** Whether the player is looking through a scope right now. */
	public static boolean isScoped(LocalPlayer player) {
		return aiming && aim > 0.75F && player.getMainHandItem().getItem() instanceof GunItem gun && gun.stats().isScoped();
	}

	/** How much of the normal field of view to show. */
	public static float viewScale(LocalPlayer player) {
		return isScoped(player) ? SCOPED_VIEW : aiming ? AIMED_VIEW : 1.0F;
	}

	static float barrelFrame(@Nullable LivingEntity owner) {
		if (owner == null) {
			return 0.0F;
		}

		if (owner == Minecraft.getInstance().player) {
			return (int) barrels % BARREL_FRAMES;
		}

		long now = System.currentTimeMillis();
		return now - LAST_SHOT.getOrDefault(owner.getId(), 0L) < OTHERS_SPIN_MILLIS ? now / 17 % BARREL_FRAMES : 0.0F;
	}

	public static void frame(Minecraft minecraft) {
		long now = System.nanoTime();
		float seconds = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
		lastFrame = now;
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.isPaused()) {
			return;
		}

		if (reloadSeconds > 0.0F) {
			reloadElapsed += seconds;
			if (reloadElapsed >= reloadSeconds) {
				reloadSeconds = 0.0F;
			}
		}

		flashSeconds -= seconds;
		kick *= fade(KICK_FADE_SPEED, seconds);
		aim += ((aiming ? 1.0F : 0.0F) - aim) * (1.0F - fade(AIM_SPEED, seconds));
		boolean spinning = triggerHeld && reloadSeconds <= 0.0F && player.getMainHandItem().getItem() instanceof GunItem gun
				&& gun.stats().spinUp() > 0 && GunItem.loaded(player.getMainHandItem()) > 0;
		spin = Math.clamp(spin + (spinning ? seconds : -seconds), 0.0F, 1.0F);
		barrels = (barrels + spin * BARREL_FRAMES_PER_SECOND * seconds) % BARREL_FRAMES;

		float recovery = 1.0F - fade(RECOVERY_SPEED, seconds);
		climbTarget -= climbFading * recovery;
		swayTarget -= swayFading * recovery;
		climbFading -= climbFading * recovery;
		swayFading -= swayFading * recovery;

		float rise = 1.0F - fade(RISE_SPEED, seconds);
		float climb = (climbTarget - climbApplied) * rise;
		float sway = (swayTarget - swayApplied) * rise;
		climbApplied += climb;
		swayApplied += sway;
		if (climb != 0.0F || sway != 0.0F) {
			player.turn(sway / DEGREES_PER_MOUSE_UNIT, -climb / DEGREES_PER_MOUSE_UNIT);
		}
	}

	private static float fade(float speed, float seconds) {
		return (float) Math.exp(-speed * seconds);
	}

	/** Moves the first-person gun: up to the eye to aim, back when fired, and tilted while reloading. */
	public static void applyToHand(PoseStack poseStack, GunItem gun, HumanoidArm arm) {
		if (aim > 0.001F && gun.stats().canAim()) {
			GunVisuals visuals = GunVisuals.of(gun);
			float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
			poseStack.translate((-HAND_X * side - visuals.sightX()) * aim, (-HAND_Y - visuals.sightY() - 0.01F) * aim, 0.0F);
		}

		float jump = kick * (1.0F - 0.5F * aim);
		poseStack.translate(0.0F, jump * 0.02F, jump * 0.16F);
		poseStack.rotateDegrees(Axis.XP, jump * 16.0F);

		float progress = reloadProgress();
		if (progress >= 0.0F) {
			float lowered = Math.clamp(Math.min(progress / 0.2F, (1.0F - progress) / 0.2F), 0.0F, 1.0F);
			// Loading shell by shell restarts the bar each time, so hold the gun still instead of bobbing it.
			lowered = gun.stats().isLoadedSingly() ? 0.7F : lowered * lowered * (3.0F - 2.0F * lowered);
			poseStack.translate(0.0F, -0.04F * lowered, -0.05F * lowered);
			poseStack.rotateDegrees(Axis.XP, 22.0F * lowered);
			poseStack.rotateDegrees(Axis.ZP, 12.0F * lowered);
		}
	}

	/** Draws the muzzle flash as part of the held gun, so it stays on the barrel however the gun moves. */
	public static void submitFlash(PoseStack poseStack, SubmitNodeCollector collector, GunItem gun) {
		if (flashSeconds <= 0.0F) {
			return;
		}

		GunVisuals visuals = GunVisuals.of(gun);
		float size = FLASH_SIZE * (0.7F + 0.3F * gun.stats().recoil().kick());
		poseStack.pushPose();
		poseStack.translate(visuals.muzzleX(), visuals.muzzleY(), visuals.muzzleZ() - 0.04F);
		poseStack.rotateDegrees(Axis.ZP, flashRoll);
		collector.submitCustomGeometry(poseStack, FLASHES[flashSprite], (pose, buffer) -> {
			corner(buffer, pose, -size, -size, 0.0F, 1.0F);
			corner(buffer, pose, size, -size, 1.0F, 1.0F);
			corner(buffer, pose, size, size, 1.0F, 0.0F);
			corner(buffer, pose, -size, size, 0.0F, 0.0F);
		});
		poseStack.popPose();
	}

	private static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v) {
		buffer.addVertex(pose, x, y, 0.0F)
				.setColor(-1)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT)
				// Always "facing up", so the game lights it fully however the gun is tilted.
				.setNormal(0.0F, 1.0F, 0.0F);
	}

	private static RenderType flash(int sprite) {
		return RenderTypes.entityTranslucentEmissive(GibsAndGunpowder.id("textures/particle/muzzle_flash_" + sprite + ".png"));
	}
}
