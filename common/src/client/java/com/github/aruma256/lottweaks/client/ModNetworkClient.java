package com.github.aruma256.lottweaks.client;

import com.github.aruma256.lottweaks.network.ModNetwork.ReachExtensionPacket;
import com.github.aruma256.lottweaks.network.ModNetwork.ReplaceBlockPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.state.BlockState;

/** Client-to-server payloads. Callers check the server's LotTweaks version first. */
public final class ModNetworkClient {

	private ModNetworkClient() {}

	public static void sendReplaceBlockPacket(BlockPos pos, BlockState state, BlockState checkState) {
		send(new ReplaceBlockPacket(pos, state, checkState));
	}

	public static void sendReachExtensionPacket(double dist) {
		send(new ReachExtensionPacket(dist));
	}

	private static void send(CustomPacketPayload payload) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null) {
			connection.send(new ServerboundCustomPayloadPacket(payload));
		}
	}

}
