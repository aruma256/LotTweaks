package com.github.aruma256.lottweaks.client.palette;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import com.github.aruma256.lottweaks.LotTweaks;

public class PaletteConfigManager {

    private static final String DEFAULT_JSON_RESOURCE = "/assets/lottweaks/default-item-groups.json";

    private static File configDir = new File("config");
    // Only a complete, warning-free load permits overwriting the source config.
    private static boolean editingAllowed;
    private static boolean savePending;

    public static boolean isEditingAllowed() {
        return editingAllowed;
    }

    public static final List<String> LOG_CONFIG_WARNINGS = new ArrayList<>();

    // Visible for testing: redirect config I/O to a temporary directory
    static void setConfigDir(File dir) {
        configDir = dir;
        editingAllowed = false;
        savePending = false;
    }

    /**
     * Loads the palette from the config file, creating it first if needed (legacy
     * migration, then the bundled default). Entries that fail to load are skipped
     * with a warning and the rest stay usable, but editing is disabled so that a
     * later save cannot drop the skipped entries from the file.
     *
     * @return whether the config loaded without warnings
     */
    public static boolean loadAllFromFile() {
        LOG_CONFIG_WARNINGS.clear();

        if (ConfigMigrator.hasLegacyConfig(configDir) && !ItemGroupsConfigLoader.configExists(configDir)) {
            LotTweaks.LOGGER.info("Migrating legacy config files to new JSON format...");
            performMigration();
        }

        if (!ItemGroupsConfigLoader.configExists(configDir)) {
            LotTweaks.LOGGER.debug("Config file does not exist, copying default.");
            copyDefaultJsonFromResources();
        }

        ItemGroupsConfigLoader.LoadResult result = ItemGroupsConfigLoader.load(configDir);
        LOG_CONFIG_WARNINGS.addAll(result.warnings());
        for (String warning : result.warnings()) {
            LotTweaks.LOGGER.warn("Config: {}", warning);
        }
        ItemPalette.loadGroups(result.groups());
        editingAllowed = result.warnings().isEmpty();
        savePending = false;
        return editingAllowed;
    }

    private static void performMigration() {
        ConfigMigrator.MigrationResult migrationResult = ConfigMigrator.migrate(configDir);
        LOG_CONFIG_WARNINGS.addAll(migrationResult.getWarnings());
        // The legacy files are left in place as a backup.
        ItemGroupsConfigLoader.save(configDir, migrationResult.getGroups());
    }

    private static void copyDefaultJsonFromResources() {
        configDir.mkdirs();
        File targetFile = new File(configDir, ItemGroupsConfigLoader.CONFIG_FILE_NAME);

        try (InputStream is = PaletteConfigManager.class.getResourceAsStream(DEFAULT_JSON_RESOURCE)) {
            if (is == null) {
                LotTweaks.LOGGER.warn("Default JSON resource not found: {}. Creating empty config.", DEFAULT_JSON_RESOURCE);
                List<List<List<ItemState>>> defaultGroups = ItemGroupsConfigLoader.createDefaultGroups();
                ItemGroupsConfigLoader.save(configDir, defaultGroups);
                return;
            }
            Files.copy(is, targetFile.toPath());
        } catch (IOException e) {
            LotTweaks.LOGGER.error("Failed to copy default config from resources", e);
            List<List<List<ItemState>>> defaultGroups = ItemGroupsConfigLoader.createDefaultGroups();
            ItemGroupsConfigLoader.save(configDir, defaultGroups);
        }
    }

    public static boolean saveAllToFile() {
        if (!editingAllowed) {
            return false;
        }
        List<List<List<ItemState>>> groupData = ItemPalette.getGroupData();
        boolean saved = ItemGroupsConfigLoader.save(configDir, groupData);
        savePending = !saved;
        return saved;
    }

    /** Commit an editor session, retrying any previous failed save even without new edits. */
    public static boolean commitAndSave(PaletteEditModel model) {
        if (!editingAllowed) {
            return false;
        }
        if (model.commit()) {
            return applyGroupDataAndSave();
        }
        return !savePending || saveAllToFile();
    }

    /** Rebuild the palette caches from the (mutated) group data and persist it. */
    public static boolean applyGroupDataAndSave() {
        if (!editingAllowed) {
            return false;
        }
        ItemPalette.loadGroups(ItemPalette.getGroupData());
        return saveAllToFile();
    }

    /**
     * Append a new cycle to a group and persist it.
     *
     * @return whether the cycle was added and saved
     */
    public static boolean addCycleAndSave(List<ItemState> newCycle, int groupIndex) {
        if (!editingAllowed) {
            return false;
        }
        List<List<List<ItemState>>> groupData = ItemPalette.getGroupData();
        while (groupData.size() <= groupIndex) {
            groupData.add(new ArrayList<>());
        }
        groupData.get(groupIndex).add(newCycle);
        return applyGroupDataAndSave();
    }

}
