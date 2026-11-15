package com.github.aruma256.lottweaks.client.keybinding;

import java.util.List;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.palette.ItemPalette;
import com.github.aruma256.lottweaks.client.palette.ItemState;
import com.github.aruma256.lottweaks.client.render.ItemStackRenderer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

public class PaletteKey extends ItemCycleKeyBase {

	private int phase = 0;

	// PocketPalette looks this mapping up by name to leave a shared Creative binding to LotTweaks.
	public PaletteKey(int keyCode, KeyMapping.Category category) {
		super("key.lottweaks.palette", keyCode, category);
	}

	private void updatePhase() {
		if (this.doubleTapTick == 0) {
			phase = 0;
		} else {
			// Double-tap cycles through all groups (toggle 0/1 when 2 or fewer)
			phase = (phase + 1) % Math.max(2, ItemPalette.getGroupCount());
		}
	}

	private int getGroupIndex() {
		int maxGroups = ItemPalette.getGroupCount();
		if (maxGroups == 0) {
			return 0;
		}
		if (LotTweaks.CONFIG.SNEAK_TO_SWITCH_GROUP) {
			return Minecraft.getInstance().player.isShiftKeyDown() ? 1 : 0;
		}
		return this.phase % maxGroups;
	}

	@Override
	protected void onKeyPressStart() {
		super.onKeyPressStart();
		this.updatePhase();
		candidates.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !mc.player.isCreative()) {
			return;
		}
		ItemStack itemStack = mc.player.getInventory().getSelectedItem();
		if (itemStack.isEmpty()) {
			return;
		}
		List<ItemState> entries = ItemPalette.getCycleEntries(itemStack, getGroupIndex());
		if (entries == null || entries.size() <= 1) {
			return;
		}
		// The first entry stands for the held stack; keep the stack itself so its components survive a full turn.
		candidates.add(itemStack);
		for (ItemState entry : entries.subList(1, entries.size())) {
			candidates.add(entry.toItemStack());
		}
	}

	@Override
	public void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks) {
		if (this.pressTime == 0) {
			candidates.clear();
			return;
		}
		if (!shouldRenderCandidates()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int x = mc.getWindow().getGuiScaledWidth() / 2 - 90 + mc.player.getInventory().getSelectedSlot() * 20 + 2;
		int y = mc.getWindow().getGuiScaledHeight() - 16 - 3;
		y -= 50 + (20 + candidates.size());
		ItemStackRenderer.renderItemStacks(guiGraphics, candidates, x, y, pressTime, partialTicks, lastRotateTime, rotateDirection);
	}

}
