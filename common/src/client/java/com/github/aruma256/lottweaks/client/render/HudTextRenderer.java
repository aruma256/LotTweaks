package com.github.aruma256.lottweaks.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

public final class HudTextRenderer {

	// Vertical offset from bottom of screen
	private static final int MESSAGE_Y_OFFSET_FROM_BOTTOM = 70;

	private static final int COLOR_DEFAULT = 0xFFFFFF;
	private static final int COLOR_ERROR = 0xFF9090;

	private HudTextRenderer() {}

	public static void showServerSideRequiredMessage(GuiGraphicsExtractor guiGraphics, String requiredVersion) {
		showMessage(guiGraphics, Component.translatable("lottweaks.hud.server_required", requiredVersion).getString(), COLOR_ERROR);
	}

	public static void showMessage(GuiGraphicsExtractor guiGraphics, String msg) {
		showMessage(guiGraphics, msg, COLOR_DEFAULT);
	}

	private static void showMessage(GuiGraphicsExtractor guiGraphics, String msg, int color) {
		Minecraft mc = Minecraft.getInstance();
		int x = (mc.getWindow().getGuiScaledWidth() - mc.font.width(msg)) / 2;
		int y = mc.getWindow().getGuiScaledHeight() - MESSAGE_Y_OFFSET_FROM_BOTTOM;
		guiGraphics.text(mc.font, msg, x, y, ARGB.opaque(color));
	}

}
