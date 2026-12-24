package gibsandgunpowder.combat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.gun.GunStats;
import gibsandgunpowder.mob.MobGunStats;
import gibsandgunpowder.network.ShotPayload;
import gibsandgunpowder.projectile.ChickenBomb;
import gibsandgunpowder.projectile.Rocket;
import gibsandgunpowder.registry.ModEntities;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Works out what each shot does. Runs on the server only. */
public final class Ballistics {
	public static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, GibsAndGunpowder.id("bullet"));

	private Ballistics() {
	}

	/** What a bullet can do, which differs between a player's gun and the same gun held by a mob. */
	private record Power(float damage, float headshotMultiplier, double range) {
	}

	/** Everything one trigger pull did to one target. Pellets are added up, so armour and knockback apply once. */
	private static final class Wound {
		float damage;
		/** The same without any headshot bonus. */
		float plainDamage;
		boolean head;
		Vec3 where = Vec3.ZERO;
	}

	/** Fires one shot from the shooter's eyes along their view. */
	public static void fire(ServerLevel level, LivingEntity shooter, GunStats stats, boolean aiming) {
		// Everyone else hears it from where the shooter is, up to 64 blocks away. The shooter's own game
		// plays it directly in their ears instead, in ShotEffects.
		level.playSound(shooter, shooter, stats.fireSound(), SoundSource.PLAYERS, 4.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		Vec3 from = shooter.getEyePosition();
		Vec3 look = shooter.getLookAngle();
		float spread = stats.spread(aiming);
		switch (stats.shot()) {
			case BULLET -> {
				List<Vec3> directions = new ArrayList<>(stats.pellets());
				for (int i = 0; i < stats.pellets(); i++) {
					directions.add(withSpread(look, spread, level.getRandom()));
				}

				fireBullets(level, shooter, from, directions, stats);
			}
			case ROCKET -> launch(level, shooter, new Rocket(ModEntities.ROCKET, level), withSpread(look, spread, level.getRandom()), Rocket.SPEED);
			case CHICKEN -> launch(level, shooter, new ChickenBomb(ModEntities.CHICKEN_BOMB, level), withSpread(look, spread, level.getRandom()), ChickenBomb.SPEED);
		}
	}

	private static void launch(ServerLevel level, LivingEntity shooter, Projectile projectile, Vec3 direction, float speed) {
		projectile.setOwner(shooter);
		Vec3 start = shooter.getEyePosition().add(direction.scale(0.6)).add(0.0, -0.2, 0.0);
		projectile.setPos(start);
		projectile.shoot(direction.x, direction.y, direction.z, speed, 0.0F);
		level.addFreshEntity(projectile);
		sendShot(shooter, List.of());
	}

	/**
	 * Fires a mob's gun at a point, which may not be where its target is any more.
	 *
	 * @param allowance the most this shot may take from the target
	 * @return how much it did take, before armour and difficulty
	 */
	public static float fireFromMob(ServerLevel level, Mob mob, LivingEntity target, Vec3 aimAt, MobGunStats gun, float allowance) {
		GunStats stats = gun.gun().stats();
		level.playSound(null, mob, stats.fireSound(), SoundSource.HOSTILE, 3.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		Vec3 from = mob.getEyePosition();
		Vec3 look = aimAt.subtract(from).normalize();
		if (gun.isRocket()) {
			Rocket rocket = new Rocket(ModEntities.ROCKET, level);
			rocket.limitDamage(gun.turnLimit());
			launch(level, mob, rocket, withSpread(look, gun.spread(), level.getRandom()), Rocket.SPEED);
			return 0.0F;
		}

		// Mobs get no headshot bonus.
		Power power = new Power(gun.damage(), 1.0F, stats.range());
		Map<Entity, Wound> wounds = new LinkedHashMap<>();
		List<ShotPayload.Impact> impacts = new ArrayList<>();
		for (int i = 0; i < stats.pellets(); i++) {
			impacts.add(trace(level, mob, from, withSpread(look, gun.spread(), level.getRandom()), power, wounds));
		}

		Wound toTarget = wounds.get(target);
		if (toTarget != null) {
			toTarget.damage = Math.min(toTarget.damage, allowance);
		}

		wound(level, mob, wounds, look, stats);
		sendShot(mob, impacts);
		return toTarget == null ? 0.0F : toTarget.damage;
	}

	/** Traces the bullets of one shot and applies their damage together. */
	public static void fireBullets(ServerLevel level, LivingEntity shooter, Vec3 from, List<Vec3> directions, GunStats stats) {
		Power power = new Power(stats.damage(), stats.headshotMultiplier(), stats.range());
		Map<Entity, Wound> wounds = new LinkedHashMap<>();
		List<ShotPayload.Impact> impacts = new ArrayList<>();
		for (Vec3 direction : directions) {
			impacts.add(trace(level, shooter, from, direction, power, wounds));
		}

		wound(level, shooter, wounds, directions.getFirst(), stats);
		sendShot(shooter, impacts);
	}

	private static void wound(ServerLevel level, LivingEntity shooter, Map<Entity, Wound> wounds, Vec3 look, GunStats stats) {
		wounds.forEach((hit, wound) -> {
			if (wound.damage <= 0.0F) {
				return;
			}

			float healthBefore = hit instanceof LivingEntity living ? living.getHealth() : 0.0F;
			boolean hurt = hit.hurtServer(level, level.damageSources().source(BULLET, shooter), wound.damage);
			if (hurt && hit instanceof LivingEntity victim) {
				Gore.send(victim, Gore.kindOf(victim, stats, wound.head, wound.plainDamage, healthBefore), wound.where, look);
			}
		});
	}

	/** Mobs on the same side shoot past each other. Otherwise every volley would start a brawl. */
	private static boolean canHit(LivingEntity shooter, Entity entity) {
		return !entity.isSpectator() && entity.canBeHitByProjectile()
				&& !(shooter instanceof Raider && entity instanceof Raider) && !(shooter instanceof AbstractPiglin && entity instanceof AbstractPiglin);
	}

	private static ShotPayload.Impact trace(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 direction, Power power, Map<Entity, Wound> wounds) {
		Vec3 to = from.add(direction.scale(power.range));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
		if (hitBlock) {
			to = blockHit.getLocation();
		}

		// Heads can stick out of a mob's hitbox, as a cow's does, so check both.
		Entity nearest = null;
		Vec3 nearestPoint = to;
		boolean headshot = false;
		for (Entity entity : level.getEntities(shooter, new AABB(from, to).inflate(2.0), entity -> canHit(shooter, entity))) {
			AABB body = entity.getBoundingBox();
			Vec3 bodyPoint = body.contains(from) ? from : body.clip(from, to).orElse(null);
			Vec3 headPoint = entity instanceof LivingEntity living ? Headshots.hit(living, from, to).orElse(null) : null;
			Vec3 point = bodyPoint == null || headPoint != null && from.distanceToSqr(headPoint) < from.distanceToSqr(bodyPoint) ? headPoint : bodyPoint;
			if (point != null && (nearest == null || from.distanceToSqr(point) < from.distanceToSqr(nearestPoint))) {
				nearest = entity;
				nearestPoint = point;
				headshot = headPoint != null;
			}
		}

		if (nearest == null) {
			return new ShotPayload.Impact(to, hitBlock);
		}

		Wound wound = wounds.computeIfAbsent(nearest, entity -> new Wound());
		wound.plainDamage += power.damage;
		wound.damage += power.damage * (headshot ? power.headshotMultiplier : 1.0F);
		wound.head |= headshot;
		wound.where = nearestPoint;
		return new ShotPayload.Impact(nearestPoint, false);
	}

	private static void sendShot(LivingEntity shooter, List<ShotPayload.Impact> impacts) {
		ShotPayload shot = new ShotPayload(shooter.getId(), impacts);
		Gore.watching(shooter).forEach(player -> ServerPlayNetworking.send(player, shot));
	}

	private static Vec3 withSpread(Vec3 direction, float degrees, RandomSource random) {
		double error = Math.toRadians(degrees) * 0.5;
		return direction.add(random.nextGaussian() * error, random.nextGaussian() * error, random.nextGaussian() * error).normalize();
	}
}
