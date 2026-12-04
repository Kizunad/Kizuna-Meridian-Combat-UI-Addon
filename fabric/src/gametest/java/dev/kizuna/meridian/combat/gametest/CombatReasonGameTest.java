package dev.kizuna.meridian.combat.gametest;

import dev.kizuna.meridian.combat.fabric.CastReasons;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import static dev.kizuna.meridian.combat.gametest.CombatGameTestTicks.DEFAULT_TIMEOUT;

/** 失败原因的显示不认具体宿主：任何已登记的语言键都翻译，其余原样显示。 */
public final class CombatReasonGameTest {
    /** 本仓自己语言文件里的键：证明服务端语言表里有附属的键，人体守式的键在完整装配里同样会翻译。 */
    private static final String MOD_KEY = "key.meridian_combat.guard";
    private static final String VANILLA_KEY = "block.minecraft.stone";
    private static final String PLAIN = "体力不足，停止动员";

    @GameTest(maxTicks = DEFAULT_TIMEOUT)
    public void anyKnownLanguageKeyIsTranslatedAndOtherReasonsStayLiteral(GameTestHelper context) {
        // 附属自己登记的键要翻译（人体守式的键走同一条路）；原版的键也一样；普通句子不当成键。
        context.assertTrue(translated(MOD_KEY), "附属登记的语言键没有翻译");
        context.assertTrue(translated(VANILLA_KEY), "非人体宿主的语言键被当成了普通文字");
        var plain = CastReasons.message(PLAIN).getContents();
        context.assertTrue(plain instanceof PlainTextContents.LiteralContents literal && literal.text().equals(PLAIN),
                "普通原因没有原样显示");
        context.succeed();
    }

    private static boolean translated(String key) {
        return CastReasons.message(key).getContents() instanceof TranslatableContents contents
                && contents.getKey().equals(key);
    }
}
