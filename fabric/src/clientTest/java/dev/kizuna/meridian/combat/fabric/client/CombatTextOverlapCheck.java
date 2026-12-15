package dev.kizuna.meridian.combat.fabric.client;

import dev.kizuna.meridian.combat.core.CombatHudLayout;
import dev.kizuna.meridian.combat.core.CombatIds;
import dev.kizuna.meridian.combat.core.CombatInput;
import dev.kizuna.meridian.technique.fabric.client.TechniqueStaggerClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 快捷栏上方原版那两行字：换手持物品时浮出的物品名，和动作栏提示（如「已设置第 1 槽」）。
 * 在 854×480（原版默认窗口）和 1280×720 下，生存架势外、生存架势中、创造架势中、生存架势中自己僵直着
 * 各让两行同时出现，从这一帧真正交给渲染的文字里找出两行的包围盒，断言不相交、不出屏幕，并各拍一张。
 * 空闲时（没施放、没僵直）还要不压准星；架势中空闲时紧贴槽条（物品名底边到槽框顶 0–4 GUI 像素、不压槽框）。
 * 僵直着时那一行亮着，两行让出它再往上抬：只断言不压僵直字那一行和槽框，挨着准星可以接受。
 */
final class CombatTextOverlapCheck {
    private static final int[][] SIZES = {{854, 480}, {1280, 720}};
    private static final String MESSAGE = "已设置第 1 槽";
    private static final int SETTLE_FRAMES = 12;
    /** 换一次窗口尺寸最多等 10 秒（200 tick）。 */
    private static final int RESIZE_TIMEOUT_TICKS = 200;
    private static final int HIGHLIGHT_TICKS = 40;
    /** 每种窗口依次量的四组：{创造, 架势中, 自己僵直着}。 */
    private static final boolean[][] MODES = {
        {false, false, false}, {false, true, false}, {true, true, false}, {false, true, true},
    };
    /** 测试里让自己僵直这么久，量完就清掉。 */
    private static final long STAGGER_NANOS = 60_000_000_000L;
    /** 准星矩形：屏幕中心上下左右各这么多 GUI 像素。 */
    private static final int CROSSHAIR_HALF = 8;
    /** 架势中物品名底边离槽条顶最多这么多 GUI 像素。 */
    private static final int MAX_BAR_GAP = 4;
    /** 架势中连续这么多帧看不到槽条就算失败。 */
    private static final int BAR_TIMEOUT_FRAMES = 200;

    private final Minecraft client;
    private final CombatInput stance;
    private final Path screens;
    private final Consumer<Path> shoot;
    private final List<String> results = new ArrayList<>();
    private final int originalWidth;
    private final int originalHeight;
    private int caseIndex;
    private int frames;
    private int resizeTick = -1;
    private boolean measured;
    private boolean restoring;
    private boolean modeRequested;
    /** 本组架势已经对上过；之后又得自己切，就是测试中途被别处退掉了架势。 */
    private boolean stanceReached;
    private int barMissing;
    /** 量出了问题：下一帧先把出问题的画面拍下来，写完盘再报。 */
    private RuntimeException failed;
    private Path failedShot;
    private int failedWait;

    CombatTextOverlapCheck(Minecraft client, CombatInput stance, Path screens, Consumer<Path> shoot) {
        // 记下进来时的窗口尺寸，量完还原，后面的截图仍按原来的窗口拍。
        this.client = client;
        this.stance = stance;
        this.screens = screens;
        this.shoot = shoot;
        this.originalWidth = client.getWindow().getWidth();
        this.originalHeight = client.getWindow().getHeight();
    }

    List<String> results() {
        // 每组一行：尺寸、架势、两行的包围盒。
        return results;
    }

