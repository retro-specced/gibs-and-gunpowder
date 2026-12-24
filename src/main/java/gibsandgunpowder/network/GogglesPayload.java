package gibsandgunpowder.network;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player pressed the goggles key. */
public record GogglesPayload() implements CustomPacketPayload {
	public static final GogglesPayload INSTANCE = new GogglesPayload();
	public static final Type<GogglesPayload> TYPE = new Type<>(GibsAndGunpowder.id("goggles"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GogglesPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<GogglesPayload> type() {
		return TYPE;
	}
}
