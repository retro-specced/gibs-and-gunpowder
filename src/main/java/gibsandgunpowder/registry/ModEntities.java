package gibsandgunpowder.registry;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.projectile.ChickenBomb;
import gibsandgunpowder.projectile.Grenade;
import gibsandgunpowder.projectile.Rocket;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final EntityType<Rocket> ROCKET = register("rocket", EntityType.Builder.<Rocket>of(Rocket::new, MobCategory.MISC).sized(0.3F, 0.3F).updateInterval(2));
	public static final EntityType<Grenade> GRENADE = register("hand_grenade", EntityType.Builder.<Grenade>of(Grenade::new, MobCategory.MISC).sized(0.3F, 0.3F).updateInterval(2));
	public static final EntityType<ChickenBomb> CHICKEN_BOMB = register("chicken_bomb", EntityType.Builder.<ChickenBomb>of(ChickenBomb::new, MobCategory.MISC).sized(0.4F, 0.6F).updateInterval(2));

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, GibsAndGunpowder.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.noLootTable().clientTrackingRange(8).build(key));
	}

	public static void initialize() {
	}
}
