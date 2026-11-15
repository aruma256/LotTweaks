package com.github.aruma256.lottweaks.client.keybinding;

import com.github.aruma256.lottweaks.client.LotTweaksClient;
import com.github.aruma256.lottweaks.client.render.ItemStackRenderer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class SmartPickKey extends ItemCycleKeyBase {

	private final BlockSearcher blockSearcher = new BlockSearcher();
	private final PickHistory pickHistory;

	private boolean isHistoryMode = false;

	public SmartPickKey(int keyCode, KeyMapping.Category category, PickHistory pickHistory) {
		super("key.lottweaks.smart_pick", keyCode, category);
		this.pickHistory = pickHistory;
	}

	@Override
	protected void onKeyPressStart() {
		super.onKeyPressStart();
		candidates.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		if (!mc.player.isCreative()) {
			if (mc.hitResult != null) {
				LotTweaksClient.invokeVanillaPick();
			}
			return;
		}
		if (!mc.player.isShiftKeyDown()) {
			normalModePick();
		} else {
			historyModePick();
		}
	}

	private static boolean pickBlockAtTarget(HitResult rayTraceResult) {
		Minecraft mc = Minecraft.getInstance();
		final HitResult tmpHitResult = mc.hitResult;
		mc.hitResult = rayTraceResult;
		LotTweaksClient.invokeVanillaPick();
		mc.hitResult = tmpHitResult;

		if (rayTraceResult == null || rayTraceResult.getType() != HitResult.Type.BLOCK) {
			return false;
		}
		BlockPos blockPos = ((BlockHitResult)rayTraceResult).getBlockPos();
		BlockState blockState = mc.level.getBlockState(blockPos);
		if (blockState.isAir()) {
			return false;
		}
		return !blockState.getCloneItemStack(mc.level, blockPos, true).isEmpty();
	}

	private void normalModePick() {
		Minecraft mc = Minecraft.getInstance();
		HitResult rayTraceResult = mc.getCameraEntity().pick(255.0, getPartialTick(), false);
		if (rayTraceResult == null) {
			return;
		}
		boolean succeeded = pickBlockAtTarget(rayTraceResult);
		if (!succeeded) {
			return;
		}
		ItemStack itemStack = mc.player.getInventory().getSelectedItem();
		if (itemStack.isEmpty()) {
			return;
		}
		addToCandidatesWithDedup(itemStack);
		BlockPos pos = ((BlockHitResult)rayTraceResult).getBlockPos();
		for (ItemStack surroundingItem : blockSearcher.searchSurroundingBlocks(pos)) {
			addToCandidatesWithDedup(surroundingItem);
		}
	}

	private void historyModePick() {
		if (!pickHistory.isEmpty()) {
			candidates.addAll(pickHistory.getAll());
			candidates.addFirst(Minecraft.getInstance().player.getInventory().getSelectedItem());
			isHistoryMode = true;
		}
	}

	@Override
	protected void onKeyReleased() {
		super.onKeyReleased();
		isHistoryMode = false;
	}

	@Override
	public void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks) {
		if (!shouldRenderCandidates()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (!isHistoryMode) {
			int x = mc.getWindow().getGuiScaledWidth() / 2 - 8;
			int y = mc.getWindow().getGuiScaledHeight() / 2 - 8;
			ItemStackRenderer.renderItemStacks(guiGraphics, candidates, x, y, pressTime, partialTicks, lastRotateTime, rotateDirection);
		} else {
			int x = mc.getWindow().getGuiScaledWidth() / 2 - 90 + mc.player.getInventory().getSelectedSlot() * 20 + 2;
			int y = mc.getWindow().getGuiScaledHeight() - 16 - 3;
			ItemStackRenderer.renderItemStacks(guiGraphics, candidates, x, y, pressTime, partialTicks, lastRotateTime, rotateDirection, ItemStackRenderer.RenderMode.LINE);
		}
	}

	/** Records blocks the player starts breaking in Creative, for the history mode. */
	public void onBlockAttacked(Player player, Level level, BlockPos pos) {
		if (!level.isClientSide() || !player.isCreative()) {
			return;
		}
		BlockState blockState = level.getBlockState(pos);
		pickHistory.add(blockState.getCloneItemStack(level, pos, true));
	}

}
