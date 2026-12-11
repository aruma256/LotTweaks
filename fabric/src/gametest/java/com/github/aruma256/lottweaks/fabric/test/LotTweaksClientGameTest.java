package com.github.aruma256.lottweaks.fabric.test;

import java.io.File;
import java.util.List;

import com.github.aruma256.lottweaks.LotTweaks;
import com.github.aruma256.lottweaks.client.LotTweaksClient;
import com.github.aruma256.lottweaks.client.gui.PaletteEditScreen;
import com.github.aruma256.lottweaks.client.palette.ItemGroupsConfigLoader;
import com.github.aruma256.lottweaks.client.palette.ItemPalette;
import com.github.aruma256.lottweaks.client.palette.ItemState;
import com.github.aruma256.lottweaks.client.palette.PaletteConfigManager;
import com.github.aruma256.lottweaks.fabric.LotTweaksFabricClient;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Exercises real keyboard/mouse callbacks, the mod's mixins and the client-server payloads in Creative. */
public class LotTweaksClientGameTest implements FabricClientGameTest {

    private static final Identifier REACH_MODIFIER = Identifier.fromNamespaceAndPath(LotTweaks.MODID, "extension");

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            setGameMode(context, world, GameType.CREATIVE);

            testHandshake(context);
            testDefaultConfigLoadsCleanly(context);
            testPaletteCycling(context, world);
            testReplaceBlockAndSmartPick(context, world);
            testReachExtension(context, world);
            testEditorOpensOnlyInCreative(context, world);
            LotTweaks.LOGGER.info("Client game test passed");
        }
    }

    private static void testHandshake(ClientGameTestContext context) {
        // The integrated server announces its version on join; both keys below depend on it.
        context.waitFor(client -> LotTweaksClient.requireServerVersion("2.3.0"));
    }

    /** The bundled default includes enchanted items, which only resolve inside a world. */
    private static void testDefaultConfigLoadsCleanly(ClientGameTestContext context) {
        context.runOnClient(client -> {
            File config = new File("config", ItemGroupsConfigLoader.CONFIG_FILE_NAME);
            if (config.exists() && !config.delete()) {
                throw new AssertionError("Could not remove the previous run's config");
            }
            if (!PaletteConfigManager.loadAllFromFile() || !PaletteConfigManager.isEditingAllowed()) {
                throw new AssertionError("Default config has warnings: " + PaletteConfigManager.LOG_CONFIG_WARNINGS);
            }
            if (ItemPalette.getGroupCount() != 2 || ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0) == null) {
                throw new AssertionError("Default config did not load its groups");
            }
        });
    }

    private static void testPaletteCycling(ClientGameTestContext context, TestSingleplayerContext world) {
        setServerHotbar(world, new ItemStack(Items.STONE));
        awaitHeld(context, world, Items.STONE);
        List<ItemState> cycle = context.computeOnClient(client -> ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
        ItemStack previous = cycle.getLast().toItemStack();

        context.getInput().holdKey(InputConstants.KEY_R);
        try {
            context.waitTicks(2);
            context.getInput().scroll(1);
            // Scrolling up steps backwards through the configured order, and the server must agree.
            awaitHeld(context, world, previous.getItem());
            context.takeScreenshot("palette-after-scroll");
            context.getInput().scroll(-1);
            awaitHeld(context, world, Items.STONE);
            if (context.computeOnClient(client -> client.player.getInventory().getSelectedSlot()) != 0) {
                throw new AssertionError("Palette scroll changed the selected hotbar slot");
            }
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_R);
            context.waitTick();
        }
        // Once R is released, vanilla scrolling must select a different hotbar slot.
        context.getInput().scroll(1);
        context.waitFor(client -> client.player.getInventory().getSelectedSlot() == 8);
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
        context.waitTicks(2);
    }

    private static void testReplaceBlockAndSmartPick(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos target = lookAtGround(context);
        world.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(target, Blocks.STONE.defaultBlockState()));
        context.waitFor(client -> client.level.getBlockState(target).is(Blocks.STONE));

        setServerHotbar(world, new ItemStack(Items.GRANITE));
        awaitHeld(context, world, Items.GRANITE);
        context.getInput().holdKey(InputConstants.KEY_G);
        try {
            waitForServer(context, world, "Replace Block did not change the targeted block",
                    player -> player.level().getBlockState(target).is(Blocks.GRANITE));
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_G);
            context.waitTick();
        }

        // Smart Pick on the replaced block, from an empty hand.
        setServerHotbar(world, ItemStack.EMPTY);
        context.waitFor(client -> client.player.getInventory().getSelectedItem().isEmpty()
                && client.level.getBlockState(target).is(Blocks.GRANITE));
        context.getInput().holdKey(InputConstants.KEY_V);
        try {
            awaitHeld(context, world, Items.GRANITE);
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_V);
            context.waitTick();
        }
    }

    private static void testReachExtension(ClientGameTestContext context, TestSingleplayerContext world) {
        lookAtGround(context);
        context.getInput().holdKey(InputConstants.KEY_U);
        try {
            waitForServer(context, world, "Reach Extension did not reach the server",
                    player -> player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).getModifier(REACH_MODIFIER) != null);
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_U);
            context.waitTick();
        }
        // Leaving Creative removes the extension.
        setGameMode(context, world, GameType.SURVIVAL);
        waitForServer(context, world, "Reach Extension survived leaving Creative",
                player -> player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).getModifier(REACH_MODIFIER) == null);
    }

    private static void testEditorOpensOnlyInCreative(ClientGameTestContext context, TestSingleplayerContext world) {
        // Survival (set by the previous step): the key belongs to PocketPalette, so nothing opens.
        setServerHotbar(world, new ItemStack(Items.STONE));
        context.waitFor(client -> client.player.getInventory().getItem(0).is(Items.STONE));
        hover(context, context.computeOnClient(client -> {
            client.gui.setScreen(new InventoryScreen(client.player));
            // First hotbar slot of the 176x166 inventory screen.
            return new int[] {(client.gui.screen().width - 176) / 2 + 16, (client.gui.screen().height - 166) / 2 + 150};
        }));
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(2);
        context.runOnClient(client -> {
            if (client.gui.screen() instanceof PaletteEditScreen) {
                throw new AssertionError("Editor opened outside Creative");
            }
            client.gui.setScreen(null);
        });

        setGameMode(context, world, GameType.CREATIVE);
        openCreativeAndHover(context);
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitFor(client -> client.gui.screen() instanceof PaletteEditScreen);
        context.takeScreenshot("palette-editor");
        context.runOnClient(client -> client.gui.screen().onClose());

        // With the search box focused, R is text input and must not open the editor.
        openCreativeAndHover(context);
        context.getInput().pressKey(InputConstants.KEY_T);
        awaitHoveredItem(context);
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(2);
        context.runOnClient(client -> {
            if (client.gui.screen() instanceof PaletteEditScreen) {
                throw new AssertionError("Editor opened while a text field had focus");
            }
            client.gui.setScreen(null);
        });
    }

    private static void openCreativeAndHover(ClientGameTestContext context) {
        hover(context, context.computeOnClient(client -> {
            client.gui.setScreen(new CreativeModeInventoryScreen(client.player, client.player.connection.enabledFeatures(), false));
            // First item cell of the 195x136 creative tab screen.
            return new int[] {(client.gui.screen().width - 195) / 2 + 17, (client.gui.screen().height - 136) / 2 + 26};
        }));
    }

    private static void hover(ClientGameTestContext context, int[] guiPos) {
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
        awaitHoveredItem(context);
    }

    private static void awaitHoveredItem(ClientGameTestContext context) {
        context.waitFor(client -> {
            Slot slot = LotTweaksFabricClient.getHoveredSlot((AbstractContainerScreen<?>) client.gui.screen());
            return slot != null && slot.hasItem();
        });
    }

    /** Looks straight down and returns the block under the crosshair. */
    private static BlockPos lookAtGround(ClientGameTestContext context) {
        context.runOnClient(client -> client.player.setXRot(90.0F));
        context.waitFor(client -> client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK);
        return context.computeOnClient(client -> ((BlockHitResult) client.hitResult).getBlockPos());
    }

    private static void setGameMode(ClientGameTestContext context, TestSingleplayerContext world, GameType gameType) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(gameType));
        context.waitFor(client -> client.gameMode.getPlayerMode() == gameType);
    }

    /** Clears the inventory, puts the stack in the first hotbar slot and selects it. */
    private static void setServerHotbar(TestSingleplayerContext world, ItemStack stack) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, stack.copy());
            player.inventoryMenu.broadcastChanges();
        });
    }

    /** Waits until the client and then the server (not just client prediction) hold the item. */
    private static void awaitHeld(ClientGameTestContext context, TestSingleplayerContext world, net.minecraft.world.item.Item item) {
        context.waitFor(client -> client.player.getInventory().getSelectedSlot() == 0
                && client.player.getInventory().getItem(0).is(item));
        waitForServer(context, world, "Server did not confirm the held item " + item,
                player -> player.getInventory().getItem(0).is(item));
    }

    private static void waitForServer(ClientGameTestContext context, TestSingleplayerContext world, String failure,
            java.util.function.Predicate<ServerPlayer> condition) {
        for (int tick = 0; tick < ClientGameTestContext.DEFAULT_TIMEOUT; tick++) {
            if (world.getServer().computeOnServer(server -> condition.test(server.getPlayerList().getPlayers().getFirst()))) {
                return;
            }
            context.waitTick();
        }
        throw new AssertionError(failure);
    }
}
