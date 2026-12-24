package gibsandgunpowder.network;

import gibsandgunpowder.gear.NightVision;
import gibsandgunpowder.gun.GunController;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class GunNetworking {
	private GunNetworking() {
	}

	public static void initialize() {
		PayloadTypeRegistry.serverboundPlay().register(TriggerPayload.TYPE, TriggerPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AimPayload.TYPE, AimPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GogglesPayload.TYPE, GogglesPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReloadPayload.TYPE, ReloadPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AimWarningPayload.TYPE, AimWarningPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ReloadingPayload.TYPE, ReloadingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShotPayload.TYPE, ShotPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GorePayload.TYPE, GorePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(TriggerPayload.TYPE, (payload, context) -> GunController.setTrigger(context.player(), payload.held()));
		ServerPlayNetworking.registerGlobalReceiver(AimPayload.TYPE, (payload, context) -> GunController.setAiming(context.player(), payload.held()));
		ServerPlayNetworking.registerGlobalReceiver(GogglesPayload.TYPE, (payload, context) -> NightVision.toggle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ReloadPayload.TYPE, (payload, context) -> GunController.requestReload(context.player()));
	}
}
