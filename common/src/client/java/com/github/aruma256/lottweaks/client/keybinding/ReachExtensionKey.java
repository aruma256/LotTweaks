package com.github.aruma256.lottweaks.client.keybinding;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.LotTweaksClient;
import com.github.aruma256.lottweaks.client.ModNetworkClient;
import com.github.aruma256.lottweaks.client.render.HudTextRenderer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.HitResult;

public class ReachExtensionKey extends KeyBase {

	public ReachExtensionKey(int keyCode, KeyMapping.Category category) {
		super("key.lottweaks.reach_extension", keyCode, category);
	}

	public void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks) {
		if (this.pressTime == 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !mc.player.isCreative()) {
			return;
		}
		if (!LotTweaksClient.requireServerVersion("2.3.0")) {
			HudTextRenderer.showServerSideRequiredMessage(guiGraphics, "2.3.0");
			return;
		}
		HitResult rayTraceResult = mc.getCameraEntity().pick(255.0, getPartialTick(), false);
		double dist;
		if (rayTraceResult == null || rayTraceResult.getType() == HitResult.Type.MISS) {
			dist = LotTweaks.CONFIG.MAX_RANGE;
		} else {
			dist = Math.min(LotTweaks.CONFIG.MAX_RANGE, mc.player.getEyePosition(partialTicks).distanceTo(rayTraceResult.getLocation()));
		}
		ModNetworkClient.sendReachExtensionPacket(dist);
		HudTextRenderer.showMessage(guiGraphics, String.valueOf((int)dist));
	}

}
