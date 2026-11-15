package com.github.aruma256.lottweaks.network;

import java.nio.charset.StandardCharsets;

import com.github.aruma256.lottweaks.AdjustRangeHelper;
import com.github.aruma256.lottweaks.LotTweaks;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Payloads and their server-side handling. The loader layer registers the payload
 * types and routes received payloads to the {@code handle} methods.
 * The wire formats must stay compatible with older LotTweaks versions.
 */
public final class ModNetwork {

	private ModNetwork() {}

	/** Tells a joining client which LotTweaks version the server runs. */
	public static void sendHandshakePacket(ServerPlayer player, String version) {
		player.connection.send(new ClientboundCustomPayloadPacket(new HandshakePacket(version)));
	}

	// ReplaceBlock

	public record ReplaceBlockPacket(BlockPos pos, BlockState state, BlockState checkState) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ReplaceBlockPacket> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(LotTweaks.MODID, "replace"));
		public static final StreamCodec<FriendlyByteBuf, ReplaceBlockPacket> CODEC = StreamCodec.of(
			(buf, packet) -> packet.toBytes(buf),
			ReplaceBlockPacket::new
		);

		@Override
		public Type<ReplaceBlockPacket> type() {
			return TYPE;
		}

		public ReplaceBlockPacket(FriendlyByteBuf buf) {
			this(buf.readBlockPos(), Block.stateById(buf.readInt()), Block.stateById(buf.readInt()));
		}

		public void toBytes(FriendlyByteBuf buf) {
			buf.writeBlockPos(this.pos);
			buf.writeInt(Block.getId(state));
			buf.writeInt(Block.getId(checkState));
		}

		public void handle(MinecraftServer server, ServerPlayer player) {
			if (!player.isCreative()) {
				return;
			}
			if (LotTweaks.CONFIG.REQUIRE_OP_TO_USE_REPLACE && server.getPlayerList().getOps().get(player.nameAndId()) == null) {
				return;
			}
			if (state.getBlock() == Blocks.AIR) {
				return;
			}
			double dist = player.getEyePosition(1.0F).distanceTo(new Vec3(pos.getX(), pos.getY(), pos.getZ()));
			if (dist > LotTweaks.CONFIG.MAX_RANGE) {
				return;
			}
			if (player.level().getBlockState(pos) != checkState) {
				return;
			}
			server.execute(() -> {
				player.level().setBlock(pos, state, 2);
			});
		}
	}

	// ReachExtension

	public record ReachExtensionPacket(double dist) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ReachExtensionPacket> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(LotTweaks.MODID, "adjust_range"));
		public static final StreamCodec<FriendlyByteBuf, ReachExtensionPacket> CODEC = StreamCodec.of(
			(buf, packet) -> packet.toBytes(buf),
			ReachExtensionPacket::new
		);

		@Override
		public Type<ReachExtensionPacket> type() {
			return TYPE;
		}

		public ReachExtensionPacket(FriendlyByteBuf buf) {
			this(buf.readDouble());
		}

		public void toBytes(FriendlyByteBuf buf) {
			buf.writeDouble(this.dist);
		}

		public void handle(MinecraftServer server, ServerPlayer player) {
			if (!player.isCreative()) {
				return;
			}
			server.execute(() -> {
				if (dist < 0) {
					return;
				}
				double clippedDist = Math.min(LotTweaks.CONFIG.MAX_RANGE, dist);
				AdjustRangeHelper.changeRangeModifier(player, clippedDist);
			});
		}
	}

	// Handshake

	public record HandshakePacket(String version) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<HandshakePacket> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(LotTweaks.MODID, "hello"));
		public static final StreamCodec<FriendlyByteBuf, HandshakePacket> CODEC = StreamCodec.of(
			(buf, packet) -> packet.toBytes(buf),
			HandshakePacket::new
		);

		@Override
		public Type<HandshakePacket> type() {
			return TYPE;
		}

		public HandshakePacket(FriendlyByteBuf buf) {
			this(buf.readCharSequence(buf.readInt(), StandardCharsets.UTF_8).toString());
		}

		public void toBytes(FriendlyByteBuf buf) {
			buf.writeInt(version.length());
			buf.writeCharSequence(version, StandardCharsets.UTF_8);
		}
	}

}
