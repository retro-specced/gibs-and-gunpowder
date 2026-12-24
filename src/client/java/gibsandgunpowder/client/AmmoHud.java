package gibsandgunpowder.client;

import gibsandgunpowder.gun.GunController;
import gibsandgunpowder.gun.GunItem;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Rounds in the clip and spare rounds carried, beside the hotbar, plus a bar while reloading. */
final class AmmoHud {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFFAAAAAA;
	private static final int LOW = 0xFFFF5555;
	private static final int BAR_WIDTH = 30;

	private AmmoHud() {
	}

	static void draw(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || player.isSpectator()) {
			return;
		}

		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof GunItem gun)) {
			return;
		}

		Font font = minecraft.font;
		int loaded = GunItem.loaded(stack);
		boolean low = loaded * 4 <= gun.stats().clip();
		boolean hotbarIndicator = minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
		int x = graphics.guiWidth() / 2 + 91 + (hotbarIndicator ? 30 : 8);
		int y = graphics.guiHeight() - 15;
		String clip = Integer.toString(loaded);
		String spare = player.hasInfiniteMaterials() ? "\u221E" : Integer.toString(GunController.countAmmo(player.getInventory(), gun.stats()));
		graphics.text(font, clip, x, y, low ? LOW : WHITE);
		graphics.text(font, " / " + spare, x + font.width(clip), y, GREY);

		float progress = GunFeel.reloadProgress();
		if (progress >= 0.0F) {
			int left = (graphics.guiWidth() - BAR_WIDTH) / 2;
			int top = graphics.guiHeight() / 2 + 14;
			graphics.fill(left - 1, top - 1, left + BAR_WIDTH + 1, top + 3, 0xA0000000);
			graphics.fill(left, top, left + Math.round(BAR_WIDTH * progress), top + 2, WHITE);
		}
	}
}
