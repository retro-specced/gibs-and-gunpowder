package gibsandgunpowder.gear;

import gibsandgunpowder.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Runs the goggles: vanilla night vision while they're switched on, for as long as the battery lasts. */
public final class NightVision {
	private static final Holder<MobEffect> EFFECT = MobEffects.NIGHT_VISION;
	/** The game makes night vision flicker in its last 10 seconds, so keep it topped up well above that. */
	private static final int DURATION = 300;
	private static final int TOP_UP_BELOW = 260;

	private NightVision() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(NightVision::tick));
	}

	public static void toggle(ServerPlayer player) {
		ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
		if (!player.isAlive() || player.isSpectator() || !(worn.getItem() instanceof GogglesItem)) {
			return;
		}

		boolean on = !GogglesItem.isOn(worn);
		if (on && GogglesItem.battery(worn) <= 0 && !recharge(player, worn)) {
			outOfPower(player);
			return;
		}

		GogglesItem.setOn(worn, on);
		player.level().playSound(null, player, on ? ModSounds.GOGGLES_ON : ModSounds.GOGGLES_OFF, SoundSource.PLAYERS, 0.7F, 1.0F);
		if (!on) {
			removeEffect(player);
		}
	}

	private static void tick(ServerPlayer player) {
		ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
		if (!(worn.getItem() instanceof GogglesItem) || !GogglesItem.isOn(worn) || player.isSpectator()) {
			removeEffect(player);
			return;
		}

		if (player.tickCount % 20 == 0 && !player.hasInfiniteMaterials()) {
			GogglesItem.setBattery(worn, GogglesItem.battery(worn) - 1);
			if (GogglesItem.battery(worn) <= 0 && !recharge(player, worn)) {
				GogglesItem.setOn(worn, false);
				player.level().playSound(null, player, ModSounds.GOGGLES_OFF, SoundSource.PLAYERS, 0.7F, 0.8F);
				outOfPower(player);
				removeEffect(player);
				return;
			}
		}

		MobEffectInstance current = player.getEffect(EFFECT);
		if (current == null || current.endsWithin(TOP_UP_BELOW)) {
			player.addEffect(new MobEffectInstance(EFFECT, DURATION, 0, true, false, false));
		}
	}

	/** Uses a piece of redstone from the player's inventory as a fresh battery. */
	private static boolean recharge(ServerPlayer player, ItemStack goggles) {
		if (player.hasInfiniteMaterials()) {
			GogglesItem.setBattery(goggles, GogglesItem.FULL_BATTERY);
			return true;
		}

		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.is(Items.REDSTONE)) {
				stack.shrink(1);
				inventory.setChanged();
				GogglesItem.setBattery(goggles, GogglesItem.battery(goggles) + GogglesItem.REDSTONE_SECONDS);
				return true;
			}
		}

		return false;
	}

	private static void outOfPower(ServerPlayer player) {
		player.sendOverlayMessage(Component.translatable("message.gibs_and_gunpowder.goggles_empty"));
	}

	/** Only takes away the goggles' own effect, never one from a potion or beacon. */
	private static void removeEffect(ServerPlayer player) {
		MobEffectInstance current = player.getEffect(EFFECT);
		if (current != null && current.isAmbient() && !current.isVisible() && !current.showIcon() && current.endsWithin(DURATION)) {
			player.removeEffect(EFFECT);
		}
	}
}
