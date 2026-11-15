package com.github.aruma256.lottweaks;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Server side of Reach Extension: a block interaction range modifier, kept only while in Creative. */
public final class AdjustRangeHelper {

	private static final Identifier MODIFIER_ID = Identifier.fromNamespaceAndPath(LotTweaks.MODID, "extension");

	private AdjustRangeHelper() {}

	/** Call at the start of every server tick. */
	public static void onServerTick(MinecraftServer server) {
		for (Player player : server.getPlayerList().getPlayers()) {
			if (!player.isCreative()) {
				clearRangeModifier(player);
			}
		}
	}

	private static void clearRangeModifier(Player player) {
		player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).removeModifier(MODIFIER_ID);
	}

	public static void changeRangeModifier(Player player, double dist) {
		clearRangeModifier(player);
		AttributeInstance instance = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
		instance.addPermanentModifier(new AttributeModifier(MODIFIER_ID, dist - 5 + 0.5, AttributeModifier.Operation.ADD_VALUE));
	}

}
