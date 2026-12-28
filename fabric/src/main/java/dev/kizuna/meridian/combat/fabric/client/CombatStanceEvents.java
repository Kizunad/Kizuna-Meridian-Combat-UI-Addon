package dev.kizuna.meridian.combat.fabric.client;

import dev.kizuna.meridian.combat.core.CombatInput;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

/** 仅客户端的架势变化钩子；架势动作经玩家动画库的通道报给服务器，好让别人也看见。 */
public final class CombatStanceEvents {
    public static final Event<Changed> CHANGED = EventFactory.createArrayBacked(Changed.class,
            listeners -> state -> {
                for (Changed listener : listeners) {
                    listener.onChanged(state);
                }
            });

    private CombatStanceEvents() {
        // 只发布输入模式；动作由 CombatClient 转交玩家动画库。
    }

    @FunctionalInterface
    public interface Changed {
        void onChanged(CombatInput.State state);
    }
}
