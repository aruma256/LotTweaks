package com.github.aruma256.lottweaks.client.keybinding;

import java.util.Deque;
import java.util.LinkedList;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** A key that, while held in Creative, cycles the selected hotbar slot through candidate items by scrolling. */
public abstract class ItemCycleKeyBase extends KeyBase {

	protected final Deque<ItemStack> candidates = new LinkedList<>();
	protected int lastRotateTime = -1;
	protected byte rotateDirection = 0;

	public ItemCycleKeyBase(String description, int keyCode, KeyMapping.Category category) {
		super(description, keyCode, category);
	}

	protected void addToCandidatesWithDedup(ItemStack itemStack) {
		for (ItemStack c: candidates) {
			if (ItemStack.matches(c, itemStack)) {
				return;
			}
		}
		candidates.add(itemStack);
	}

	protected void rotateCandidatesForward() {
		candidates.addFirst(candidates.pollLast());
		this.lastRotateTime = this.pressTime;
		this.rotateDirection = 1;
	}

	protected void rotateCandidatesBackward() {
		candidates.addLast(candidates.pollFirst());
		this.lastRotateTime = this.pressTime;
		this.rotateDirection = -1;
	}

	protected void updateCurrentItemStack(ItemStack itemStack) {
		Minecraft mc = Minecraft.getInstance();
		mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), itemStack);
		mc.gameMode.handleCreativeModeItemAdd(mc.player.getItemInHand(InteractionHand.MAIN_HAND), 36 + mc.player.getInventory().getSelectedSlot());
	}

	@Override
	protected void onKeyPressStart() {
		this.lastRotateTime = 0;
		this.rotateDirection = 0;
	}

	@Override
	protected void onKeyReleased() {
		candidates.clear();
	}

	private static boolean isCreativePlayer() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.isCreative();
	}

	protected boolean shouldRenderCandidates() {
		return this.pressTime != 0 && isCreativePlayer() && !candidates.isEmpty();
	}

	/** Returns whether this key consumes the scroll, even without candidates. */
	public boolean onScroll(double wheel) {
		if (this.pressTime == 0 || wheel == 0 || !isCreativePlayer()) {
			return false;
		}
		if (candidates.isEmpty()) {
			return true;
		}
		if (wheel > 0) {
			this.rotateCandidatesForward();
		} else {
			this.rotateCandidatesBackward();
		}
		this.updateCurrentItemStack(candidates.getFirst());
		return true;
	}

	public abstract void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks);

}
