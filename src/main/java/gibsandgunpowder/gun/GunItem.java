package gibsandgunpowder.gun;

import gibsandgunpowder.registry.ModComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class GunItem extends Item {
	private final GunStats stats;

	public GunItem(GunStats stats, Properties properties) {
		super(properties);
		this.stats = stats;
	}

	public GunStats stats() {
		return this.stats;
	}

	public static int loaded(ItemStack gun) {
		return gun.getOrDefault(ModComponents.LOADED, 0);
	}

	public static void setLoaded(ItemStack gun, int rounds) {
		gun.set(ModComponents.LOADED, rounds);
	}
}
