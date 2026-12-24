package gibsandgunpowder.combat;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import gibsandgunpowder.gun.GunStats;
import gibsandgunpowder.network.GorePayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Tells nearby players when something bleeds or bursts. How that looks is up to their own game. */
public final class Gore {
	/** A killing shot has to do this much more damage than needed, as a share of full health, to blow a mob apart. */
	private static final float OVERKILL = 0.35F;

	private Gore() {
	}

	public static void initialize() {
		// Every deadly explosion counts, so creepers and TNT make a mess as well.
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.is(DamageTypeTags.IS_EXPLOSION)) {
				Vec3 middle = victim.getBoundingBox().getCenter();
				send(victim, GorePayload.Kind.BURST, middle, awayFrom(source, middle));
			}
		});
	}

	private static Vec3 awayFrom(DamageSource source, Vec3 middle) {
		Vec3 blast = source.getSourcePosition();
		return blast == null ? Vec3.ZERO : middle.subtract(blast).normalize();
	}

	/**
	 * Headshots don't count towards overkill, or every one of them would burst the whole mob.
	 *
	 * @param stats        the gun that did it
	 * @param plainDamage  what the shot would have done without the headshot bonus
	 * @param healthBefore the mob's health before it was hit
	 */
	public static GorePayload.Kind kindOf(LivingEntity victim, GunStats stats, boolean headshot, float plainDamage, float healthBefore) {
		if (!victim.isDeadOrDying()) {
			return GorePayload.Kind.HIT;
		}

		// Point blank, a shotgun does this even when the last few pellets were all it needed.
		boolean pointBlank = stats.pellets() > 1 && plainDamage >= stats.damage() * stats.pellets() / 2.0F;
		if (pointBlank || plainDamage - healthBefore >= victim.getMaxHealth() * OVERKILL) {
			return GorePayload.Kind.BURST;
		}

		return headshot ? GorePayload.Kind.HEADSHOT : GorePayload.Kind.HIT;
	}

	static void send(LivingEntity victim, GorePayload.Kind kind, Vec3 where, Vec3 direction) {
		GorePayload gore = new GorePayload(victim.getId(), kind, where, direction);
		watching(victim).forEach(player -> ServerPlayNetworking.send(player, gore));
	}

	/** Everyone who can see the entity, including the entity itself if it's a player. */
	public static Collection<ServerPlayer> watching(Entity entity) {
		Set<ServerPlayer> players = new HashSet<>(PlayerLookup.tracking(entity));
		if (entity instanceof ServerPlayer self && self.connection != null) {
			players.add(self);
		}

		return players;
	}
}
