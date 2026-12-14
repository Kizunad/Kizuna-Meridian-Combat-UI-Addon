package dev.kizuna.meridian.combat.core;

import java.util.List;

/** 与原版快捷栏共用整数中心线；纹理和文字均不做分数缩放。 */
public final class CombatHudLayout {
    public static final int SLOT_SIZE = 22;
    public static final int SLOT_PITCH = 20;
    public static final int ICON_SIZE = 16;
    public static final int ICON_INSET = 3;
    public static final int LABEL_Y = 24;
    public static final int WIDTH = (CombatIds.SLOT_COUNT - 1) * SLOT_PITCH + SLOT_SIZE;
    /** 僵直提示写在槽条上边缘之上的这一行；它和槽条之间留给施放条。 */
    public static final int STAGGER_Y = -15;
    /** 附属状态行写在僵直提示再往上的一行。 */
    public static final int ADDON_LINE_Y = -25;
    /** 原版动作栏消息的中线离屏幕底边的距离。 */
    public static final int VANILLA_MESSAGE_OFFSET = 68;
    /** 动作栏一行连底衬在中线之下占的高度：文字从中线上 4 像素起笔、行高 9，底衬再多 2 像素。 */
    private static final int MESSAGE_BELOW_CENTER = 7;
    /** 原版换手持物品时物品名文字顶边离屏幕底边的距离（会挨打时）；在动作栏消息下面一行。 */
    public static final int VANILLA_ITEM_NAME_OFFSET = 59;
    /** 不会挨打（创造、旁观）时原版把物品名往下挪这么多。 */
    public static final int CREATIVE_ITEM_NAME_DROP = 14;
    /** 物品名一行连底衬在文字顶边之下占的高度：行高 9，底衬再多 2 像素。 */
    private static final int ITEM_NAME_HEIGHT = 11;
    private static final int MESSAGE_GAP = 1;
    private static final int HALF = 2;

    private CombatHudLayout() {
        // 纯布局工具不保存窗口或键位状态。
    }

    public static int left(int screenWidth) {
        // 与原版 screenWidth / 2 的取整一致，奇数宽度也不会半像素偏移。
        return screenWidth / HALF - WIDTH / HALF;
    }

    public static String keyLabel(int number, List<String> hotbarKeys, String tenthKey) {
        // 前九槽复用原版键位，第十槽使用独立绑定，调用方每帧读取当前显示名。
        int index = CombatIds.slotIndex(number);
        if (hotbarKeys.size() != CombatIds.SLOT_COUNT - 1) {
            throw new IllegalArgumentException("原版快捷栏必须有九个键位");
        }
        if (number == CombatIds.SLOT_COUNT) {
            return tenthKey;
        }
        return hotbarKeys.get(index);
    }

    public static int occupiedTop(int barTopOffset, boolean staggerRowShown, boolean addonLineShown) {
        // 槽条之上此刻真有东西画着的最高处（离屏幕底边的距离）：附属状态行、僵直提示和施放条那一行、槽框本身。
        // 僵直提示那一行只在施放或僵直时才画，空着的时候不占，原版那两行字可以贴着槽条放、离准星远些。
        if (addonLineShown) {
            return barTopOffset - ADDON_LINE_Y;
        }
        if (staggerRowShown) {
            return barTopOffset - STAGGER_Y;
        }
        return barTopOffset;
    }

    public static int textLift(int occupiedTopOffset, int itemNameOffset) {
        // 架势中原版快捷栏上方那两行字（下面物品名、上面动作栏消息）按原版相对位置一起抬同样多：
        // 抬到下面那行物品名连底衬整行在槽条之上有东西的最高处之上、留一像素；
        // 只抬动作栏消息会让它落到物品名那一行上，两行叠画。原版位置本就在上方时不动。
        int nameLift = occupiedTopOffset + MESSAGE_GAP + ITEM_NAME_HEIGHT - itemNameOffset;
        int messageLift = occupiedTopOffset + MESSAGE_BELOW_CENTER + MESSAGE_GAP - VANILLA_MESSAGE_OFFSET;
        return Math.max(0, Math.max(nameLift, messageLift));
    }

    public static int cooldownTop(double fraction) {
        // 遮罩底边固定，剩余量减少时上边缘向下收起。
        return ICON_INSET + ICON_SIZE - (int) Math.ceil(ICON_SIZE * fraction);
    }
}
