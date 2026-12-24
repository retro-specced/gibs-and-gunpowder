package gibsandgunpowder.loot;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.gun.GunItem;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Adds guns, ammo and gear to the game's own chests, on top of what's already in them. What goes
 * where is in loot_additions.json, in the same format as vanilla loot pools.
 */
public final class LootAdditions {
	private static final String FILE = "/loot_additions.json";

	private LootAdditions() {
	}

	public static void initialize() {
		JsonObject additions = load();
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			JsonElement pools = additions.get(key.identifier().toString());
			// Leave chests alone if another mod has swapped them out on purpose.
			if (pools == null || source == LootTableSource.REPLACED) {
				return;
			}

			for (JsonElement pool : pools.getAsJsonArray()) {
				table.pool(LootPool.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), pool)
						.getOrThrow(error -> new IllegalStateException("Bad loot for " + key.identifier() + ": " + error)));
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (context.getOptional(LootContextParams.THIS_ENTITY) instanceof Mob mob && (mob instanceof Pillager || mob instanceof Piglin)
					&& mob.getMainHandItem().getItem() instanceof GunItem gun && context.getOptional(LootContextParams.LAST_DAMAGE_PLAYER) != null) {
				drops.add(ammoFrom(gun, context.getRandom()));
			}
		});
	}

	/** An armed mob killed by a player always leaves a little ammo, even when the gun is lost. */
	private static ItemStack ammoFrom(GunItem gun, RandomSource random) {
		int clip = gun.stats().clip();
		return new ItemStack(gun.stats().ammo(), clip == 1 ? 1 : 2 + random.nextInt(Math.min(clip, 10)));
	}

	private static JsonObject load() {
		try (InputStream stream = LootAdditions.class.getResourceAsStream(FILE)) {
			if (stream == null) {
				throw new IllegalStateException(FILE + " is missing from the mod");
			}

			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("Couldn't read " + FILE, e);
		}
	}
}
