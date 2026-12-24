package gibsandgunpowder.client.gore;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stains on the world. They follow the edges of the blocks they land on, and go when the block does. */
final class Splats {
	private static final int MAX = 500;
	private static final int LIFETIME = 1200;
	private static final int FADE_TICKS = 200;
	private static final int CHECK_INTERVAL = 20;
	private static final double VIEW_DISTANCE_SQUARED = 64.0 * 64.0;
	private static final int SHAPES = 4;
	private static final RenderType[] TEXTURES = new RenderType[SHAPES];
	private static final List<Splat> SPLATS = new ArrayList<>();
	private static int made;

	static {
		for (int i = 0; i < SHAPES; i++) {
			TEXTURES[i] = RenderTypes.entityTranslucent(GibsAndGunpowder.id("textures/gore/splat_" + i + ".png"));
		}
	}

	private Splats() {
	}

	/** One rectangle of a splat, lying on one block. a and b are the directions across the surface. */
	private static final class Patch {
		final BlockPos block;
		final double a0;
		final double a1;
		final double b0;
		final double b1;
		int light;

		Patch(BlockPos block, double a0, double a1, double b0, double b1) {
			this.block = block;
			this.a0 = a0;
			this.a1 = a1;
			this.b0 = b0;
			this.b1 = b1;
		}
	}

	private static final class Splat {
		final Direction face;
		/** Position along the direction the face points, lifted slightly so it doesn't flicker against the block. */
		final double surface;
		final double lift;
		final double a;
		final double b;
		final double size;
		final int colour;
		final int shape;
		final int turns;
		final List<Patch> patches = new ArrayList<>();
		int age;

		Splat(Direction face, double surface, double a, double b, double size, int colour, RandomSource random) {
			this.face = face;
			this.surface = surface;
			this.lift = (0.003 + made++ % 24 * 0.0006) * face.getAxisDirection().getStep();
			this.a = a;
			this.b = b;
			this.size = size;
			this.colour = colour;
			this.shape = random.nextInt(SHAPES);
			this.turns = random.nextInt(4);
		}

		Vec3 point(double across, double along) {
			double out = this.surface + this.lift;
			return switch (this.face.getAxis()) {
				case X -> new Vec3(out, along, across);
				case Y -> new Vec3(across, out, along);
				case Z -> new Vec3(across, along, out);
			};
		}
	}

	static void clear() {
		SPLATS.clear();
	}

	static int count() {
		return SPLATS.size();
	}

	static void add(ClientLevel level, Vec3 at, Direction face, float size, int colour, RandomSource random) {
		double surface = at.get(face.getAxis());
		double a = face.getAxis() == Direction.Axis.X ? at.z : at.x;
		double b = face.getAxis() == Direction.Axis.Y ? at.z : at.y;
		// Lining up with the pixels of the block underneath makes it look painted on.
		a = Math.round(a * 16.0) / 16.0;
		b = Math.round(b * 16.0) / 16.0;
		Splat splat = new Splat(face, surface, a, b, size, colour, random);
		for (int cellA = Mth.floor(a - size / 2.0); cellA < a + size / 2.0; cellA++) {
			for (int cellB = Mth.floor(b - size / 2.0); cellB < b + size / 2.0; cellB++) {
				BlockPos block = behind(face, surface, cellA, cellB);
				if (holds(level, block, face, surface)) {
					Patch patch = new Patch(
							block, Math.max(cellA, a - size / 2.0), Math.min(cellA + 1, a + size / 2.0),
							Math.max(cellB, b - size / 2.0), Math.min(cellB + 1, b + size / 2.0)
					);
					patch.light = LightCoordsUtil.getLightCoords(level, block.relative(face));
					splat.patches.add(patch);
				}
			}
		}

		if (splat.patches.isEmpty()) {
			return;
		}

		if (SPLATS.size() >= MAX) {
			SPLATS.removeFirst();
		}

		SPLATS.add(splat);
	}

	private static BlockPos behind(Direction face, double surface, int cellA, int cellB) {
		int depth = Mth.floor(surface - face.getAxisDirection().getStep() * 0.05);
		return switch (face.getAxis()) {
			case X -> new BlockPos(depth, cellB, cellA);
			case Y -> new BlockPos(cellA, depth, cellB);
			case Z -> new BlockPos(cellA, cellB, depth);
		};
	}

	/** Whether the block has a surface exactly here, and nothing is covering it. */
	private static boolean holds(ClientLevel level, BlockPos block, Direction face, double surface) {
		VoxelShape shape = level.getBlockState(block).getCollisionShape(level, block);
		if (shape.isEmpty()) {
			return false;
		}

		Direction.Axis axis = face.getAxis();
		double edge = block.get(axis) + (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(axis) : shape.min(axis));
		BlockPos front = block.relative(face);
		BlockState covering = level.getBlockState(front);
		return Math.abs(edge - surface) < 0.03 && !covering.isCollisionShapeFullBlock(level, front);
	}

	static void tick(ClientLevel level) {
		for (Iterator<Splat> splats = SPLATS.iterator(); splats.hasNext(); ) {
			Splat splat = splats.next();
			if (++splat.age % CHECK_INTERVAL == 0) {
				splat.patches.removeIf(patch -> !holds(level, patch.block, splat.face, splat.surface));
				splat.patches.forEach(patch -> patch.light = LightCoordsUtil.getLightCoords(level, patch.block.relative(splat.face)));
			}

			if (splat.age >= LIFETIME || splat.patches.isEmpty()) {
				splats.remove();
			}
		}
	}

	static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera) {
		for (int i = 0; i < SHAPES; i++) {
			int shape = i;
			// One batch per texture, however many splats there are.
			collector.submitCustomGeometry(poseStack, TEXTURES[i], (pose, buffer) -> {
				for (Splat splat : SPLATS) {
					if (splat.shape == shape && splat.point(splat.a, splat.b).distanceToSqr(camera) < VIEW_DISTANCE_SQUARED) {
						draw(pose, buffer, splat, camera);
					}
				}
			});
		}
	}

	private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Splat splat, Vec3 camera) {
		float fade = Math.min(1.0F, (LIFETIME - splat.age) / (float) FADE_TICKS);
		int colour = (int) (fade * 255.0F) << 24 | splat.colour;
		for (Patch patch : splat.patches) {
			corner(pose, buffer, splat, patch, patch.a0, patch.b0, colour, camera);
			corner(pose, buffer, splat, patch, patch.a0, patch.b1, colour, camera);
			corner(pose, buffer, splat, patch, patch.a1, patch.b1, colour, camera);
			corner(pose, buffer, splat, patch, patch.a1, patch.b0, colour, camera);
		}
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Splat splat, Patch patch, double a, double b, int colour, Vec3 camera) {
		Vec3 at = splat.point(a, b).subtract(camera);
		float u = (float) ((a - splat.a) / splat.size + 0.5);
		float v = (float) ((b - splat.b) / splat.size + 0.5);
		for (int turn = 0; turn < splat.turns; turn++) {
			float swap = u;
			u = 1.0F - v;
			v = swap;
		}

		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
				.setColor(colour)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(patch.light)
				.setNormal(0.0F, 1.0F, 0.0F);
	}
}
