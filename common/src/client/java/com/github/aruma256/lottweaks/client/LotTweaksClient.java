package com.github.aruma256.lottweaks.client;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.gui.PaletteEditorOpener;
import com.github.aruma256.lottweaks.client.keybinding.KeyBase;
import com.github.aruma256.lottweaks.client.keybinding.PaletteKey;
import com.github.aruma256.lottweaks.client.keybinding.PickHistory;
import com.github.aruma256.lottweaks.client.keybinding.ReachExtensionKey;
import com.github.aruma256.lottweaks.client.keybinding.ReplaceBlockKey;
import com.github.aruma256.lottweaks.client.keybinding.SmartPickKey;
import com.github.aruma256.lottweaks.client.palette.PaletteConfigManager;
import com.github.aruma256.lottweaks.client.render.SelectionBoxRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Loader-independent client logic. Each loader's entry point turns its own events
 * and hooks into calls on this class; the shared code never calls back into a loader.
 */
public final class LotTweaksClient {

	/** The key category the loader must register. */
	public static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(
			Identifier.fromNamespaceAndPath(LotTweaks.MODID, "keys"));

	private static final PickHistory PICK_HISTORY = new PickHistory();
	private static final SmartPickKey SMART_PICK_KEY = new SmartPickKey(InputConstants.KEY_V, KEY_CATEGORY, PICK_HISTORY);
	private static final PaletteKey PALETTE_KEY = new PaletteKey(InputConstants.KEY_R, KEY_CATEGORY);
	private static final ReplaceBlockKey REPLACE_BLOCK_KEY = new ReplaceBlockKey(InputConstants.KEY_G, KEY_CATEGORY, PICK_HISTORY);
	private static final ReachExtensionKey REACH_EXTENSION_KEY = new ReachExtensionKey(InputConstants.KEY_U, KEY_CATEGORY);
	private static final KeyBase[] KEYS = {SMART_PICK_KEY, PALETTE_KEY, REPLACE_BLOCK_KEY, REACH_EXTENSION_KEY};

	private static final String NO_SERVER_VERSION = "0";
	private static String serverVersion = NO_SERVER_VERSION;

	// Minecraft.pickBlockOrEntity is private, so the loader supplies a way to call it.
	private static Runnable vanillaPickInvoker = () -> {};

	private LotTweaksClient() {}

	/** The key mappings the loader must register. */
	public static KeyMapping[] getKeyMappings() {
		return KEYS.clone();
	}

	/** The loader must supply a call to the vanilla pick-block action ({@code Minecraft.pickBlockOrEntity}). */
	public static void setVanillaPickInvoker(Runnable invoker) {
		vanillaPickInvoker = invoker;
	}

	public static void invokeVanillaPick() {
		vanillaPickInvoker.run();
	}

	public static void onEndTick(Minecraft client) {
		for (KeyBase key : KEYS) {
			key.onEndTick(client);
		}
	}

	/** @return whether a key consumed the scroll, so the hotbar selection must not change */
	public static boolean onScroll(double scrollAmount) {
		return SMART_PICK_KEY.onScroll(scrollAmount) || PALETTE_KEY.onScroll(scrollAmount);
	}

	public static void onRenderHotbar(GuiGraphicsExtractor guiGraphics, float partialTicks) {
		SMART_PICK_KEY.onRenderHotbar(guiGraphics, partialTicks);
		PALETTE_KEY.onRenderHotbar(guiGraphics, partialTicks);
		REPLACE_BLOCK_KEY.onRenderHotbar(guiGraphics, partialTicks);
		REACH_EXTENSION_KEY.onRenderHotbar(guiGraphics, partialTicks);
	}

	/**
	 * Call before the vanilla block outline is drawn.
	 *
	 * @return whether LotTweaks drew its own outline, so the vanilla one must be skipped
	 */
	public static boolean onRenderBlockOutline(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, Vec3 cameraPos, BlockPos blockPos) {
		return REPLACE_BLOCK_KEY.isLockedReplaceActive()
				&& SelectionBoxRenderer.render(poseStack, submitNodeCollector, cameraPos, blockPos);
	}

	/** Call when the player starts attacking a block. */
	public static void onAttackBlock(Player player, Level level, BlockPos pos) {
		SMART_PICK_KEY.onBlockAttacked(player, level, pos);
	}

	/**
	 * Call only for keys the container screen left unhandled, so text fields take priority.
	 *
	 * @param hoveredSlot the slot under the mouse, or null
	 * @return whether the editor handled the input, so the container must not process it
	 */
	public static boolean onContainerKeyPressed(Slot hoveredSlot, KeyEvent event) {
		return PALETTE_KEY.matches(event) && PaletteEditorOpener.tryOpen(hoveredSlot);
	}

	/**
	 * Call before the container processes the click, so it cannot move or drop the hovered item.
	 *
	 * @param hoveredSlot the slot under the mouse, or null
	 * @return whether the editor handled the input, so the container must not process it
	 */
	public static boolean onContainerMouseClicked(Slot hoveredSlot, MouseButtonEvent event) {
		return PALETTE_KEY.matchesMouse(event) && PaletteEditorOpener.tryOpen(hoveredSlot);
	}

	/** Call when a connection starts, before the server can send its handshake. */
	public static void onConnectionInit() {
		serverVersion = NO_SERVER_VERSION;
	}

	/** Call when the server's handshake payload arrives. */
	public static void onHandshake(String version) {
		serverVersion = version;
	}

	public static void onJoinWorld() {
		// ItemStack defaults and dynamic registries are only available after joining (26.1+).
		PaletteConfigManager.loadAllFromFile();
		showConfigLoadStatus();
	}

	/** Whether the connected server runs LotTweaks of at least the given version. */
	public static boolean requireServerVersion(String requiredVersion) {
		return compareVersions(serverVersion, requiredVersion) >= 0;
	}

	/** Compares dot-separated numeric versions; missing or non-numeric parts count as 0. */
	static int compareVersions(String a, String b) {
		String[] partsA = a.split("\\.");
		String[] partsB = b.split("\\.");
		for (int i = 0; i < Math.max(partsA.length, partsB.length); i++) {
			int cmp = Integer.compare(versionPart(partsA, i), versionPart(partsB, i));
			if (cmp != 0) {
				return cmp;
			}
		}
		return 0;
	}

	private static int versionPart(String[] parts, int index) {
		if (index >= parts.length) {
			return 0;
		}
		try {
			return Integer.parseInt(parts[index]);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** Reports the result of the last config load: each warning, and whether editing got disabled. */
	public static void showConfigLoadStatus() {
		if (LotTweaks.CONFIG.SHOW_BLOCKCONFIG_ERROR_LOG_TO_CHAT) {
			for (String line : PaletteConfigManager.LOG_CONFIG_WARNINGS) {
				showMessage(Component.literal("LotTweaks: " + line).withStyle(ChatFormatting.RED));
			}
		}
		if (!PaletteConfigManager.isEditingAllowed()) {
			showConfigError("lottweaks.config.editing_disabled");
		}
	}

	public static void showConfigError(String translationKey) {
		showMessage(Component.translatable(translationKey).withStyle(ChatFormatting.RED));
	}

	/** Shows a client-only message in chat. */
	public static void showMessage(Component message) {
		Minecraft.getInstance().gui.chatListener().handleSystemMessage(message, false);
	}

}
