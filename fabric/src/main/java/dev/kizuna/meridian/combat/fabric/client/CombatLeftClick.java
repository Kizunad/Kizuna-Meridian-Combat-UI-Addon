package dev.kizuna.meridian.combat.fabric.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * 架势内左键的占用登记：附属（连招开关、自动攻击）占用左键后，架势内、没开界面时左键不再走原版攻击和挖方块，
 * 改由占用者每 tick 读到点击次数和按住状态。同一时刻只有一个占用者，后来者生效，前一个收到 {@link Owner#revoked()}。
 * 所有调用都在客户端线程。
 */
public final class CombatLeftClick {
    /** 架势外、开着界面或死亡断线时为 INACTIVE：占用者应停下正在跑的序列，左键归原版。 */
    public enum Scope { ACTIVE, INACTIVE }

    /** 一个 tick 的左键读数：本 tick 新按下几次、此刻是否还按着。 */
    public record Input(Scope scope, int clicks, Held held) { }

    public enum Held { DOWN, UP }

    /** 占用者。tick 每个客户端 tick 都调一次，不论左键有没有动。 */
    public interface Owner {
        void tick(Input input);

        /** 被后来者顶掉或自己以外的原因释放；占用者应关掉自己的开关并提示玩家。 */
        void revoked();
    }

    /** 占用凭据；close 只释放自己这一次占用，已被顶掉时什么也不做。 */
    public interface Claim extends AutoCloseable {
        boolean active();

        @Override
        void close();
    }

    private static final List<BooleanSupplier> YIELDS = new ArrayList<>();
    private static Owner owner;

    private CombatLeftClick() {
        // 只有静态登记入口。
    }

    public static Claim claim(Owner next) {
        // 后来者生效：先通知前一个占用者再换上新的，前一个在回调里释放也不会误放新的。
        Objects.requireNonNull(next);
        Owner previous = owner;
        owner = next;
        if (previous != null && previous != next) {
            previous.revoked();
        }
        return new Claim() {
            @Override
            public boolean active() {
                return owner == next;
            }

            @Override
            public void close() {
                // 只释放自己；已经被顶掉的凭据不动现在的占用者。
                if (owner == next) {
                    owner = null;
                }
            }
        };
    }

    public static boolean claimed() {
        // 有占用者时架势内左键不走原版。
        return owner != null;
    }

    /**
     * 登记一个暂时让位的条件，初始化时登记一次、不撤销。条件成立的 tick 里左键留在原版按键上不取走，占用者只读到没点也没按，
     * 占用权不变、不会收到 {@link Owner#revoked()}；条件不成立后照旧。给手里拿着自己要用左键的东西时用。
     */
    public static void yieldWhile(BooleanSupplier condition) {
        YIELDS.add(Objects.requireNonNull(condition));
    }

    static boolean yielding() {
        // 任何一个条件成立就让。
        return YIELDS.stream().anyMatch(BooleanSupplier::getAsBoolean);
    }

    public static void vanillaAttack() {
        // 占用者决定不出功法时，照原版左键攻击一次：准星上有实体就打，没有就对空挥手。
        CombatClient.vanillaAttack();
    }

    static void dispatch(Input input) {
        // 由客户端 tick 调用，读数已经从原版按键上取走。
        Owner current = owner;
        if (current != null) {
            current.tick(input);
        }
    }

    static void resetForTest() {
        // 测试之间清掉残留占用和让位条件。
        owner = null;
        YIELDS.clear();
    }
}
