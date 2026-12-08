package dev.kizuna.meridian.combat.fabric.client;

import static org.junit.Assert.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** 走查 D5：原版快捷操作键只在首次启动、仍是缺省 G 时解绑一次；玩家改过的、以后再绑回 G 的都不动。 */
public class QuickActionsDefaultTest {
    private static final class Key implements QuickActionsDefault.Binding {
        boolean isDefault;
        int unbinds;

        Key(boolean isDefault) {
            this.isDefault = isDefault;
        }

        @Override
        public boolean isDefault() {
            return isDefault;
        }

        @Override
        public void unbind() {
            unbinds++;
            isDefault = false;
        }
    }

    @Test
    public void firstStartUnbindsTheVanillaDefaultOnceAndSaves() throws Exception {
        Path marker = Files.createTempDirectory("quick").resolve(QuickActionsDefault.MARKER);
        var key = new Key(true);
        var saves = new AtomicInteger();
        assertTrue(QuickActionsDefault.apply(key, marker, saves::incrementAndGet));
        assertEquals(1, key.unbinds);
        assertEquals(1, saves.get());
        assertTrue("没写标记", Files.exists(marker));
        // 玩家之后自己绑回 G：再启动不再动。
        key.isDefault = true;
        assertFalse(QuickActionsDefault.apply(key, marker, saves::incrementAndGet));
        assertEquals(1, key.unbinds);
        assertEquals(1, saves.get());
    }

    @Test
    public void aKeyThePlayerAlreadyChangedIsLeftAloneButStillMarked() throws Exception {
        Path marker = Files.createTempDirectory("quick").resolve(QuickActionsDefault.MARKER);
        var key = new Key(false);
        var saves = new AtomicInteger();
        assertFalse(QuickActionsDefault.apply(key, marker, saves::incrementAndGet));
        assertEquals(0, key.unbinds);
        assertEquals("没改就不该存选项", 0, saves.get());
        assertTrue(Files.exists(marker));
    }
}
