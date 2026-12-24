package gibsandgunpowder.registry;

import java.util.List;
import java.util.function.Function;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.gear.GogglesItem;
import gibsandgunpowder.gear.TacticalArmour;
import gibsandgunpowder.gun.GrenadeItem;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.gun.GunStats;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;

public final class ModItems {
	public static final Item GUN_BARREL = register("gun_barrel", Item::new, new Item.Properties());
	public static final Item FIRING_MECHANISM = register("firing_mechanism", Item::new, new Item.Properties());
	public static final Item LIGHT_ROUND = register("light_round", Item::new, new Item.Properties());
	public static final Item HEAVY_ROUND = register("heavy_round", Item::new, new Item.Properties());
	public static final Item SHOTGUN_SHELL = register("shotgun_shell", Item::new, new Item.Properties());
	public static final Item ROCKET = register("rocket", Item::new, new Item.Properties().stacksTo(16));
	public static final Item HAND_GRENADE = register("hand_grenade", GrenadeItem::new, new Item.Properties().stacksTo(16));

	public static final GunItem PISTOL = registerGun("pistol", GunStats.PISTOL);
	public static final GunItem REVOLVER = registerGun("revolver", GunStats.REVOLVER);
	public static final GunItem SMG = registerGun("smg", GunStats.SMG);
	public static final GunItem PUMP_SHOTGUN = registerGun("pump_shotgun", GunStats.PUMP_SHOTGUN);
	public static final GunItem ASSAULT_RIFLE = registerGun("assault_rifle", GunStats.ASSAULT_RIFLE);
	public static final GunItem SNIPER_RIFLE = registerGun("sniper_rifle", GunStats.SNIPER_RIFLE);
	public static final GunItem GATLING_GUN = registerGun("gatling_gun", GunStats.GATLING_GUN);
	public static final GunItem ROCKET_LAUNCHER = registerGun("rocket_launcher", GunStats.ROCKET_LAUNCHER);
	public static final GunItem CLUCK_CANNON = registerGun("cluck_cannon", GunStats.CLUCK_CANNON);

	/** Every gun, in the order it appears in the creative menu. */
	public static final List<GunItem> GUNS =
			List.of(PISTOL, REVOLVER, SMG, PUMP_SHOTGUN, ASSAULT_RIFLE, SNIPER_RIFLE, GATLING_GUN, ROCKET_LAUNCHER, CLUCK_CANNON);

	public static final Item NIGHT_VISION_GOGGLES = register("night_vision_goggles", GogglesItem::new, new Item.Properties().component(
			DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_GENERIC).build()
	));
	public static final Item TACTICAL_PLATING = register("tactical_plating", Item::new, new Item.Properties());
	public static final Item TACTICAL_HELMET = registerArmour("tactical_helmet", Item::new, ArmorType.HELMET);
	public static final Item TACTICAL_HELMET_GOGGLES = registerArmour("tactical_helmet_goggles", GogglesItem::new, ArmorType.HELMET);
	public static final Item TACTICAL_VEST = registerArmour("tactical_vest", Item::new, ArmorType.CHESTPLATE);
	public static final Item TACTICAL_TROUSERS = registerArmour("tactical_trousers", Item::new, ArmorType.LEGGINGS);
	public static final Item TACTICAL_BOOTS = registerArmour("tactical_boots", Item::new, ArmorType.BOOTS);
	/** Every wearable item, in the order it appears in the creative menu. */
	public static final List<Item> GEAR =
			List.of(NIGHT_VISION_GOGGLES, TACTICAL_HELMET, TACTICAL_HELMET_GOGGLES, TACTICAL_VEST, TACTICAL_TROUSERS, TACTICAL_BOOTS);

	private ModItems() {
	}

	private static GunItem registerGun(String name, GunStats stats) {
		return register(name, properties -> new GunItem(stats, properties), new Item.Properties()
				.durability(stats.durability())
				.repairable(Items.IRON_INGOT)
				.enchantable(10)
				.component(ModComponents.LOADED, 0));
	}

	private static Item registerArmour(String name, Function<Item.Properties, Item> factory, ArmorType type) {
		return register(name, factory, new Item.Properties().humanoidArmor(TacticalArmour.MATERIAL, type));
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GibsAndGunpowder.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(tab -> {
			GUNS.forEach(tab::accept);
			tab.accept(HAND_GRENADE);
			GEAR.forEach(tab::accept);
			tab.accept(LIGHT_ROUND);
			tab.accept(HEAVY_ROUND);
			tab.accept(SHOTGUN_SHELL);
			tab.accept(ROCKET);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(tab -> {
			tab.accept(GUN_BARREL);
			tab.accept(FIRING_MECHANISM);
			tab.accept(TACTICAL_PLATING);
		});
	}
}
