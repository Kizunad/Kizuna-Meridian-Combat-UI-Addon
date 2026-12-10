package dev.kizuna.meridian.combat.fabric.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * 十槽 HUD 给附属留的两块地方：一是某个槽被附属接管时（例如数字键绑了连招）由附属画槽里的内容；
 * 二是槽条上方、僵直提示再往上的一行状态文字。两块都只在架势内画，遵守 F1 隐藏和开界面隐藏。所有调用都在客户端线程。
 */
public final class CombatHudAddons {
    /** 槽里的内容：x、y 是槽框左上角，size 是槽框边长；返回 false 表示这一槽不归它管。 */
    public interface SlotOverlay {
        boolean covers(int number);

        void draw(GuiGraphicsExtractor context, int number, int x, int y, int size);
    }

    /** 状态行的一段文字；没有要说的返回空。多段按登记顺序用间隔连起来。 */
    public interface StatusLine {
        Optional<Component> text();
    }

    private static final List<SlotOverlay> OVERLAYS = new ArrayList<>();
    private static final List<StatusLine> LINES = new ArrayList<>();

    private CombatHudAddons() {
        // 只有静态登记入口。
    }

    public static AutoCloseable slotOverlay(SlotOverlay overlay) {
        // 先登记的先问，第一个认领的画这一槽。
        OVERLAYS.add(Objects.requireNonNull(overlay));
        return () -> OVERLAYS.remove(overlay);
    }

    public static AutoCloseable statusLine(StatusLine line) {
        // 状态行只有一行，附属各给一段短文字。
        LINES.add(Objects.requireNonNull(line));
        return () -> LINES.remove(line);
    }

    static Optional<SlotOverlay> overlay(int number) {
        // HUD 逐槽询问；没人认领时照常画功法图标。
        return OVERLAYS.stream().filter(overlay -> overlay.covers(number)).findFirst();
    }

    static List<Component> statusTexts() {
        // 只收有内容的段。
        return LINES.stream().map(StatusLine::text).flatMap(Optional::stream).toList();
    }
}