    boolean tick(GuiGraphicsExtractor context, int ticks) throws ReflectiveOperationException {
        // 一组一组来：换窗口、切架势、两行字都亮着等几帧、量、下一帧拍；全部量完还原窗口和架势。
        if (failed != null) {
            return reportFailure();
        }
        if (restoring) {
            staggered(false);
            return resized(originalWidth, originalHeight, ticks) && stanceIs(false) && creativeIs(false);
        }
        int[] size = SIZES[caseIndex / MODES.length];
        boolean creative = MODES[caseIndex % MODES.length][0];
        boolean inStance = MODES[caseIndex % MODES.length][1];
        boolean stagger = MODES[caseIndex % MODES.length][2];
        staggered(stagger);
        if (!resized(size[0], size[1], ticks) || !creativeIs(creative) || !stanceIs(inStance)) {
            frames = 0;
            measured = false;
            return false;
        }
        client.gui.hud.getChat().clearMessages(false /* clearHistory */);
        client.gui.toastManager().clear();
        showBoth();
        if (measured) {
            String name = "text-" + size[0] + "x" + size[1] + (creative ? "-creative" : "")
                    + (inStance ? "-stance" : "-outside") + (stagger ? "-staggered" : "") + ".png";
            shoot.accept(screens.resolve(name));
            measured = false;
            frames = 0;
            stanceReached = false;
            if (++caseIndex == SIZES.length * MODES.length) {
                restoring = true;
            }
            return false;
        }
        if (++frames < SETTLE_FRAMES) {
            return false;
        }
        // 架势中只量槽条确实画出来的帧：按公式算出的槽条位置不代表这一帧画了它。
        if (inStance && !barDrawn(context)) {
            if (++barMissing > BAR_TIMEOUT_FRAMES) {
                fail(new IllegalStateException("架势中一直没画出槽条 " + diagnosis()), size, creative);
            }
            return false;
        }
        barMissing = 0;
        try {
            measure(context, size, creative, inStance, stagger);
        } catch (IllegalStateException problem) {
            fail(problem, size, creative);
            return false;
        }
        measured = true;
        return false;
    }

    private void fail(RuntimeException problem, int[] size, boolean creative) {
        failed = problem;
        failedShot = screens.resolve("text-failed-" + size[0] + "x" + size[1]
                + (creative ? "-creative" : "") + ".png");
    }

    /** 别处拍架势中的图时照同一套量当前这一帧；返回真表示量过了、可以接着走。槽条还没画出来就再等。 */
    boolean checkStanceFrame(GuiGraphicsExtractor context) throws ReflectiveOperationException {
        if (failed != null) {
            return reportFailure();
        }
        if (!barDrawn(context)) {
            return false;
        }
        var window = client.getWindow();
        int[] size = {window.getWidth(), window.getHeight()};
        try {
            measure(context, size, false /* creative */, true /* inStance */, false /* stagger */);
        } catch (IllegalStateException problem) {
            fail(problem, size, false /* creative */);
            return false;
        }
        return true;
    }

    void hideBoth() throws ReflectiveOperationException {
        // 两行都撤掉：动作栏提示换成空的，物品名的计时清零。
        Hud hud = client.gui.hud;
        hud.setOverlayMessage(Component.empty(), false /* animate */);
        hudField("toolHighlightTimer").setInt(hud, 0);
    }

    private boolean reportFailure() {
        // 这一帧的主画面还是量的那一帧；拍下来等写完盘（最多 200 帧）再抛。
        if (failedWait == 0) {
            try {
                Files.deleteIfExists(failedShot);
            } catch (IOException stale) {
                throw new UncheckedIOException(stale);
            }
            shoot.accept(failedShot);
        }
        if (++failedWait < BAR_TIMEOUT_FRAMES && !Files.exists(failedShot)) {
            return false;
        }
        throw failed;
    }

    private String barDiagnosis = "还没量过槽条";

