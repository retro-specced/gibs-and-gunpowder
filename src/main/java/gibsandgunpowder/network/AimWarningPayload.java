package gibsandgunpowder.network;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: this mob is about to shoot, so show a glint on its gun for this many ticks. */
public record AimWarningPayload(int mobId, int ticks) implements CustomPacketPayload {
	public static final Type<AimWarningPayload> TYPE = new Type<>(GibsAndGunpowder.id("aim_warning"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimWarningPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AimWarningPayload::mobId, ByteBufCodecs.VAR_INT, AimWarningPayload::ticks, AimWarningPayload::new
	);

	@Override
	public Type<AimWarningPayload> type() {
		return TYPE;
	}
}
