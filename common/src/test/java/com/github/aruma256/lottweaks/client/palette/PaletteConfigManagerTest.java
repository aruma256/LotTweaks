package com.github.aruma256.lottweaks.client.palette;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import com.github.aruma256.lottweaks.MinecraftBootstrapExtension;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ExtendWith(MinecraftBootstrapExtension.class)
public class PaletteConfigManagerTest {

    @org.junit.jupiter.api.io.TempDir
    File tempDir;

    @BeforeEach
    public void setUp() {
        PaletteConfigManager.setConfigDir(tempDir);
        ItemPalette.clear();
    }

    @AfterEach
    public void tearDown() {
        // Restore the production default so other tests are unaffected
        PaletteConfigManager.setConfigDir(new File("config"));
        ItemPalette.clear();
    }

    // The bundled default contains enchanted items, which only resolve inside a world.
    private void writeEmptyConfig() throws IOException {
        Files.writeString(new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath(), """
            {"config_version": 1, "groups": [[], []]}
            """);
    }

    @Test
    public void testLoadAllFromFile_createsConfigWhenMissing() {
        assertFalse(ItemGroupsConfigLoader.configExists(tempDir));

        PaletteConfigManager.loadAllFromFile();

        // A config file must exist afterwards (copied default or empty default)
        assertTrue(ItemGroupsConfigLoader.configExists(tempDir));
    }

    @Test
    public void testLoadAllFromFile_loadsGroupsIntoPalette() throws IOException {
        String json = """
            {
              "config_version": 1,
              "groups": [
                [
                  [{"id": "minecraft:stone"}, {"id": "minecraft:granite"}]
                ]
              ]
            }
            """;
        Files.writeString(new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath(), json);

        boolean ok = PaletteConfigManager.loadAllFromFile();

        assertTrue(ok, "Warnings: " + PaletteConfigManager.LOG_CONFIG_WARNINGS);
        assertTrue(PaletteConfigManager.LOG_CONFIG_WARNINGS.isEmpty());
        assertNotNull(ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
    }

    @Test
    public void testLoadAllFromFile_recordsWarningsAndReturnsFalse() throws IOException {
        Files.writeString(new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath(),
                "{ broken json !!");

        boolean ok = PaletteConfigManager.loadAllFromFile();

        assertFalse(ok);
        assertFalse(PaletteConfigManager.LOG_CONFIG_WARNINGS.isEmpty());
    }

    @Test
    public void testLoadAllFromFile_clearsPreviousWarnings() throws IOException {
        Files.writeString(new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath(),
                "{ broken json !!");
        PaletteConfigManager.loadAllFromFile();
        assertFalse(PaletteConfigManager.LOG_CONFIG_WARNINGS.isEmpty());

        Files.writeString(new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath(), """
            {"config_version": 1, "groups": []}
            """);
        boolean ok = PaletteConfigManager.loadAllFromFile();

        assertTrue(ok);
        assertTrue(PaletteConfigManager.LOG_CONFIG_WARNINGS.isEmpty());
    }

    @Test
    public void testApplyGroupDataAndSave_registersAndPersistsCycle() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        List<ItemState> newCycle = new ArrayList<>();
        newCycle.add(new ItemState(new ItemStack(Items.STONE)));
        newCycle.add(new ItemState(new ItemStack(Items.GRANITE)));

        // Mutate the live group data the way the palette editor does
        List<List<List<ItemState>>> groupData = ItemPalette.getGroupData();
        groupData.get(0).add(newCycle);

        assertTrue(PaletteConfigManager.applyGroupDataAndSave());

        // Palette is updated in memory
        assertNotNull(ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
        // ... and persisted to disk
        ItemGroupsConfigLoader.LoadResult saved = ItemGroupsConfigLoader.load(tempDir);
        assertEquals(1, saved.groups().get(0).size());
    }

    @Test
    public void loadWithWarningsKeepsValidEntriesButBlocksWrites() throws IOException {
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        String valid = """
            {"config_version":1,"groups":[[[{"id":"minecraft:stone"},{"id":"minecraft:granite"}]]]}
            """;
        for (String invalid : List.of("{ broken json", """
                {"config_version":1,"groups":[[[{"id":"minecraft:stone"},{"id":"minecraft:granite"},{"id":"missing:item"}]]]}
                """, """
                {"config_version":1,"groups":[[[{"id":"minecraft:stone","components":"invalid"},{"id":"minecraft:granite"}]]]}
                """)) {
            Files.writeString(file, valid);
            assertTrue(PaletteConfigManager.loadAllFromFile());
            Files.writeString(file, invalid);
            assertFalse(PaletteConfigManager.loadAllFromFile());
            assertFalse(PaletteConfigManager.isEditingAllowed());
            // Whatever could be parsed stays usable; an unreadable file leaves the palette empty.
            boolean readable = !invalid.startsWith("{ broken");
            assertEquals(readable, ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0) != null);
            assertFalse(PaletteConfigManager.addCycleAndSave(List.of(
                    new ItemState(new ItemStack(Items.DIRT)), new ItemState(new ItemStack(Items.SAND))), 0));
            assertFalse(PaletteConfigManager.saveAllToFile());
            assertFalse(PaletteConfigManager.applyGroupDataAndSave());
            assertEquals(invalid, Files.readString(file));

            Files.writeString(file, valid);
            assertTrue(PaletteConfigManager.loadAllFromFile());
            assertTrue(PaletteConfigManager.isEditingAllowed());
            assertTrue(PaletteConfigManager.saveAllToFile());
        }
    }