    private boolean barDrawn(GuiGraphicsExtractor context) throws ReflectiveOperationException {
        // 槽条每一格都写键位字：这一帧槽条框里有第一格和第十格的键位字，才算画了。
        List<String> keys = Arrays.stream(client.options.keyHotbarSlots)
                .map(key -> key.getTranslatedKeyMessage().getString()).toList();
        String tenth = Arrays.stream(client.options.keyMappings)
                .filter(key -> key.getName().equals("key.meridian_combat.slot_ten")).findFirst().orElseThrow()
                .getTranslatedKeyMessage().getString();
        String first = CombatHudLayout.keyLabel(1, keys, tenth);
        String last = CombatHudLayout.keyLabel(CombatIds.SLOT_COUNT, keys, tenth);
        // 键位字画在槽框下面一行（LABEL_Y 在槽高之外），框要把那一行也圈进来。
        ScreenRectangle slots = bar(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(), 0);
        ScreenRectangle area = new ScreenRectangle(slots.left(), slots.top(), slots.width(),
                CombatHudLayout.LABEL_Y + client.font.lineHeight);
        List<String> inside = new ArrayList<>();
        for (var drawn : drawnText(context)) {
            if (drawn.bounds().intersects(area)) {
                inside.add(drawn.line());
            }
        }
        barDiagnosis = "找 [" + first + "] 和 [" + last + "]，槽条框 " + area + " 里有 " + inside
                + "，这一帧共画了 " + drawnText(context).size() + " 段字";
        return inside.contains(first) && inside.contains(last);
    }

    String barDiagnosis() {
        return barDiagnosis;
    }

    private record Drawn(String line, ScreenRectangle bounds) { }

    private static List<Drawn> drawnText(GuiGraphicsExtractor context) throws ReflectiveOperationException {
        // 这一帧到目前为止交给渲染状态的全部文字。
        Field stateField = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
        stateField.setAccessible(true /* accessible */);
        GuiRenderState state = (GuiRenderState) stateField.get(context);
        Field textField = GuiTextRenderState.class.getDeclaredField("text");
        textField.setAccessible(true /* accessible */);
        List<Drawn> all = new ArrayList<>();
        List<ReflectiveOperationException> failures = new ArrayList<>();
        state.forEachText(text -> {
            try {
                all.add(new Drawn(plain((FormattedCharSequence) textField.get(text)), text.bounds()));
            } catch (ReflectiveOperationException failure) {
                failures.add(failure);
            }
        });
        if (!failures.isEmpty()) {
            throw failures.get(0);
        }
        return all;
    }

    private String diagnosis() {
        // 量的那一帧架势状态、测试拿到的输入和正式客户端用的是否同一个、正式渲染器此刻算的抬高量；字没挪时据此判断原因。
        CombatClient owner = CombatClient.instance();
        String lift;
        try {
            Method method = CombatHudRenderer.class.getDeclaredMethod("textLift", Minecraft.class);
            method.setAccessible(true /* accessible */);
            lift = String.valueOf(method.invoke(null, client));
        } catch (ReflectiveOperationException missing) {
            lift = "无";
        }
        Object live;
        try {
            Field field = CombatClient.class.getDeclaredField("input");
            field.setAccessible(true /* accessible */);
            live = owner == null ? null : field.get(owner);
        } catch (ReflectiveOperationException missing) {
            live = null;
        }
        return "(架势=" + stance.state() + " 同一输入=" + (live == stance) + " 正式架势="
                + (live instanceof CombatInput input ? input.state() : "无") + " 抬=" + lift + ")";
    }

    private boolean resized(int width, int height, int ticks) {
        // GLFW 改窗口尺寸是异步的：发一次，等窗口真的变过去，再按自动缩放重排 GUI；等太久算失败。
        var window = client.getWindow();
        if (window.getWidth() == width && window.getHeight() == height
                && client.options.guiScale().get() == 0
                && window.getGuiScale() == window.calculateScale(0, client.isEnforceUnicode())) {
            resizeTick = -1;
            return true;
        }
        if (resizeTick < 0) {
            resizeTick = ticks;
            client.options.guiScale().set(0);
            GLFW.glfwSetWindowSize(window.handle(), width, height);
        } else if (ticks - resizeTick > RESIZE_TIMEOUT_TICKS) {
            throw new IllegalStateException("窗口换不到 " + width + "×" + height + "：现在 "
                    + window.getWidth() + "×" + window.getHeight());
        }
        client.resizeGui();
        return false;
    }

