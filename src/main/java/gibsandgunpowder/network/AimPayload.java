package gibsandgunpowder.network;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player started or stopped aiming. */
public record AimPayload(boolean held) implements CustomPacketPayload {
	public static final Type<AimPayload> TYPE = new Type<>(GibsAndGunpowder.id("aim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.BOOL, AimPayload::held, AimPayload::new);

	@Override
	public Type<AimPayload> type() {
		return TYPE;
	}
}
