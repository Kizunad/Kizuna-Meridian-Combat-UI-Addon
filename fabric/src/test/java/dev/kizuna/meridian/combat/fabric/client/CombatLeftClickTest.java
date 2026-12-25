package dev.kizuna.meridian.combat.fabric.client;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

/** 左键让位：条件成立才让，让的时候占用权还在。 */
public class CombatLeftClickTest {
    private boolean busy;
    private boolean revoked;

    @After
    public void clear() {
        CombatLeftClick.resetForTest();
    }

    @Test
    public void yieldingKeepsTheClaim() {
        var claim = CombatLeftClick.claim(new CombatLeftClick.Owner() {
            @Override
            public void tick(CombatLeftClick.Input input) { }

            @Override
            public void revoked() {
                revoked = true;
            }
        });
        assertFalse(CombatLeftClick.yielding());
        CombatLeftClick.yieldWhile(() -> false);
        CombatLeftClick.yieldWhile(() -> busy);
        assertFalse(CombatLeftClick.yielding());
        busy = true;
        assertTrue(CombatLeftClick.yielding());
        assertTrue(claim.active());
        assertFalse(revoked);
        busy = false;
        assertFalse(CombatLeftClick.yielding());
    }
}
