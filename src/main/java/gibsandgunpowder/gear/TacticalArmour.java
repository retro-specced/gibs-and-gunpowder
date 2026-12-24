package gibsandgunpowder.gear;

import java.util.Map;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** Black body armour that protects exactly as well as diamond. A test keeps the two in step. */
public final class TacticalArmour {
	public static final ArmorMaterial MATERIAL = new ArmorMaterial(
			33, Map.of(ArmorType.BOOTS, 3, ArmorType.LEGGINGS, 6, ArmorType.CHESTPLATE, 8, ArmorType.HELMET, 3, ArmorType.BODY, 11),
			10, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.0F, 0.0F,
			TagKey.create(Registries.ITEM, GibsAndGunpowder.id("repairs_tactical_armour")),
			ResourceKey.create(EquipmentAssets.ROOT_ID, GibsAndGunpowder.id("tactical"))
	);

	private TacticalArmour() {
	}
}
