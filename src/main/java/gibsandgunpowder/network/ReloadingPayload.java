package gibsandgunpowder.network;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: a reload started and takes this many ticks, or was cancelled if zero. */
public record ReloadingPayload(int ticks) implements CustomPacketPayload {
	public static final Type<ReloadingPayload> TYPE = new Type<>(GibsAndGunpowder.id("reloading"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReloadingPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, ReloadingPayload::ticks, ReloadingPayload::new);

	@Override
	public Type<ReloadingPayload> type() {
		return TYPE;
	}
}
