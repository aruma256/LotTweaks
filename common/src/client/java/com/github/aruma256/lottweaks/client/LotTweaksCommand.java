package com.github.aruma256.lottweaks.client;

import java.util.ArrayList;
import java.util.List;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.palette.ItemPalette;
import com.github.aruma256.lottweaks.client.palette.ItemState;
import com.github.aruma256.lottweaks.client.palette.PaletteConfigManager;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class LotTweaksCommand {

	private LotTweaksCommand() {}

	/** Generic because each loader has its own client command source type. */
	public static <S> void register(CommandDispatcher<S> dispatcher) {
		LiteralArgumentBuilder<S> builder = LiteralArgumentBuilder.<S>literal(LotTweaks.MODID)
			.then(LiteralArgumentBuilder.<S>literal("add")
				.executes(context -> {executeAdd(0); return Command.SINGLE_SUCCESS;})
				.then(LiteralArgumentBuilder.<S>literal("1")
					.executes(context -> {executeAdd(0); return Command.SINGLE_SUCCESS;}))
				.then(LiteralArgumentBuilder.<S>literal("2")
					.executes(context -> {executeAdd(1); return Command.SINGLE_SUCCESS;}))
			)
			.then(LiteralArgumentBuilder.<S>literal("reload")
				.executes(context -> {executeReload(); return Command.SINGLE_SUCCESS;})
			)
		;
		dispatcher.register(builder);
	}

	private static void displayError(Component message) {
		LotTweaksClient.showMessage(message.copy().withStyle(ChatFormatting.RED));
	}

	/** Registers the hotbar items, left to right up to the first empty slot, as a new cycle. Components are kept. */
	private static void executeAdd(int groupIndex) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		if (!PaletteConfigManager.isEditingAllowed()) {
			LotTweaksClient.showConfigError("lottweaks.config.editing_disabled");
			return;
		}
		List<ItemState> cycle = new ArrayList<>();
		for (int i = 0; i < Inventory.getSelectionSize(); i++) {
			ItemStack itemStack = mc.player.getInventory().getItem(i);
			if (itemStack.isEmpty()) {
				break;
			}
			ItemState itemState = new ItemState(itemStack);
			if (ItemPalette.containsExactItem(itemStack, groupIndex) || cycle.contains(itemState)) {
				String name = BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString();
				displayError(Component.translatable("lottweaks.command.add.duplicate", name, i + 1));
				return;
			}
			cycle.add(itemState);
		}

		if (cycle.isEmpty()) {
			displayError(Component.translatable("lottweaks.command.add.hotbar_empty"));
			return;
		}
		if (cycle.size() < 2) {
			displayError(Component.translatable("lottweaks.command.add.too_few"));
			return;
		}

		if (PaletteConfigManager.addCycleAndSave(cycle, groupIndex)) {
			LotTweaksClient.showMessage(Component.translatable("lottweaks.command.add.succeeded", cycle.size(), groupIndex + 1));
		} else {
			LotTweaksClient.showConfigError("lottweaks.config.save_failed");
		}
	}

	private static void executeReload() {
		if (PaletteConfigManager.loadAllFromFile()) {
			LotTweaksClient.showMessage(Component.translatable("lottweaks.command.reload_succeeded"));
		} else {
			LotTweaksClient.showConfigLoadStatus();
		}
	}

}
