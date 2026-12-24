package gibsandgunpowder.client;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.client.gore.GoreManager;
import gibsandgunpowder.gear.GogglesItem;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.network.AimPayload;
import gibsandgunpowder.network.GogglesPayload;
import gibsandgunpowder.network.GorePayload;
import gibsandgunpowder.network.ReloadPayload;
import gibsandgunpowder.network.ReloadingPayload;
import gibsandgunpowder.network.ShotPayload;
import gibsandgunpowder.network.TriggerPayload;
import gibsandgunpowder.registry.ModEntities;
import gibsandgunpowder.registry.ModParticles;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.EquipmentSlot;

public class GibsAndGunpowderClient implements ClientModInitializer {
	private static final KeyMapping RELOAD = new KeyMapping("key.gibs_and_gunpowder.reload", InputConstants.KEY_R, KeyMapping.Category.GAMEPLAY);

	private static final KeyMapping GOGGLES = new KeyMapping("key.gibs_and_gunpowder.goggles", InputConstants.KEY_N, KeyMapping.Category.GAMEPLAY);

	private static boolean triggerDown;
	/** Set by a click, so a press and release within one tick still fires. */
	private static boolean clicked;
	private static boolean sentHeld;
	private static boolean sentAim;

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(RELOAD);
		KeyMappingHelper.registerKeyMapping(GOGGLES);

		// A gun replaces punching and mining, for as long as it's in the main hand.
		ClientPreAttackCallback.EVENT.register((minecraft, player, clickCount) -> {
			if (!holdsGun(player)) {
				return false;
			}

			triggerDown = true;
			clicked |= clickCount > 0;
			return true;
		});
		// Sent at the end of the tick, after the game has told the server where the player is looking.
		ClientTickEvents.END_CLIENT_TICK.register(GibsAndGunpowderClient::sendInput);

		ClientPlayNetworking.registerGlobalReceiver(ShotPayload.TYPE, (payload, context) -> ShotEffects.play(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(GorePayload.TYPE, (payload, context) -> GoreManager.handle(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(ReloadingPayload.TYPE, (payload, context) -> GunFeel.setReloading(payload.ticks()));
		ParticleProviderRegistry.getInstance().register(ModParticles.MUZZLE_FLASH, MuzzleFlashParticle.Provider::new);
		Registry.register(BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, GibsAndGunpowder.id("barrel_spin"), BarrelSpin.CODEC);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.ROCKET, context -> new GunProjectileRenderer<>(context, "rocket_projectile", 0.6F, 0.0F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.GRENADE, context -> new GunProjectileRenderer<>(context, "hand_grenade", 0.5F, 24.0F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.CHICKEN_BOMB, context -> new GunProjectileRenderer<>(context, "chicken_projectile", 0.9F, 0.0F));
		ParticleProviderRegistry.getInstance().register(ModParticles.GLINT, MuzzleFlashParticle.Provider::new);
		AimWarnings.initialize();
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, GibsAndGunpowder.id("goggles"), GogglesView::drawOverlay);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, GibsAndGunpowder.id("ammo"), AmmoHud::draw);
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((minecraft, level) -> GunFeel.reset());
		GoreManager.initialize();
	}

	private static boolean holdsGun(LocalPlayer player) {
		return !player.isSpectator() && player.getMainHandItem().getItem() instanceof GunItem;
	}

	private static void sendInput(Minecraft minecraft) {
		if (minecraft.player == null || !ClientPlayNetworking.canSend(TriggerPayload.TYPE)) {
			triggerDown = false;
			clicked = false;
			sentHeld = false;
			sentAim = false;
			return;
		}

		if (clicked) {
			if (sentHeld) {
				ClientPlayNetworking.send(new TriggerPayload(false));
			}

			ClientPlayNetworking.send(new TriggerPayload(true));
			sentHeld = true;
		}

		if (sentHeld && !triggerDown) {
			ClientPlayNetworking.send(new TriggerPayload(false));
			sentHeld = false;
		}

		boolean aiming = minecraft.options.keyUse.isDown() && minecraft.gui.screen() == null && GunFeel.reloadProgress() < 0.0F
				&& holdsGun(minecraft.player) && ((GunItem) minecraft.player.getMainHandItem().getItem()).stats().canAim();
		if (aiming != sentAim) {
			ClientPlayNetworking.send(new AimPayload(aiming));
			sentAim = aiming;
		}

		GunFeel.setInput(aiming, sentHeld);
		triggerDown = false;
		clicked = false;

		while (GOGGLES.consumeClick()) {
			if (minecraft.player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof GogglesItem) {
				ClientPlayNetworking.send(GogglesPayload.INSTANCE);
			}
		}

		while (RELOAD.consumeClick()) {
			if (holdsGun(minecraft.player)) {
				ClientPlayNetworking.send(ReloadPayload.INSTANCE);
			}
		}
	}
}
