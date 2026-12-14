package dev.kizuna.meridian.combat.core;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public final class CombatHudLayoutTest {
    private static final int FULL_HD_WIDTH = 1920;
    private static final int HALF = 2;
    private static final int VANILLA_WIDTH = 182;
    private static final int OVERHANG = 10;
    private static final int MIN_GUI_SCALE = 1;
    private static final int MAX_GUI_SCALE = 4;
    private static final double HALF_COOLDOWN = 0.5;
    private static final int HALF_ICON = 8;
    private static final int SURVIVAL_BAR_TOP = 86;
    private static final int CREATIVE_BAR_TOP = 61;
    private static final int LOW_BAR_TOP = 40;
    private static final int MESSAGE_BELOW_CENTER = 7;
    private static final int ITEM_NAME_HEIGHT = 11;

    @Test
    public void integerScalesKeepVanillaCenterAndFixedOverhang() {
        // 偶数与奇数窗口都和原版整数中心对齐，缩放不改变逻辑像素间距。
        for (int scale = MIN_GUI_SCALE; scale <= MAX_GUI_SCALE; scale++) {
            int width = FULL_HD_WIDTH / scale;
            assertCentered(width);
            assertCentered(width + 1);
        }
    }

    @Test
    public void labelsUseRemappedHotbarAndIndependentTenthKey() {
        // 改键、鼠标键和未绑定显示名都原样使用，不从槽号推断标签。
        var keys = List.of("Q", "Mouse 4", "未绑定", "4", "5", "6", "7", "8", "9");
        assertEquals("Q", CombatHudLayout.keyLabel(1, keys, "Z"));
        assertEquals("Mouse 4", CombatHudLayout.keyLabel(2, keys, "Z"));
        assertEquals("未绑定", CombatHudLayout.keyLabel(3, keys, "Z"));
        assertEquals("Z", CombatHudLayout.keyLabel(CombatIds.SLOT_COUNT, keys, "Z"));
        assertThrows(IllegalArgumentException.class, () -> CombatHudLayout.keyLabel(0, keys, "Z"));
    }

    @Test
    public void cooldownShrinksDownwardToFixedBottom() {
        // 满冷却覆盖全图，半冷却只盖下半部，到期后覆盖高度为零。
        assertEquals(CombatHudLayout.ICON_INSET, CombatHudLayout.cooldownTop(1));
        assertEquals(CombatHudLayout.ICON_INSET + HALF_ICON, CombatHudLayout.cooldownTop(HALF_COOLDOWN));
        assertEquals(CombatHudLayout.ICON_INSET + CombatHudLayout.ICON_SIZE, CombatHudLayout.cooldownTop(0));
    }

    @Test
    public void occupiedTopSkipsEmptyStaggerRow() {
        // 僵直提示那一行空着时不占；亮着时让出那一行；有附属状态行时再让出一行。
        assertEquals(SURVIVAL_BAR_TOP, CombatHudLayout.occupiedTop(SURVIVAL_BAR_TOP, false, false));
        assertEquals(SURVIVAL_BAR_TOP - CombatHudLayout.STAGGER_Y,
                CombatHudLayout.occupiedTop(SURVIVAL_BAR_TOP, true, false));
        assertEquals(SURVIVAL_BAR_TOP - CombatHudLayout.ADDON_LINE_Y,
                CombatHudLayout.occupiedTop(SURVIVAL_BAR_TOP, false, true));
        assertEquals(SURVIVAL_BAR_TOP - CombatHudLayout.ADDON_LINE_Y,
                CombatHudLayout.occupiedTop(SURVIVAL_BAR_TOP, true, true));
    }

    @Test
    public void itemNameAndActionBarSitJustAboveWhatIsDrawn() {
        // 生存、创造两档，僵直行空着和亮着：两行抬同样多，物品名连底衬整行紧贴在有东西的最高处之上（留一两像素），
        // 动作栏消息连底衬整行在物品名之上，两行不叠。
        int[][] cases = {
            {SURVIVAL_BAR_TOP, CombatHudLayout.VANILLA_ITEM_NAME_OFFSET},
            {CREATIVE_BAR_TOP, CombatHudLayout.VANILLA_ITEM_NAME_OFFSET - CombatHudLayout.CREATIVE_ITEM_NAME_DROP},
        };
        for (int[] each : cases) {
            for (boolean staggerRow : new boolean[] {false, true}) {
                int occupied = CombatHudLayout.occupiedTop(each[0], staggerRow, false);
                int lift = CombatHudLayout.textLift(occupied, each[1]);
                int nameTop = each[1] + lift;
                int nameBottom = nameTop - ITEM_NAME_HEIGHT;
                int messageBottom = CombatHudLayout.VANILLA_MESSAGE_OFFSET + lift - MESSAGE_BELOW_CENTER;
                String label = each[0] + (staggerRow ? " 僵直行亮" : " 僵直行空");
                assertTrue("物品名压住了槽条上的东西：" + label, nameBottom > occupied);
                assertTrue("物品名抬得过高：" + label, nameBottom - occupied <= HALF);
                assertTrue("动作栏消息和物品名叠在一起：" + label, messageBottom >= nameTop);
            }
        }
        assertEquals(0, CombatHudLayout.textLift(LOW_BAR_TOP - CombatHudLayout.ICON_SIZE,
                CombatHudLayout.VANILLA_ITEM_NAME_OFFSET));
    }

    private static void assertCentered(int width) {
        // 十槽比原版九槽左右各宽十像素，避免对齐时引入半像素。
        int vanillaLeft = width / HALF - VANILLA_WIDTH / HALF;
        assertEquals(vanillaLeft - OVERHANG, CombatHudLayout.left(width));
        assertEquals(VANILLA_WIDTH + OVERHANG * HALF, CombatHudLayout.WIDTH);
    }
}
