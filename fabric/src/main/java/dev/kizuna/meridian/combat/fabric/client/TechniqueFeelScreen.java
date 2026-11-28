package dev.kizuna.meridian.combat.fabric.client;

import dev.kizuna.meridian.technique.fabric.client.TechniqueFeelSettings;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 独立客户端设置入口；配置写回功法库的同一份 TOML。 */
final class TechniqueFeelScreen extends Screen {
    private static final int WIDTH = 260;
    private static final int ROW_HEIGHT = 24;
    private static final int BUTTON_WIDTH = 240;
    private final Screen parent;
    private TechniqueFeelSettings draft;

    TechniqueFeelScreen(Screen parent) {
        super(Component.literal("功法手感"));
        this.parent = parent;
        draft = TechniqueFeelSettings.load();
    }

    @Override
    protected void init() {
        // 原版设置屏幕同样采用平实的逐项开关，保存时一次性写入配置。
        int left = (width - WIDTH) / 2;
        int top = (height - ROW_HEIGHT * 6) / 2;
        addToggle(left, top, "命中震动", Option.SHAKE);
        addToggle(left, top + ROW_HEIGHT, "视角冲击", Option.VIEW_PUNCH);
        addToggle(left, top + ROW_HEIGHT * 2, "破架慢动作", Option.SLOW_MOTION);
        addToggle(left, top + ROW_HEIGHT * 3, "命中闪光", Option.FLASH);
        addRenderableWidget(Button.builder(Component.literal("保存"), button -> save())
                .bounds(left, top + ROW_HEIGHT * 4, BUTTON_WIDTH, 20).build());
        addRenderableWidget(Button.builder(Component.literal("取消"), button -> onClose())
                .bounds(left, top + ROW_HEIGHT * 5, BUTTON_WIDTH, 20).build());
    }

    private void addToggle(int left, int top, String title, Option option) {
        addRenderableWidget(Button.builder(Component.literal(label(title, option)), button -> {
            toggle(option);
            button.setMessage(Component.literal(label(title, option)));
        }).bounds(left, top, BUTTON_WIDTH, 20).build());
    }

    private void toggle(Option option) {
        // 每次只翻转一个具名开关，其他字段沿用草稿。
        draft = switch (option) {
            case SHAKE -> settings(!draft.cameraShake(), draft.viewPunch(), draft.slowMotion(), draft.flash());
            case VIEW_PUNCH -> settings(draft.cameraShake(), !draft.viewPunch(), draft.slowMotion(), draft.flash());
            case SLOW_MOTION -> settings(draft.cameraShake(), draft.viewPunch(), !draft.slowMotion(), draft.flash());
            case FLASH -> settings(draft.cameraShake(), draft.viewPunch(), draft.slowMotion(), !draft.flash());
        };
    }

    private TechniqueFeelSettings settings(boolean shake, boolean punch, boolean slow, boolean flash) {
        return new TechniqueFeelSettings(draft.hitParticles(), draft.blood(), shake, punch, slow, flash);
    }

    private String label(String title, Option option) {
        return title + "：" + (enabled(option) ? "开" : "关");
    }

    private boolean enabled(Option option) {
        return switch (option) {
            case SHAKE -> draft.cameraShake();
            case VIEW_PUNCH -> draft.viewPunch();
            case SLOW_MOTION -> draft.slowMotion();
            case FLASH -> draft.flash();
        };
    }

    private void save() {
        // 保存失败保持当前页面，避免把错误吞成关闭动作。
        TechniqueFeelSettings.save(draft);
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = (width - font.width(title)) / 2;
        graphics.text(font, title, left, 20, 0xFFFFFF);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private enum Option { SHAKE, VIEW_PUNCH, SLOW_MOTION, FLASH }
}