    @SuppressWarnings("unchecked")
    private void staggered(boolean on) throws ReflectiveOperationException {
        // 功法库的僵直显示副本按实体编号记到期时刻；测试里直接写进去，和收到服务端僵直回执一样，槽条上那一行亮出「僵直」。
        Field field = TechniqueStaggerClient.class.getDeclaredField("endNanos");
        field.setAccessible(true /* accessible */);
        var endNanos = (Map<Integer, Long>) field.get(null);
        if (on) {
            endNanos.put(client.player.getId(), System.nanoTime() + STAGGER_NANOS);
        } else {
            endNanos.remove(client.player.getId());
        }
    }

    private boolean creativeIs(boolean creative) {
        // 生存、创造两档原版物品名高低不同，Human-UI 体征行也只在生存画；用正式指令切，等客户端那边真切过去。
        boolean now = !client.gameMode.canHurtPlayer();
        if (now == creative) {
            modeRequested = false;
            return true;
        }
        if (!modeRequested) {
            client.player.connection.sendCommand(creative ? "gamemode creative" : "gamemode survival");
            modeRequested = true;
        }
        return false;
    }

    private boolean stanceIs(boolean active) {
        // 和玩家按架势键一样切换正式输入状态。刚切的这一帧原版是按切之前的状态画的字，不算数，下一帧再说。
        boolean now = stance.state() == CombatInput.State.ACTIVE;
        if (now == active) {
            stanceReached = true;
            return true;
        }
        if (stanceReached) {
            // 谁退的架势还没查明，记下当时的样子。
            results.add("架势中途变了（要" + (active ? "架势中" : "架势外") + "）：生命 " + client.player.getHealth()
                    + " 旁观 " + client.player.isSpectator() + " 界面 " + client.gui.screen());
            stanceReached = false;
        }
        stance.toggle(CombatInput.Availability.READY, CombatInput.Screen.CLOSED, CombatInput.Support.SUPPORTED);
        return false;
    }

    void showBoth() throws ReflectiveOperationException {
        // 动作栏提示走原版入口；物品名照原版「刚换到这件东西」的样子亮着（手里拿的是斧子）。
        Hud hud = client.gui.hud;
        hud.setOverlayMessage(Component.literal(MESSAGE), false /* animate */);
        hudField("lastToolHighlight").set(hud, client.player.getMainHandItem());
        hudField("toolHighlightTimer").setInt(hud, HIGHLIGHT_TICKS);
    }

