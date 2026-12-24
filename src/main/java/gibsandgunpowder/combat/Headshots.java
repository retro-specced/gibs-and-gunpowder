package gibsandgunpowder.combat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Knows where every mob's head is. The server can't see mob models, so the positions were measured
 * from them once by HeadBoxTool in the test code and saved in head_boxes.json.
 */
public final class Headshots {
	private static final String FILE = "/head_boxes.json";
	/** For mobs from other mods: how far the head extends below the eyes, as a share of the mob's height. */
	private static final double BELOW_EYES = 0.13;
	private static final Map<String, Head> HEADS = load();

	/** In blocks from the mob's feet. forward is the way its body faces. */
	private record Head(double forward, double up, double halfWidth, double halfHeight) {
	}

	private Headshots() {
	}

	private static Map<String, Head> load() {
		Map<String, Head> heads = new HashMap<>();
		try (InputStream stream = Headshots.class.getResourceAsStream(FILE)) {
			if (stream == null) {
				GibsAndGunpowder.LOGGER.warn("{} is missing, so headshots will be approximate", FILE);
				return heads;
			}

			JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			json.entrySet().forEach(entry -> {
				JsonArray box = entry.getValue().getAsJsonArray();
				heads.put(entry.getKey(), new Head(box.get(0).getAsDouble(), box.get(1).getAsDouble(), box.get(2).getAsDouble(), box.get(3).getAsDouble()));
			});
		} catch (IOException e) {
			GibsAndGunpowder.LOGGER.warn("Couldn't read {}, so headshots will be approximate", FILE, e);
		}

		return heads;
	}

	/** Null if the mob has no head to speak of, like a slime. */
	public static @Nullable AABB headBox(LivingEntity entity) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
		Head head = HEADS.get(id);
		if (head == null) {
			return HEADS.isEmpty() || !id.startsWith("minecraft:") ? guess(entity) : null;
		}

		// Covers babies, potions of growth and crouching players alike.
		double scale = entity.getBbHeight() / entity.getType().getHeight();
		double yaw = Math.toRadians(entity.yBodyRot);
		Vec3 centre = entity.position().add(-Math.sin(yaw) * head.forward * scale, head.up * scale, Math.cos(yaw) * head.forward * scale);
		return AABB.ofSize(centre, head.halfWidth * 2.0 * scale, head.halfHeight * 2.0 * scale, head.halfWidth * 2.0 * scale);
	}

	private static AABB guess(LivingEntity entity) {
		AABB body = entity.getBoundingBox();
		return new AABB(body.minX, entity.getEyeY() - entity.getBbHeight() * BELOW_EYES, body.minZ, body.maxX, body.maxY, body.maxZ);
	}

	/** Where a bullet first touches the mob's head, if it does. */
	static Optional<Vec3> hit(LivingEntity entity, Vec3 from, Vec3 to) {
		AABB head = headBox(entity);
		return head == null ? Optional.empty() : head.contains(from) ? Optional.of(from) : head.clip(from, to);
	}
}
