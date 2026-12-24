package gibsandgunpowder.network;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server to client: something bled. How it looks is up to the client and its gore setting. */
public record GorePayload(int entityId, Kind kind, Vec3 position, Vec3 direction) implements CustomPacketPayload {
	public enum Kind {
		/** A wound. */
		HIT,
		/** A kill by headshot. */
		HEADSHOT,
		/** Blown to pieces. */
		BURST;

		private static final Kind[] VALUES = values();

		static Kind byId(int id) {
			return id >= 0 && id < VALUES.length ? VALUES[id] : HIT;
		}
	}

	public static final Type<GorePayload> TYPE = new Type<>(GibsAndGunpowder.id("gore"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GorePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GorePayload::entityId,
			ByteBufCodecs.VAR_INT.map(Kind::byId, Kind::ordinal), GorePayload::kind,
			Vec3.STREAM_CODEC, GorePayload::position,
			Vec3.STREAM_CODEC, GorePayload::direction,
			GorePayload::new
	);

	@Override
	public Type<GorePayload> type() {
		return TYPE;
	}
}
