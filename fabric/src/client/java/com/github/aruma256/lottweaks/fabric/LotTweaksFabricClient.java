package com.github.aruma256.lottweaks.fabric;

import com.github.aruma256.lottweaks.client.LotTweaksClient;
import com.github.aruma256.lottweaks.client.LotTweaksCommand;
import com.github.aruma256.lottweaks.fabric.mixin.AbstractContainerScreenAccessor;
import com.github.aruma256.lottweaks.fabric.mixin.VanillaPickInvoker;
import com.github.aruma256.lottweaks.network.ModNetwork.HandshakePacket;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.Slot;

/** Fabric client entry point: connects Fabric API events to {@link LotTweaksClient}. Mixins cover the rest. */
public class LotTweaksFabricClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		KeyMapping.Category.register(LotTweaksClient.KEY_CATEGORY.id());
		for (KeyMapping key : LotTweaksClient.getKeyMappings()) {
			KeyMappingHelper.registerKeyMapping(key);
		}
		LotTweaksClient.setVanillaPickInvoker(() ->
				((VanillaPickInvoker) Minecraft.getInstance()).lottweaks_invokeVanillaItemPick());

		ClientTickEvents.END_CLIENT_TICK.register(LotTweaksClient::onEndTick);
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) ->
				// Returning false cancels the vanilla outline.
				!LotTweaksClient.onRenderBlockOutline(context.poseStack(), context.submitNodeCollector(),
						context.levelState().cameraRenderState.pos, outlineRenderState.pos()));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			LotTweaksClient.onAttackBlock(player, level, pos);
			return InteractionResult.PASS;
		});
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) {
				return;
			}
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) ->
					!LotTweaksClient.onContainerMouseClicked(getHoveredSlot((AbstractContainerScreen<?>) s), event));
		});

		ClientPlayConnectionEvents.INIT.register((handler, client) -> LotTweaksClient.onConnectionInit());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> LotTweaksClient.onJoinWorld());
		ClientPlayNetworking.registerGlobalReceiver(HandshakePacket.TYPE,
				(payload, context) -> LotTweaksClient.onHandshake(payload.version()));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> LotTweaksCommand.register(dispatcher));
	}

	/** The slot under the mouse in a container screen, or null. */
	public static Slot getHoveredSlot(AbstractContainerScreen<?> screen) {
		SlotWidget widget = ((AbstractContainerScreenAccessor) screen).lottweaks$getHoveredSlotWidget();
		return widget != null ? widget.slot() : null;
	}
}
