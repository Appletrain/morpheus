package org.agmas.morpheus.logic;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaltzMusicTest {
    @Test
    void sendOnlyTransitionsForExistingAndLateListeners() {
        var audience = new WaltzHandler.MusicAudience();
        UUID first = UUID.randomUUID();
        UUID late = UUID.randomUUID();
        assertFalse(audience.update(first, false));
        assertTrue(audience.update(first, true));
        assertFalse(audience.update(first, true));
        assertTrue(audience.update(late, true));
        // 第一位施放者结束，但还有另一位在线。
        assertFalse(audience.update(first, true));
        assertFalse(audience.update(late, true));
        // 最后一位离线时两人都应收到一次关闭。
        assertTrue(audience.update(first, false));
        assertTrue(audience.update(late, false));
        assertFalse(audience.update(late, false));
        assertTrue(audience.update(late, true));
    }
}
