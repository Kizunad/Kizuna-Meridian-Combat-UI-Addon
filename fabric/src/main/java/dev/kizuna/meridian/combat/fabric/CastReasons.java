package dev.kizuna.meridian.combat.fabric;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** 施放、收势失败时宿主给的原因怎么显示在玩家的提示栏里。 */
public final class CastReasons {
    private CastReasons() {
    }

    public static Component message(String reason) {
        // 宿主给的是已登记的语言键就按键翻译，其余原样显示；不认具体是哪个宿主的键。
        if (Language.getInstance().has(reason)) {
            return Component.translatable(reason);
        }
        return Component.literal(reason);
    }
}
