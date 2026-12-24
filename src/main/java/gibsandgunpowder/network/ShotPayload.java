package gibsandgunpowder.network;

import java.util.List;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server to client: draw a shot. Launchers have no impacts, because their projectile is a real entity. */
public record ShotPayload(int shooterId, List<Impact> impacts) implements CustomPacketPayload {
	private static final int MAX_IMPACTS = 32;

	public record Impact(Vec3 end, boolean hitBlock) {
		static final StreamCodec<RegistryFriendlyByteBuf, Impact> CODEC =
				StreamCodec.composite(Vec3.STREAM_CODEC, Impact::end, ByteBufCodecs.BOOL, Impact::hitBlock, Impact::new);
	}

	public static final Type<ShotPayload> TYPE = new Type<>(GibsAndGunpowder.id("shot"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShotPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ShotPayload::shooterId,
			Impact.CODEC.apply(ByteBufCodecs.list(MAX_IMPACTS)), ShotPayload::impacts,
			ShotPayload::new
	);

	@Override
	public Type<ShotPayload> type() {
		return TYPE;
	}
}
