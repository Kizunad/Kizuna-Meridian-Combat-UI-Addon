package dev.kizuna.meridian.combat.fabric.client;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * 附属请求人物转向一个实体，用架势设置里同一个转身速度：越肩和第一人称都转，玩家自己锁定的目标仍然优先，
 * 对准了或者过了一秒就交还鼠标。只改本地人物朝向，原版移动包照常同步，不新增协议。所有调用都在客户端线程。
 */
public final class CombatAim {
    private CombatAim() {
        // 只有静态入口。
    }

    public static void face(Entity entity) {
        // 架势外不转；转向随退出架势、死亡、断线一起清掉。
        var owner = CombatClient.instance();
        if (owner == null || Minecraft.getInstance().player == null) {
            return;
        }
        owner.views().aim(entity, System.nanoTime());
    }

    public static Optional<Entity> locked() {
        // 玩家自己锁定的目标（越肩下的目标锁）；没有时为空。
        var owner = CombatClient.instance();
        if (owner == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(owner.views().lockedTarget());
    }
}
