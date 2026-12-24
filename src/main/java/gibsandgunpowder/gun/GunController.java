package gibsandgunpowder.gun;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.combat.Ballistics;
import gibsandgunpowder.network.ReloadingPayload;
import gibsandgunpowder.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Decides on the server when a player's gun fires or reloads. The client only reports what the
 * player is pressing, so a modified client can't shoot faster, skip reloads or invent ammo.
 */
public final class GunController {
	private static final Identifier HANDLING = GibsAndGunpowder.id("gun_handling");
	private static final float AIMING_SLOWDOWN = 0.3F;
	private static final Map<UUID, State> STATES = new HashMap<>();

	private GunController() {
	}

	private static final class State {
		boolean triggerHeld;
		/** A click that arrived during the gap between shots. Fired as soon as the gun is ready. */
		boolean shotQueued;
		boolean aimHeld;
		int spin;
		long readyAt;
		long reloadDoneAt = -1;
		ItemStack reloading = ItemStack.EMPTY;

		boolean isReloading() {
			return this.reloadDoneAt >= 0;
		}

		void endReload() {
			this.reloadDoneAt = -1;
			this.reloading = ItemStack.EMPTY;
		}
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(GunController::tick));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.getPlayer().getUUID()));

		// Right-click aims, so it mustn't also use whatever is in the other hand.
		UseItemCallback.EVENT.register((player, level, hand) -> blocksOffHand(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> blocksOffHand(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> blocksOffHand(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	private static boolean blocksOffHand(Player player, InteractionHand hand) {
		return hand == InteractionHand.OFF_HAND && !player.isSpectator() && player.getMainHandItem().getItem() instanceof GunItem;
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	public static void setTrigger(ServerPlayer player, boolean held) {
		State state = state(player);
		if (held && !state.triggerHeld) {
			state.shotQueued = true;
		}

		state.triggerHeld = held;
		tryFire(player, state);
	}

	public static void setAiming(ServerPlayer player, boolean held) {
		state(player).aimHeld = held;
	}

	public static boolean isAiming(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.aimHeld && !state.isReloading() && canUseGun(player)
				&& player.getMainHandItem().getItem() instanceof GunItem gun && gun.stats().canAim();
	}

	public static void requestReload(ServerPlayer player) {
		if (canUseGun(player) && player.getMainHandItem().getItem() instanceof GunItem gun) {
			startReload(player, state(player), player.getMainHandItem(), gun);
		}
	}

	private static boolean canUseGun(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator();
	}

	private static long now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	private static void playSound(ServerPlayer player, SoundEvent sound, float volume) {
		player.level().playSound(null, player, sound, SoundSource.PLAYERS, volume, 1.0F);
	}

	private static void tick(ServerPlayer player) {
		updateHandling(player);
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return;
		}

		if (state.isReloading()) {
			if (!canUseGun(player) || player.getMainHandItem() != state.reloading) {
				cancelReload(player, state);
			} else if (now(player) >= state.reloadDoneAt) {
				finishReload(player, state);
			}
		}

		updateSpin(player, state);
		tryFire(player, state);
	}

	/** Heavy guns and careful aiming both slow the player down. */
	private static void updateHandling(ServerPlayer player) {
		float slowdown = 0.0F;
		if (canUseGun(player) && player.getMainHandItem().getItem() instanceof GunItem gun) {
			slowdown = Math.max(gun.stats().slowdown(), isAiming(player) ? AIMING_SLOWDOWN : 0.0F);
		}

		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeModifier current = speed.getModifier(HANDLING);
		if (slowdown == 0.0F) {
			if (current != null) {
				speed.removeModifier(HANDLING);
			}
		} else if (current == null || current.amount() != -slowdown) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(HANDLING, -slowdown, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void updateSpin(ServerPlayer player, State state) {
		ItemStack stack = player.getMainHandItem();
		if (!canUseGun(player) || !(stack.getItem() instanceof GunItem gun) || gun.stats().spinUp() == 0) {
			state.spin = 0;
		} else if (state.triggerHeld && !state.isReloading() && GunItem.loaded(stack) > 0) {
			if (state.spin == 0) {
				playSound(player, ModSounds.GATLING_SPIN, 1.0F);
			}

			state.spin = Math.min(gun.stats().spinUp(), state.spin + 1);
		} else {
			state.spin = Math.max(0, state.spin - 1);
		}
	}

	private static void tryFire(ServerPlayer player, State state) {
		ItemStack stack = player.getMainHandItem();
		if (!canUseGun(player) || !(stack.getItem() instanceof GunItem gun)) {
			state.shotQueued = false;
			return;
		}

		GunStats stats = gun.stats();
		int loaded = GunItem.loaded(stack);
		if (state.isReloading()) {
			// A half-loaded shotgun can be fired at once. Anything else has to finish reloading.
			if (!state.shotQueued || !stats.isLoadedSingly() || loaded <= 0) {
				state.shotQueued = false;
				return;
			}

			cancelReload(player, state);
		}

		if (loaded > 0 && state.spin < stats.spinUp()) {
			state.shotQueued = false;
			return;
		}

		// An empty automatic clicks once per pull, however long the trigger is held.
		boolean wantsToFire = state.shotQueued || loaded > 0 && stats.automatic() && state.triggerHeld;
		if (!wantsToFire || now(player) < state.readyAt) {
			return;
		}

		state.shotQueued = false;
		state.readyAt = now(player) + stats.fireInterval();
		if (loaded <= 0) {
			// Reloading is always the player's call, so running dry mid-fight is a real danger.
			playSound(player, ModSounds.DRY_FIRE, 0.8F);
			player.sendOverlayMessage(Component.translatable("message.gibs_and_gunpowder.empty", Component.keybind("key.gibs_and_gunpowder.reload")));
			return;
		}

		GunItem.setLoaded(stack, loaded - 1);
		Ballistics.fire(player.level(), player, stats, isAiming(player));
		stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
	}

	private static void startReload(ServerPlayer player, State state, ItemStack stack, GunItem gun) {
		GunStats stats = gun.stats();
		if (state.isReloading() || GunItem.loaded(stack) >= stats.clip()) {
			return;
		}

		if (!hasAmmo(player, stats)) {
			player.sendOverlayMessage(Component.translatable("message.gibs_and_gunpowder.no_ammo", stats.ammo().getDefaultInstance().getHoverName()));
			return;
		}

		state.shotQueued = false;
		if (!stats.isLoadedSingly()) {
			playSound(player, ModSounds.MAGAZINE_OUT, 1.0F);
		}

		waitForReload(player, state, stack, stats);
	}

	private static void waitForReload(ServerPlayer player, State state, ItemStack stack, GunStats stats) {
		state.reloading = stack;
		state.reloadDoneAt = now(player) + stats.reloadTicks();
		ServerPlayNetworking.send(player, new ReloadingPayload(stats.reloadTicks()));
	}

	private static void cancelReload(ServerPlayer player, State state) {
		state.endReload();
		ServerPlayNetworking.send(player, new ReloadingPayload(0));
	}

	private static void finishReload(ServerPlayer player, State state) {
		ItemStack stack = state.reloading;
		state.endReload();
		if (!(stack.getItem() instanceof GunItem gun)) {
			return;
		}

		GunStats stats = gun.stats();
		int loaded = GunItem.loaded(stack);
		int wanted = stats.isLoadedSingly() ? 1 : stats.clip() - loaded;
		int taken = player.hasInfiniteMaterials() ? wanted : takeAmmo(player.getInventory(), stats, wanted);
		loaded += taken;
		GunItem.setLoaded(stack, loaded);
		playSound(player, stats.isLoadedSingly() ? ModSounds.SHELL_IN : ModSounds.MAGAZINE_IN, 1.0F);
		if (stats.isLoadedSingly() && loaded < stats.clip() && hasAmmo(player, stats)) {
			waitForReload(player, state, stack, stats);
		}
	}

	private static boolean hasAmmo(ServerPlayer player, GunStats stats) {
		return player.hasInfiniteMaterials() || countAmmo(player.getInventory(), stats) > 0;
	}

	public static int countAmmo(Inventory inventory, GunStats stats) {
		int count = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stats.isAmmo(stack)) {
				count += stack.getCount();
			}
		}

		return count;
	}

	private static int takeAmmo(Inventory inventory, GunStats stats, int wanted) {
		int taken = 0;
		for (int slot = 0; slot < inventory.getContainerSize() && taken < wanted; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stats.isAmmo(stack)) {
				int amount = Math.min(stack.getCount(), wanted - taken);
				stack.shrink(amount);
				taken += amount;
			}
		}

		if (taken > 0) {
			inventory.setChanged();
		}

		return taken;
	}
}
