package gibsandgunpowder.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Picks which frame of the gatling gun's turning barrels to show. */
record BarrelSpin() implements RangeSelectItemModelProperty {
	static final MapCodec<BarrelSpin> CODEC = MapCodec.unit(new BarrelSpin());

	@Override
	public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		return owner == null ? 0.0F : GunFeel.barrelFrame(owner.asLivingEntity());
	}

	@Override
	public MapCodec<BarrelSpin> type() {
		return CODEC;
	}
}
