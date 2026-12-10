package dev.kizuna.meridian.combat.fabric.client;

import dev.kizuna.meridian.combat.core.CombatCast;
import dev.kizuna.meridian.combat.core.CombatDirection;
import dev.kizuna.meridian.combat.core.PressTickets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 附属替玩家按一式：和数字键走同一条发包路径（移动方向、运功序号、未学提示都一样），服务端照常裁定。
 * 每次发出的按键有一张票，起手、被拒或超时都会通报给监听者；连招靠它决定什么时候发下一式。所有调用都在客户端线程。
 */
public final class CombatPresses {
    /** 发出去了：ticket 大于 0；没发出去（没连接、没学会、守式）：ticket 为 0，reason 说明原因。 */
    public record Press(long ticket, String reason) {
        public boolean sent() {
            return ticket > 0;
        }
    }

    private static final List<Consumer<PressTickets.Result>> LISTENERS = new ArrayList<>();

    private CombatPresses() {
        // 只有静态入口。
    }

    public static Press press(String techniqueId) {
        // 与数字键共用已学校验和发包；没发出去时不登记票。
        return Objects.requireNonNull(CombatClient.instance(), "Combat 客户端尚未初始化").pressTechnique(techniqueId);
    }

    public static boolean busy(String techniqueId) {
        // 现在按这一式会不会被「正在运功」挡住：没到收招段、它的承接窗口也没开。只读显示副本。
        CombatCast cast = CombatCasts.current(0);
        return cast.busy(techniqueId);
    }

    public static boolean occupied() {
        // 正在放的一式还没到收招段：这时按任何不在它承接表里的式都会被挡住。只读显示副本。
        return CombatCasts.current(0).busy("");
    }

    public static CombatDirection direction() {
        // 此刻按数字键施放会带的移动方向（第一人称按移动键合成、越肩取人物正前方、没有输入为零）。
        return Objects.requireNonNull(CombatClient.instance(), "Combat 客户端尚未初始化").castDirection();
    }

    public static AutoCloseable listen(Consumer<PressTickets.Result> listener) {
        // 附属在初始化时登记；返回的句柄可在不再需要时移除。
        LISTENERS.add(Objects.requireNonNull(listener));
        return () -> LISTENERS.remove(listener);
    }

    static void publish(List<PressTickets.Result> results) {
        // 按结票顺序通报；监听者里再发新按键也安全。
        for (var result : results) {
            List.copyOf(LISTENERS).forEach(listener -> listener.accept(result));
        }
    }
}
