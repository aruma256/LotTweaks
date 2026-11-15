package com.github.aruma256.lottweaks.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.aruma256.lottweaks.client.LotTweaksClient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Mixin(Hud.class)
public abstract class HotbarRendererHook {

	@Inject(at = @At("TAIL"), method = "extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V")
	private void lottweaks_renderHotbar(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo info) {
		LotTweaksClient.onRenderHotbar(guiGraphics, deltaTracker.getGameTimeDeltaPartialTick(true));
	}

}