    private void measure(GuiGraphicsExtractor context, int[] size, boolean creative, boolean inStance, boolean stagger)
            throws ReflectiveOperationException {
        // 本回调排在原版 HUD 之后，这一帧原版画的物品名和动作栏提示已经交给渲染状态，取它们实际的包围盒。
        ItemStack held = client.player.getMainHandItem();
        String itemName = held.getHoverName().getString();
        List<ScreenRectangle> names = new ArrayList<>();
        List<ScreenRectangle> messages = new ArrayList<>();
        for (var drawn : drawnText(context)) {
            if (drawn.line().equals(itemName)) {
                names.add(drawn.bounds());
            } else if (drawn.line().equals(MESSAGE)) {
                messages.add(drawn.bounds());
            }
        }
        String label = size[0] + "×" + size[1] + (creative ? " 创造" : " 生存") + (inStance ? "架势中" : "架势外")
                + (stagger ? "僵直着" : "");
        if (names.size() != 1 || messages.size() != 1) {
            throw new IllegalStateException(label + "：没找全两行字，物品名 " + names.size() + " 处、提示 "
                    + messages.size() + " 处（物品名「" + itemName + "」）");
        }
        ScreenRectangle name = names.get(0);
        ScreenRectangle message = messages.get(0);
        results.add(label + " 物品名 " + box(name) + " 提示 " + box(message) + " " + diagnosis());
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        for (ScreenRectangle each : List.of(name, message)) {
            if (each.left() < 0 || each.top() < 0 || each.right() > width || each.bottom() > height) {
                throw new IllegalStateException(label + "：字出了屏幕 " + box(each) + "，屏幕 " + width + "×" + height);
            }
        }
        if (name.intersects(message)) {
            throw new IllegalStateException(label + "：物品名 " + box(name) + " 和提示 " + box(message) + " 叠在一起");
        }
        var crosshair = new ScreenRectangle(width / 2 - CROSSHAIR_HALF, height / 2 - CROSSHAIR_HALF,
                CROSSHAIR_HALF * 2, CROSSHAIR_HALF * 2);
        for (ScreenRectangle each : List.of(name, message)) {
            if (!stagger && each.intersects(crosshair)) {
                throw new IllegalStateException(label + "：字 " + box(each) + " 压在准星 " + box(crosshair) + " 上");
            }
        }
        if (inStance && stagger) {
            // 僵直着：两行让出僵直字那一行，不压它也不压槽框；离准星多近不管。
            ScreenRectangle busy = bar(width, height, CombatHudLayout.STAGGER_Y);
            for (ScreenRectangle each : List.of(name, message)) {
                if (each.intersects(busy)) {
                    throw new IllegalStateException(label + "：字 " + box(each) + " 压在僵直行连槽条 " + box(busy) + " 上");
                }
            }
        } else if (inStance) {
            // 空闲时两行不能压在槽条上，也不能抬过头：物品名底边紧贴槽条顶（没在施放、没僵直，僵直那一行空着）。
            ScreenRectangle bar = bar(width, height, 0);
            for (ScreenRectangle each : List.of(name, message)) {
                if (each.intersects(bar)) {
                    throw new IllegalStateException(label + "：字 " + box(each) + " 压在槽条 " + box(bar) + " 上");
                }
            }
            int gap = bar.top() - name.bottom();
            if (gap < 0 || gap > MAX_BAR_GAP) {
                throw new IllegalStateException(label + "：物品名 " + box(name) + " 底边离槽条顶 " + bar.top()
                        + " 差 " + gap + " 像素，应在 0–" + MAX_BAR_GAP);
            }
        }
    }

    private ScreenRectangle bar(int width, int height, int above) throws ReflectiveOperationException {
        // 槽条位置取正式渲染器同一个算法：从槽框顶再往上 above（负数，如僵直字那一行）到槽框底。
        Method offset = CombatHudRenderer.class.getDeclaredMethod("bottomOffset", Minecraft.class);
        offset.setAccessible(true /* accessible */);
        int top = height - (int) offset.invoke(null, client);
        int upper = top + above;
        return new ScreenRectangle(CombatHudLayout.left(width), upper, CombatHudLayout.WIDTH,
                top + CombatHudLayout.SLOT_SIZE - upper);
    }

    private static String plain(FormattedCharSequence text) {
        // 只要字面，不要样式。
        StringBuilder out = new StringBuilder();
        text.accept((index, style, codePoint) -> {
            out.appendCodePoint(codePoint);
            return true;
        });
        return out.toString();
    }

    private static String box(ScreenRectangle each) {
        // 左、上、宽×高，GUI 坐标。
        return "[" + each.left() + "," + each.top() + " " + each.width() + "x" + each.height() + "]";
    }

    private static Field hudField(String name) throws NoSuchFieldException {
        // 物品名的计时和物品是原版私有状态，测试夹具里直接设。
        Field field = Hud.class.getDeclaredField(name);
        field.setAccessible(true /* accessible */);
        return field;
    }
}
