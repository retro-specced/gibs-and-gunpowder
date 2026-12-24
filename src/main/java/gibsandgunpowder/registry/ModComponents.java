package gibsandgunpowder.registry;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;

public final class ModComponents {
	/** Rounds currently in the gun. Kept on the item, so it survives being dropped, stored or traded. */
	public static final DataComponentType<Integer> LOADED = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			GibsAndGunpowder.id("loaded"),
			DataComponentType.<Integer>builder()
					.persistent(ExtraCodecs.NON_NEGATIVE_INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.ignoreSwapAnimation()
					.build()
	);

	/** Seconds of power left in night vision goggles. */
	public static final DataComponentType<Integer> BATTERY = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			GibsAndGunpowder.id("battery"),
			DataComponentType.<Integer>builder()
					.persistent(ExtraCodecs.NON_NEGATIVE_INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.ignoreSwapAnimation()
					.build()
	);
	/** Present while goggles are switched on. */
	public static final DataComponentType<Unit> GOGGLES_ON = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			GibsAndGunpowder.id("goggles_on"),
			DataComponentType.<Unit>builder()
					.persistent(Unit.CODEC)
					.networkSynchronized(Unit.STREAM_CODEC)
					.ignoreSwapAnimation()
					.build()
	);

	private ModComponents() {
	}

	public static void initialize() {
	}
}
