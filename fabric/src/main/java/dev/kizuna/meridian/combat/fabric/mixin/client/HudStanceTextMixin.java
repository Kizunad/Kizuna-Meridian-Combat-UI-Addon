package dev.kizuna.meridian.combat.fabric.mixin.client;

import dev.kizuna.meridian.combat.fabric.client.CombatClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 架势中原版动作栏消息和手持物品名两行的落点；在原版方法里直接定位，叠在别的模组的整条挪动之后。 */
@Mixin(Hud.class)
abstract class HudStanceTextMixin {
    @Inject(method = "extractOverlayMessage", at = @At("HEAD"))
    private void combat$overlayBegin(GuiGraphicsExtractor context, DeltaTracker delta, CallbackInfo callback) {
        // 动作栏消息开画前定好位置。
        CombatClient.beginStanceText(context);
    }

    @Inject(method = "extractOverlayMessage", at = @At("RETURN"))
    private void combat$overlayEnd(GuiGraphicsExtractor context, DeltaTracker delta, CallbackInfo callback) {
        // 每个返回点都撤掉开画前压的那一层。
        CombatClient.endStanceText(context);
    }

    @Inject(method = "extractSelectedItemName", at = @At("HEAD"))
    private void combat$itemNameBegin(GuiGraphicsExtractor context, CallbackInfo callback) {
        // 手持物品名开画前定好位置，与动作栏消息抬同样多。
        CombatClient.beginStanceText(context);
    }

    @Inject(method = "extractSelectedItemName", at = @At("RETURN"))
    private void combat$itemNameEnd(GuiGraphicsExtractor context, CallbackInfo callback) {
        // 每个返回点都撤掉开画前压的那一层。
        CombatClient.endStanceText(context);
    }
}
