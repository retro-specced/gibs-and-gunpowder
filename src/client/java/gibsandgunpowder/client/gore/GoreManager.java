package gibsandgunpowder.client.gore;

import java.util.ArrayList;
import java.util.List;

import gibsandgunpowder.network.GorePayload;
import gibsandgunpowder.registry.ModParticles;
import gibsandgunpowder.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Everything bloody that this player can currently see. Purely for show: nothing here can affect the game. */
public final class GoreManager {
	private static final int MAX_GIBS = 250;
	private static final int HIT_DROPS = 9;
	private static final int HEADSHOT_DROPS = 34;
	private static final int BURST_DROPS = 70;
	private static final int BURST_DEBRIS = 14;

	private static final List<Gib> GIBS = new ArrayList<>();
	/** Mobs that have burst, whose bodies shouldn't be drawn any more. */
	private static final IntSet BURST = new IntOpenHashSet();

	private GoreManager() {
	}

	public static void initialize() {
		GoreLevel.initialize();
		ParticleProviderRegistry.getInstance().register(ModParticles.BLOOD_DROP, BloodDrop.Sprites::drop);
		ParticleProviderRegistry.getInstance().register(ModParticles.BONE_SHARD, BloodDrop.Sprites::bone);
		ParticleProviderRegistry.getInstance().register(ModParticles.BOLT, BloodDrop.Sprites::bolt);
		ClientTickEvents.END_LEVEL_TICK.register(GoreManager::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(GoreManager::submit);
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((minecraft, level) -> clear());
	}

	static void clear() {
		GIBS.clear();
		BURST.clear();
		Splats.clear();
	}

	public static boolean hasBurst(Entity entity) {
		return BURST.contains(entity.getId());
	}

	public static int gibCount() {
		return GIBS.size();
	}

	public static int splatCount() {
		return Splats.count();
	}

	public static void handle(Minecraft minecraft, GorePayload gore) {
		ClientLevel level = minecraft.level;
		if (level == null || GoreLevel.current() == GoreLevel.OFF || !(level.getEntity(gore.entityId()) instanceof LivingEntity victim)) {
			return;
		}

		BloodStyle style = BloodStyle.of(victim);
		switch (gore.kind()) {
			case HIT -> spray(level, style, gore.position(), gore.direction(), HIT_DROPS, 0.28);
			case HEADSHOT -> {
				spray(level, style, gore.position(), gore.direction(), HEADSHOT_DROPS, 0.4);
				squelch(level, gore.position(), 0.7F, 1.3F);
			}
			case BURST -> burst(level, victim, gore.direction());
		}
	}

	/** Blows a mob apart. Returns how many pieces it made, which is none if gibs are turned off. */
	public static int burst(ClientLevel level, LivingEntity victim, Vec3 push) {
		RandomSource random = level.getRandom();
		BloodStyle style = BloodStyle.of(victim);
		Vec3 middle = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
		// Bigger mobs hold more, within reason.
		double size = Math.clamp(Math.sqrt(victim.getBbWidth() * victim.getBbHeight()), 0.5, 2.5);
		spray(level, style, middle, new Vec3(0.0, 0.6, 0.0).add(push.scale(0.5)), (int) (BURST_DROPS * size), 0.42);
		debris(level, style, middle, (int) (BURST_DEBRIS * size));
		stainFloor(level, middle, (float) (1.3 * size), style.main(), random);
		squelch(level, middle, 1.0F, 0.9F);
		if (!GoreLevel.current().gibs) {
			return 0;
		}

		List<BodyParts.Piece> pieces = BodyParts.cut(victim);
		if (pieces.isEmpty()) {
			return 0;
		}

		BURST.add(victim.getId());
		double force = GoreLevel.current() == GoreLevel.RIDICULOUS ? 1.6 : 1.0;
		for (BodyParts.Piece piece : pieces) {
			Vec3 outwards = new Vec3(piece.centre().x, piece.centre().y - victim.getBbHeight() * 0.4, piece.centre().z).normalize().scale(0.16);
			Vec3 velocity = outwards.add(push.scale(0.22)).add(
					random.nextGaussian() * 0.07, 0.2 + random.nextDouble() * 0.25, random.nextGaussian() * 0.07
			).scale(force);
			if (GIBS.size() >= MAX_GIBS) {
				GIBS.removeFirst();
			}

			GIBS.add(new Gib(piece, style, victim.position(), velocity, random));
		}

		return pieces.size();
	}

	private static void spray(ClientLevel level, BloodStyle style, Vec3 at, Vec3 direction, int amount, double speed) {
		SpriteSet sprites = BloodDrop.Sprites.drop;
		if (sprites == null) {
			return;
		}

		RandomSource random = level.getRandom();
		int count = Math.max(1, Math.round(amount * GoreLevel.current().amount));
		for (int i = 0; i < count; i++) {
			double push = speed * (0.35 + random.nextDouble() * 0.8);
			double scatter = speed * 0.42;
			Vec3 velocity = direction.scale(push).add(random.nextGaussian() * scatter, random.nextGaussian() * scatter + 0.08, random.nextGaussian() * scatter);
			int colour = random.nextInt(4) == 0 ? style.accent() : style.main();
			float size = 0.035F + random.nextFloat() * 0.05F;
			Minecraft.getInstance().particleEngine.add(new BloodDrop(level, at, velocity, sprites.get(random), colour, size, 0.25F + random.nextFloat() * random.nextFloat() * 0.75F));
		}

		if (style.debris() != BloodStyle.Debris.NONE) {
			debris(level, style, at, Math.max(1, amount / 6));
		}
	}

	private static void debris(ClientLevel level, BloodStyle style, Vec3 at, int amount) {
		SpriteSet sprites = switch (style.debris()) {
			case NONE -> null;
			case BONE -> BloodDrop.Sprites.bone;
			case BOLT -> BloodDrop.Sprites.bolt;
		};
		if (sprites == null) {
			return;
		}

		RandomSource random = level.getRandom();
		for (int i = 0; i < Math.round(amount * GoreLevel.current().amount); i++) {
			Vec3 velocity = new Vec3(random.nextGaussian() * 0.14, 0.12 + random.nextDouble() * 0.25, random.nextGaussian() * 0.14);
			Minecraft.getInstance().particleEngine.add(new BloodDrop(level, at, velocity, sprites.get(random), 0xFFFFFF, 0.11F, 0.0F));
		}
	}

	private static void stainFloor(ClientLevel level, Vec3 from, float size, int colour, RandomSource random) {
		BlockHitResult floor = level.clip(new ClipContext(from, from.add(0.0, -4.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		if (floor.getType() != HitResult.Type.MISS && floor.getDirection() == Direction.UP) {
			Splats.add(level, floor.getLocation(), Direction.UP, size, colour, random);
		}
	}

	private static void squelch(ClientLevel level, Vec3 at, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, ModSounds.SPLAT, SoundSource.NEUTRAL, volume, pitch * (0.9F + level.getRandom().nextFloat() * 0.2F), false);
	}

	private static void tick(ClientLevel level) {
		RandomSource random = level.getRandom();
		GIBS.removeIf(gib -> !gib.tick(level));
		for (Gib gib : GIBS) {
			if (gib.isBleeding() && random.nextInt(2) == 0) {
				spray(level, gib.style(), gib.position(), Vec3.ZERO, 1, 0.08);
			}

			if (gib.justLanded()) {
				stainFloor(level, gib.position(), 0.5F + random.nextFloat() * 0.5F, gib.style().main(), random);
				squelch(level, gib.position(), 0.25F, 1.5F);
			}
		}

		Splats.tick(level);
		for (IntIterator ids = BURST.iterator(); ids.hasNext(); ) {
			// A respawned player keeps their old number, so stop hiding anyone who's alive again.
			if (!(level.getEntity(ids.nextInt()) instanceof LivingEntity body) || !body.isDeadOrDying()) {
				ids.remove();
			}
		}
	}

	private static void submit(LevelSubmitContext context) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}

		Vec3 camera = context.levelState().cameraRenderState.pos;
		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (Splats.count() > 0) {
			Splats.submit(context.poseStack(), context.submitNodeCollector(), camera);
		}

		for (Gib gib : GIBS) {
			gib.submit(context.poseStack(), context.submitNodeCollector(), minecraft.level, camera, partialTicks);
		}
	}
}
