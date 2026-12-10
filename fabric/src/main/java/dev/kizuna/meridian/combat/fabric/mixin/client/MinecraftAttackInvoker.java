package dev.kizuna.meridian.combat.fabric.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 左键被附属占用时，附属决定不出功法后照原版左键攻击一次。 */
@Mixin(Minecraft.class)
public interface MinecraftAttackInvoker {
    @Invoker("startAttack")
    boolean combat$startAttack();
}
