package dev.kizuna.meridian.combat.fabric.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 当前世界的本地分档键（多人 {@code server:<地址>}、单人 {@code world:<存档目录>}），和十槽同一个键。
 * 附属把自己的本地配置按同一个键分档，进世界、换服时收到通知。所有调用都在客户端线程。
 */
public final class CombatProfileAccess {
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static String current = "";

    private CombatProfileAccess() {
        // 只有静态入口。
    }

    public static Optional<String> current() {
        // 没连接世界时为空。
        if (current.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(current);
    }

    public static AutoCloseable subscribe(Runnable listener) {
        // 进世界和断线时各通知一次。
        LISTENERS.add(Objects.requireNonNull(listener));
        return () -> LISTENERS.remove(listener);
    }

    static void enter(String key) {
        // 进世界时由客户端入口发布。
        current = Objects.requireNonNull(key);
        List.copyOf(LISTENERS).forEach(Runnable::run);
    }

    static void leave() {
        // 断线时清空，附属不再写上一世界的分档。
        current = "";
        List.copyOf(LISTENERS).forEach(Runnable::run);
    }
}
