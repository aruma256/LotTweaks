package com.github.aruma256.lottweaks.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.github.aruma256.lottweaks.MinecraftBootstrapExtension;

@ExtendWith(MinecraftBootstrapExtension.class)
public class LotTweaksClientTest {

    @AfterEach
    public void tearDown() {
        LotTweaksClient.onConnectionInit();
    }

    @Test
    public void versionsCompareNumericallyPerPart() {
        assertTrue(LotTweaksClient.compareVersions("2.10.0", "2.3.0") > 0);
        assertTrue(LotTweaksClient.compareVersions("2.2.1", "2.3.0") < 0);
        assertEquals(0, LotTweaksClient.compareVersions("2.3", "2.3.0"));
        assertTrue(LotTweaksClient.compareVersions("0", "2.2.1") < 0);
    }

    @Test
    public void serverVersionIsUnknownUntilHandshakeAndResetOnNewConnection() {
        assertFalse(LotTweaksClient.requireServerVersion("2.2.1"));

        LotTweaksClient.onHandshake("2.5.0");
        assertTrue(LotTweaksClient.requireServerVersion("2.3.0"));
        assertFalse(LotTweaksClient.requireServerVersion("2.6.0"));

        LotTweaksClient.onConnectionInit();
        assertFalse(LotTweaksClient.requireServerVersion("2.2.1"));
    }
}
