package com.github.aruma256.lottweaks.client.palette;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.github.aruma256.lottweaks.MinecraftBootstrapExtension;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Checks the bundled default config against the item registry. A single warning
 * on load disables palette editing, so the default must stay valid on every
 * Minecraft update. Components are not checked here: they need a world's registries.
 */
@ExtendWith(MinecraftBootstrapExtension.class)
public class DefaultItemGroupsTest {

    private static JsonObject readDefault() throws IOException {
        try (InputStream is = DefaultItemGroupsTest.class.getResourceAsStream("/assets/lottweaks/default-item-groups.json")) {
            assertNotNull(is, "default-item-groups.json is missing from the resources");
            return JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    public void everyEntryIsARegisteredItemAndUniqueWithinItsGroup() throws IOException {
        JsonObject root = readDefault();
        assertEquals(1, root.get("config_version").getAsInt());
        JsonArray groups = root.getAsJsonArray("groups");
        assertEquals(2, groups.size());

        for (int g = 0; g < groups.size(); g++) {
            Set<String> seen = new HashSet<>();
            for (JsonElement cycleElement : groups.get(g).getAsJsonArray()) {
                JsonArray cycle = cycleElement.getAsJsonArray();
                assertTrue(cycle.size() >= 2, "cycle with fewer than 2 items in group " + g + ": " + cycle);
                for (JsonElement entryElement : cycle) {
                    JsonObject entry = entryElement.getAsJsonObject();
                    String id = entry.get("id").getAsString();
                    Identifier identifier = Identifier.tryParse(id);
                    assertNotNull(identifier, "invalid id: " + id);
                    assertTrue(BuiltInRegistries.ITEM.get(identifier).isPresent(), "unknown item: " + id);
                    String key = id + (entry.has("components") ? entry.get("components").getAsString() : "");
                    assertTrue(seen.add(key), "duplicate in group " + g + ": " + key);
                }
            }
        }
    }
}
