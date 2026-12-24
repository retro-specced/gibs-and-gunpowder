package gibsandgunpowder.client.gore;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/**
 * What comes out of a mob.
 *
 * @param main   the usual colour of its blood
 * @param accent a second colour mixed in here and there
 * @param debris solid bits that fly out as well
 * @param flesh  whether severed parts show a raw, bony stump, tinted with the main colour
 */
public record BloodStyle(int main, int accent, Debris debris, boolean flesh) {
	public enum Debris {
		NONE, BONE, BOLT
	}

	private static final BloodStyle RED = new BloodStyle(0x9E0B0B, 0xC41A14, Debris.NONE, true);
	private static final BloodStyle BONES = new BloodStyle(0xD8D2B8, 0xF0EBD6, Debris.BONE, false);
	private static final BloodStyle CREEPER = new BloodStyle(0x3F9A2E, 0xFFD23C, Debris.NONE, true);
	private static final BloodStyle GOO = new BloodStyle(0x6CC657, 0x9BE886, Debris.NONE, false);
	private static final BloodStyle LAVA = new BloodStyle(0xD8480C, 0xFFC21F, Debris.NONE, false);
	private static final BloodStyle ENDER = new BloodStyle(0x7A1FB0, 0xD25CFF, Debris.NONE, true);
	private static final BloodStyle OIL = new BloodStyle(0x17130F, 0x3A3028, Debris.BOLT, false);
	private static final BloodStyle SLUSH = new BloodStyle(0xCFE6F2, 0xFFFFFF, Debris.NONE, false);
	private static final BloodStyle GHOSTLY = new BloodStyle(0xDCDCE4, 0xF6C9C9, Debris.NONE, false);
	private static final BloodStyle INK = new BloodStyle(0x141428, 0x2E2E52, Debris.NONE, true);
	private static final BloodStyle SCULK = new BloodStyle(0x0B3B46, 0x2FE0D8, Debris.BONE, true);
	private static final BloodStyle SPIRIT = new BloodStyle(0x5FA8D8, 0xBDEBFF, Debris.NONE, false);
	private static final BloodStyle BUG = new BloodStyle(0x5E7A1C, 0xA9C23A, Debris.NONE, true);
	private static final BloodStyle NOTHING = new BloodStyle(0x9C7A48, 0xC4A06A, Debris.NONE, false);
	private static final BloodStyle SULFUR = new BloodStyle(0xD8C22A, 0xFFF07A, Debris.NONE, false);
	private static final BloodStyle SAP = new BloodStyle(0xC8641A, 0xFF9A3C, Debris.NONE, false);

	private static final Map<EntityType<?>, BloodStyle> BY_TYPE = new HashMap<>();

	static {
		put(BONES, EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED, EntityTypes.WITHER_SKELETON, EntityTypes.SKELETON_HORSE, EntityTypes.WITHER);
		put(CREEPER, EntityTypes.CREEPER);
		put(GOO, EntityTypes.SLIME);
		put(SULFUR, EntityTypes.SULFUR_CUBE);
		put(SAP, EntityTypes.CREAKING);
		put(LAVA, EntityTypes.MAGMA_CUBE, EntityTypes.BLAZE, EntityTypes.STRIDER);
		put(ENDER, EntityTypes.ENDERMAN, EntityTypes.ENDERMITE, EntityTypes.SHULKER, EntityTypes.ENDER_DRAGON);
		put(OIL, EntityTypes.IRON_GOLEM, EntityTypes.COPPER_GOLEM);
		put(SLUSH, EntityTypes.SNOW_GOLEM, EntityTypes.FROSTBITE);
		put(GHOSTLY, EntityTypes.GHAST, EntityTypes.HAPPY_GHAST, EntityTypes.BREEZE);
		put(INK, EntityTypes.SQUID, EntityTypes.GLOW_SQUID);
		put(SCULK, EntityTypes.WARDEN);
		put(SPIRIT, EntityTypes.ALLAY, EntityTypes.VEX);
		put(NOTHING, EntityTypes.ARMOR_STAND);
		put(BUG, EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER, EntityTypes.SILVERFISH, EntityTypes.BEE);
	}

	private static void put(BloodStyle style, EntityType<?>... types) {
		for (EntityType<?> type : types) {
			BY_TYPE.put(type, style);
		}
	}

	public static BloodStyle of(Entity entity) {
		return BY_TYPE.getOrDefault(entity.getType(), RED);
	}
}
