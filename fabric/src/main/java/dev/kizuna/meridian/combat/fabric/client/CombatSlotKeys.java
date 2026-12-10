package dev.kizuna.meridian.combat.fabric.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 架势内数字键（1–9、0）施放前的拦截口：拦截者认领了这一键，战斗界面就不施放这一槽。
 * 另外每一次数字键按下（认领或没认领）都通报给观察者，附属据此打断自己正在跑的按键序列。所有调用都在客户端线程。
 */
public final class CombatSlotKeys {
    public enum Decision { TAKEN, PASS }

    public interface Interceptor {
        /** number 是 1–10；返回 TAKEN 表示由拦截者处理这次按键。 */
        Decision press(int number);
    }

    public interface Observer {
        /** 拦截之前通报，不论之后有没有拦截者认领。 */
        void pressed(int number);
    }

    private static final List<Interceptor> INTERCEPTORS = new ArrayList<>();
    private static final List<Observer> OBSERVERS = new ArrayList<>();

    private CombatSlotKeys() {
        // 只有静态登记入口。
    }

    public static AutoCloseable intercept(Interceptor interceptor) {
        // 登记顺序即询问顺序，第一个认领的生效。
        INTERCEPTORS.add(Objects.requireNonNull(interceptor));
        return () -> INTERCEPTORS.remove(interceptor);
    }

    public static AutoCloseable observe(Observer observer) {
        // 观察者只看不拦。
        OBSERVERS.add(Objects.requireNonNull(observer));
        return () -> OBSERVERS.remove(observer);
    }

    static Decision dispatch(int number) {
        // 先通报观察者再询问拦截者，拦截者自己的序列由它自己决定是否打断。
        List.copyOf(OBSERVERS).forEach(observer -> observer.pressed(number));
        for (var interceptor : List.copyOf(INTERCEPTORS)) {
            if (interceptor.press(number) == Decision.TAKEN) {
                return Decision.TAKEN;
            }
        }
        return Decision.PASS;
    }
}
