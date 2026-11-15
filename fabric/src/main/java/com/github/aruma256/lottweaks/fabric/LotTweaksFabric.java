package com.github.aruma256.lottweaks.fabric;

import com.github.aruma256.lottweaks.AdjustRangeHelper;
import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.network.ModNetwork;
import com.github.aruma256.lottweaks.network.ModNetwork.HandshakePacket;
import com.github.aruma256.lottweaks.network.ModNetwork.ReachExtensionPacket;
import com.github.aruma256.lottweaks.network.ModNetwork.ReplaceBlockPacket;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric entry point for both sides: registers payloads and connects server events to the shared code. */
public class LotTweaksFabric implements ModInitializer {

	// The handshake carries the version from fabric.mod.json, so it cannot drift from the build.
	private static final String VERSION = FabricLoader.getInstance().getModContainer(LotTweaks.MODID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElse("0");

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(ReplaceBlockPacket.TYPE, ReplaceBlockPacket.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReachExtensionPacket.TYPE, ReachExtensionPacket.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandshakePacket.TYPE, HandshakePacket.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ReplaceBlockPacket.TYPE,
				(payload, context) -> payload.handle(context.server(), context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ReachExtensionPacket.TYPE,
				(payload, context) -> payload.handle(context.server(), context.player()));

		ServerTickEvents.START_SERVER_TICK.register(AdjustRangeHelper::onServerTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				ModNetwork.sendHandshakePacket(handler.player, VERSION));
	}

}
