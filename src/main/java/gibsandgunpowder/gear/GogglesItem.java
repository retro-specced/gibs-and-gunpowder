package gibsandgunpowder.gear;

import java.util.function.Consumer;

import gibsandgunpowder.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Night vision goggles, worn alone or built into the tactical helmet. They run on redstone, not durability. */
public class GogglesItem extends Item {
	/** Seconds of use from full. */
	public static final int FULL_BATTERY = 30 * 60;
	/** Seconds one piece of redstone dust adds. */
	static final int REDSTONE_SECONDS = 5 * 60;

	public GogglesItem(Properties properties) {
		super(properties.stacksTo(1).component(ModComponents.BATTERY, FULL_BATTERY));
	}

	public static boolean isOn(ItemStack stack) {
		return stack.has(ModComponents.GOGGLES_ON);
	}

	static void setOn(ItemStack stack, boolean on) {
		if (on) {
			stack.set(ModComponents.GOGGLES_ON, Unit.INSTANCE);
		} else {
			stack.remove(ModComponents.GOGGLES_ON);
		}
	}

	public static int battery(ItemStack stack) {
		return stack.getOrDefault(ModComponents.BATTERY, 0);
	}

	static void setBattery(ItemStack stack, int seconds) {
		stack.set(ModComponents.BATTERY, Math.clamp(seconds, 0, FULL_BATTERY));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		int percent = Math.round(battery(stack) * 100.0F / FULL_BATTERY);
		lines.accept(Component.translatable("tooltip.gibs_and_gunpowder.battery", percent).withStyle(percent > 15 ? ChatFormatting.GRAY : ChatFormatting.RED));
		lines.accept(Component.translatable("tooltip.gibs_and_gunpowder.goggles", Component.keybind("key.gibs_and_gunpowder.goggles")).withStyle(ChatFormatting.DARK_GRAY));
	}
}
