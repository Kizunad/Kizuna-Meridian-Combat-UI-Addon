package dev.kizuna.meridian.combat.fabric.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * 原版「快捷操作」键（{@code key.quickActions}）缺省是 G，和守式同键（走查 D5，用户 12-04 定：守式留 G，原版这一键缺省不绑）。
 * 做法：客户端启动完成后看一次标记文件 {@code config/meridian_combat/quick_actions_unbound}；没有标记、而且这一键还是原版缺省时，
 * 改成不绑定并保存选项；有没有改都写下标记。之后玩家自己再绑回 G 或别的键，都不再动。不改原版的键位类，不碰别的键。
 */
final class QuickActionsDefault {
    static final String MARKER = "meridian_combat/quick_actions_unbound";

    /** 只要这两件事，便于不开客户端测试。 */
    interface Binding {
        boolean isDefault();

        void unbind();
    }

    private QuickActionsDefault() {
        // 只有静态入口。
    }

    /** 客户端启动完成时调一次。 */
    static void apply(Minecraft client) {
        var key = client.options.keyQuickActions;
        apply(new Binding() {
            @Override
            public boolean isDefault() {
                return key.isDefault();
            }

            @Override
            public void unbind() {
                key.setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
            }
        }, net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve(MARKER), client.options::save);
    }

    /** 返回这次有没有解绑。 */
    static boolean apply(Binding key, Path marker, Runnable save) {
        if (Files.exists(marker)) {
            return false;
        }
        boolean unbound = false;
        if (key.isDefault()) {
            key.unbind();
            save.run();
            unbound = true;
        }
        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "原版快捷操作键的缺省已处理过一次；删掉本文件，下次启动会再看一次（只在它仍是原版缺省 G 时解绑）。\n");
        } catch (IOException failed) {
            throw new UncheckedIOException("写不下快捷操作键的标记：" + marker, failed);
        }
        return unbound;
    }
}
