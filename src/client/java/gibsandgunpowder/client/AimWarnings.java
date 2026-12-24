package gibsandgunpowder.client;

import gibsandgunpowder.network.AimWarningPayload;
import gibsandgunpowder.registry.ModParticles;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Makes a mob's gun glint while it takes aim. It glows, so it gives the mob away in the dark. */
public final class AimWarnings {
	private static final Int2IntMap TICKS_LEFT = new Int2IntOpenHashMap();

	private AimWarnings() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(AimWarningPayload.TYPE, (payload, context) -> TICKS_LEFT.put(payload.mobId(), payload.ticks()));
		ClientTickEvents.END_LEVEL_TICK.register(AimWarnings::tick);
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((minecraft, level) -> TICKS_LEFT.clear());
	}

	/** Whether any gunman in view is about to fire. */
	public static boolean isAnyoneAiming() {
		return !TICKS_LEFT.isEmpty();
	}

	private static void tick(ClientLevel level) {
		for (ObjectIterator<Int2IntMap.Entry> warnings = TICKS_LEFT.int2IntEntrySet().iterator(); warnings.hasNext(); ) {
			Int2IntMap.Entry warning = warnings.next();
			int left = warning.getIntValue() - 1;
			if (left <= 0 || !(level.getEntity(warning.getIntKey()) instanceof LivingEntity mob) || !mob.isAlive()) {
				warnings.remove();
				continue;
			}

			warning.setValue(left);
			Vec3 look = mob.getLookAngle();
			Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
			Vec3 muzzle = mob.getEyePosition().add(look.scale(1.25)).add(right.scale(0.15)).add(0.0, -0.1, 0.0);
			level.addParticle(ModParticles.GLINT, muzzle.x, muzzle.y, muzzle.z, 0.0, 0.0, 0.0);
		}
	}
}