    @Test
    public void failedSerializationPreservesOriginalFile() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        String original = Files.readString(file);
        List<ItemState> invalidCycle = new ArrayList<>();
        invalidCycle.add(null);
        assertFalse(ItemGroupsConfigLoader.save(tempDir, List.of(List.of(invalidCycle))));
        assertEquals(original, Files.readString(file));
        try (var files = Files.list(tempDir.toPath())) {
            assertEquals(1, files.count());
        }
        assertTrue(PaletteConfigManager.isEditingAllowed());
    }

    @Test
    public void unchangedEditorRetriesFailedSaveUntilItSucceeds() throws IOException {
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        String original = """
            {"config_version":1,"groups":[[[{"id":"minecraft:stone"},{"id":"minecraft:granite"}]]]}
            """;
        Files.writeString(file, original);
        assertTrue(PaletteConfigManager.loadAllFromFile());
        var editor = new PaletteEditModel(ItemPalette.getGroupData(), new ItemStack(Items.STONE));
        assertEquals(PaletteEditModel.AddResult.ADDED, editor.add(0, new ItemStack(Items.DIORITE)));

        Files.delete(file);
        Files.createDirectory(file);
        Files.writeString(file.resolve("obstruction"), "keep");
        assertFalse(PaletteConfigManager.commitAndSave(editor));
        assertNotNull(ItemPalette.getCycleEntries(new ItemStack(Items.DIORITE), 0));
        var reopened = new PaletteEditModel(ItemPalette.getGroupData(), new ItemStack(Items.STONE));
        assertFalse(PaletteConfigManager.commitAndSave(reopened));
        assertEquals("keep", Files.readString(file.resolve("obstruction")));

        Files.delete(file.resolve("obstruction"));
        Files.delete(file);
        Files.writeString(file, original);
        assertTrue(PaletteConfigManager.commitAndSave(reopened));
        var saved = ItemGroupsConfigLoader.load(tempDir);
        assertTrue(saved.warnings().isEmpty());
        assertEquals(3, saved.groups().getFirst().getFirst().size());

        // After a successful retry, an untouched editor must not write again.
        Files.writeString(file, "external change");
        assertTrue(PaletteConfigManager.commitAndSave(
                new PaletteEditModel(ItemPalette.getGroupData(), new ItemStack(Items.STONE))));
        assertEquals("external change", Files.readString(file));
    }

    @Test
    public void successfulReloadClearsPendingSave() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        Files.delete(file);
        Files.createDirectory(file);
        Files.writeString(file.resolve("obstruction"), "keep");
        assertFalse(PaletteConfigManager.applyGroupDataAndSave());
        Files.delete(file.resolve("obstruction"));
        Files.delete(file);
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        Files.writeString(file, "external change");
        assertTrue(PaletteConfigManager.commitAndSave(
                new PaletteEditModel(ItemPalette.getGroupData(), new ItemStack(Items.STONE))));
        assertEquals("external change", Files.readString(file));
    }

    @Test
    public void failedReloadBlocksPendingSaveAndEditorCommit() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        Files.delete(file);
        Files.createDirectory(file);
        Files.writeString(file.resolve("obstruction"), "keep");
        assertFalse(PaletteConfigManager.applyGroupDataAndSave());
        Files.delete(file.resolve("obstruction"));
        Files.delete(file);
        Files.writeString(file, "broken json");
        var editor = new PaletteEditModel(ItemPalette.getGroupData(), new ItemStack(Items.STONE));
        assertEquals(PaletteEditModel.AddResult.ADDED, editor.add(0, new ItemStack(Items.GRANITE)));
        assertFalse(PaletteConfigManager.loadAllFromFile());
        assertFalse(PaletteConfigManager.commitAndSave(editor));
        assertNull(ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
        assertEquals("broken json", Files.readString(file));
    }

    @Test
    public void legacyTextConfigIsMigratedAndLeftInPlace() throws IOException {
        var legacy = new File(tempDir, ConfigMigrator.LEGACY_PRIMARY).toPath();
        Files.writeString(legacy, "minecraft:stone,minecraft:granite\nnot a valid id!,minecraft:dirt,minecraft:sand\n");

        assertTrue(PaletteConfigManager.loadAllFromFile());

        assertTrue(ItemGroupsConfigLoader.configExists(tempDir));
        assertTrue(Files.exists(legacy));
        assertNotNull(ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
        assertNotNull(ItemPalette.getCycleEntries(new ItemStack(Items.SAND), 0));
        // The invalid legacy entry is reported, but the migrated file itself is clean and editable.
        assertEquals(1, PaletteConfigManager.LOG_CONFIG_WARNINGS.size());
        assertTrue(PaletteConfigManager.isEditingAllowed());
    }

    @Test
    public void existingJsonConfigTakesPriorityOverLegacyFiles() throws IOException {
        Files.writeString(new File(tempDir, ConfigMigrator.LEGACY_PRIMARY).toPath(), "minecraft:stone,minecraft:granite\n");
        writeEmptyConfig();

        assertTrue(PaletteConfigManager.loadAllFromFile());

        assertNull(ItemPalette.getCycleEntries(new ItemStack(Items.STONE), 0));
    }

    @Test
    public void addCycleAndSaveRegistersAndPersistsCycle() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());

        assertTrue(PaletteConfigManager.addCycleAndSave(List.of(
                new ItemState(new ItemStack(Items.STONE)), new ItemState(new ItemStack(Items.GRANITE))), 1));

        assertTrue(ItemPalette.containsExactItem(new ItemStack(Items.GRANITE), 1));
        assertFalse(ItemPalette.containsExactItem(new ItemStack(Items.GRANITE), 0));
        assertEquals(1, ItemGroupsConfigLoader.load(tempDir).groups().get(1).size());
    }

    @Test
    public void saveIoFailureIsReportedWithoutBlockingEditing() throws IOException {
        writeEmptyConfig();
        assertTrue(PaletteConfigManager.loadAllFromFile());
        var file = new File(tempDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME).toPath();
        Files.delete(file);
        Files.createDirectory(file);
        Files.writeString(file.resolve("obstruction"), "keep");
        assertFalse(PaletteConfigManager.applyGroupDataAndSave());
        assertTrue(PaletteConfigManager.isEditingAllowed());
        assertEquals("keep", Files.readString(file.resolve("obstruction")));
    }
}
