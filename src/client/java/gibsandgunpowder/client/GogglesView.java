package gibsandgunpowder.client;

import gibsandgunpowder.GibsAndGunpowder;
import gibsandgunpowder.gear.GogglesItem;
import gibsandgunpowder.registry.ModComponents;
import gibsandgunpowder.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** What goggles look like: green from behind them, and three glowing lenses from in front. */
public final class GogglesView {
	private static final Identifier OVERLAY = GibsAndGunpowder.id("textures/misc/goggles.png");
	private static @Nullable ItemStack lit;
	private static @Nullable ItemStack unlit;

	private GogglesView() {
	}

	static void drawOverlay(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || !minecraft.options.getCameraType().isFirstPerson()) {
			return;
		}

		ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
		if (worn.getItem() instanceof GogglesItem && GogglesItem.isOn(worn)) {
			int width = graphics.guiWidth();
			int height = graphics.guiHeight();
			graphics.fill(0, 0, width, height, 0x2400FF46);
			graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, OVERLAY, 0, 0, 0.0F, 0.0F, width, height, width, height, -1);
		}
	}

	/** The game doesn't draw anything extra on top of a real helmet, so this gives it the goggles to draw as well. */
	public static @Nullable ItemStack onHelmet(ItemStack worn) {
		if (!worn.is(ModItems.TACTICAL_HELMET_GOGGLES)) {
			return null;
		}

		if (lit == null || unlit == null) {
			unlit = new ItemStack(Items.STICK);
			unlit.set(DataComponents.ITEM_MODEL, GibsAndGunpowder.id("goggles_on_helmet"));
			lit = unlit.copy();
			lit.set(ModComponents.GOGGLES_ON, net.minecraft.util.Unit.INSTANCE);
		}

		return GogglesItem.isOn(worn) ? lit : unlit;
	}
}
