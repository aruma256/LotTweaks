package com.github.aruma256.lottweaks.client.keybinding;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.LotTweaksClient;
import com.github.aruma256.lottweaks.client.ModNetworkClient;
import com.github.aruma256.lottweaks.client.render.HudTextRenderer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class ReplaceBlockKey extends KeyBase {

	private final PickHistory pickHistory;
	private BlockState lockedBlockState = null;

	public ReplaceBlockKey(int keyCode, KeyMapping.Category category, PickHistory pickHistory) {
		super("key.lottweaks.replace_block", keyCode, category);
		this.pickHistory = pickHistory;
	}

	@Override
	protected void onKeyPressStart() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			lockedBlockState = null;
			return;
		}
		if (mc.player.isShiftKeyDown() ^ LotTweaks.CONFIG.INVERT_REPLACE_LOCK) {
			HitResult target = mc.hitResult;
			if (target != null && target.getType() == HitResult.Type.BLOCK){
				lockedBlockState = mc.level.getBlockState(((BlockHitResult)target).getBlockPos());
			} else {
				lockedBlockState = Blocks.AIR.defaultBlockState();
			}
		} else {
			lockedBlockState = null;
		}
	}

	@Override
	protected void onKeyReleased() {
		lockedBlockState = null;
	}

	/** Whether the locked-replace selection box should replace the vanilla block outline. */
	public boolean isLockedReplaceActive() {
		return this.pressTime != 0 && lockedBlockState != null;
	}

	public void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks) {
		if (this.pressTime == 0) {
			return;
		}
		if (!LotTweaksClient.requireServerVersion("2.2.1")) {
			HudTextRenderer.showServerSideRequiredMessage(guiGraphics, "2.2.1");
			return;
		}
		if (this.pressTime==1 || this.pressTime > LotTweaks.CONFIG.REPLACE_INTERVAL) {
			this.execReplace();
			if (this.pressTime==1) {
				this.pressTime++;
			}
		}
	}

	private void execReplace() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !mc.player.isCreative()) {
			return;
		}
		HitResult target = mc.hitResult;
		if (target == null || target.getType() != HitResult.Type.BLOCK){
			return;
		}
		BlockPos pos = ((BlockHitResult)target).getBlockPos();
		BlockState state = mc.level.getBlockState(pos);
		if (state.isAir()) {
			return;
		}
		if (lockedBlockState != null && lockedBlockState != state) {
			return;
		}
		ItemStack itemStack = mc.player.getInventory().getSelectedItem();
		Block block = Block.byItem(itemStack.getItem());
		if (itemStack.isEmpty() || block == Blocks.AIR) {
			return;
		}
		BlockState newBlockState = block.getStateForPlacement(new BlockPlaceContext(mc.player, InteractionHand.MAIN_HAND, itemStack, (BlockHitResult)target));
		if (newBlockState == null) {
			return;
		}
		ModNetworkClient.sendReplaceBlockPacket(pos, newBlockState, state);
		pickHistory.add(state.getCloneItemStack(mc.level, pos, true));
	}

}
