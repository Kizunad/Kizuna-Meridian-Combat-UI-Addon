package dev.kizuna.meridian.combat.core;

import com.google.protobuf.InvalidProtocolBufferException;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.CombatScreen;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.KnownTechniques;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.OpenScreen;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.SlotCommand;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.TechniquePress;
import dev.kizuna.meridian.combat.protocol.pb.CombatMessages.TechniqueRelease;

import java.util.HashSet;
import java.util.regex.Pattern;

/** 有界 Protobuf 解码；正式网络入口在对应游戏线程调用。 */
public final class CombatProtocol {
    public static final int MAX_PRESS_BYTES = 1024;
    public static final int MAX_RELEASE_BYTES = 32;
    public static final int MAX_PRESS_ID = Integer.MAX_VALUE;
    public static final int MAX_KNOWN_BYTES = 1_048_576;
    public static final int MAX_KNOWN_COUNT = 4096;
    public static final int MAX_SLOT_BYTES = 1024;
    public static final int MAX_SCREEN_BYTES = 16;
    private static final int MAX_NAME_LENGTH = 1024;
    private static final int MAX_CAST_ID_LENGTH = 64;
    private static final Pattern CAST_ID = Pattern.compile("[A-Za-z0-9_-]{1," + MAX_CAST_ID_LENGTH + "}");
    public static final int MAX_DESCRIPTION_LENGTH = 8192;
    public static final long MAX_COOLDOWN_MILLIS = 86_400_000;

    private CombatProtocol() {
        // 所有通道复用一致的边界规则。
    }

    public static TechniquePress decodePress(byte[] payload) {
        // 必须先限制字节数，非法浮点不能进入宿主的方向计算。
        if (payload.length == 0 || payload.length > MAX_PRESS_BYTES) {
            throw new IllegalArgumentException("战斗请求大小无效");
        }
        try {
            TechniquePress request = TechniquePress.parseFrom(payload);
            if (request.getPressId() < 0 || !request.getUnknownFields().asMap().isEmpty()) {
                throw new IllegalArgumentException("按压标识或字段无效");
            }
            CombatIds.validateTechnique(request.getTechniqueId());
            if (request.getPracticePressId() < 0
                    || request.getPracticePressId() != 0 && request.getPressId() != 0
                    || !request.getEndPracticeId().isEmpty() && (request.getPracticePressId() == 0
                        || !CAST_ID.matcher(request.getEndPracticeId()).matches())) {
                throw new IllegalArgumentException("运功按压或收势身份无效");
            }
            if (!Float.isFinite(request.getMoveX()) || !Float.isFinite(request.getMoveZ())) {
                throw new IllegalArgumentException("移动方向必须为有限数");
            }
            return request;
        } catch (InvalidProtocolBufferException failure) {
            throw new IllegalArgumentException("战斗请求格式无效", failure);
        }
    }

    public static TechniqueRelease decodeRelease(byte[] payload) {
        // 独立小包不共享按下限流；未知字段不能偷偷携带身体或施放身份。
        if (payload.length == 0 || payload.length > MAX_RELEASE_BYTES) {
            throw new IllegalArgumentException("松开请求大小无效");
        }
        try {
            TechniqueRelease request = TechniqueRelease.parseFrom(payload);
            if (request.getPressId() <= 0 || !request.getUnknownFields().asMap().isEmpty()) {
                throw new IllegalArgumentException("松开标识或字段无效");
            }
            return request;
        } catch (InvalidProtocolBufferException failure) {
            throw new IllegalArgumentException("松开请求格式无效", failure);
        }
    }

    public static KnownTechniques decodeKnown(byte[] payload) {
        // 空消息是合法的空已学列表，不沿用上一服务器的缓存。
        if (payload.length > MAX_KNOWN_BYTES) {
            throw new IllegalArgumentException("已学列表超过大小上限");
        }
        try {
            KnownTechniques entries = KnownTechniques.parseFrom(payload);
            if (entries.getTechniquesCount() > MAX_KNOWN_COUNT) {
                throw new IllegalArgumentException("已学功法数量超过上限");
            }
            var identities = new HashSet<String>();
            for (var entry : entries.getTechniquesList()) {
                String id = entry.getId();
                CombatIds.validateTechnique(id);
                CombatHud.texture(entry.getIconId()); // 校验资源路径，非法段会抛出 IllegalArgumentException。
                if (!entry.getVolumeId().isEmpty()) {
                    CombatIds.validateTechnique(entry.getVolumeId());
                }
                long endTick = entry.getCooldownEndTick();
                long total = entry.getCooldownTotalMillis();
                if (!entry.getActivePracticeId().isEmpty() && (!entry.getMaintainedBreathing()
                        || !CAST_ID.matcher(entry.getActivePracticeId()).matches())) {
                    throw new IllegalArgumentException("运功投影身份无效");
                }
                if (!identities.add(id) || entry.getName().length() > MAX_NAME_LENGTH
                        || entry.getUnavailableReason().length() > MAX_NAME_LENGTH
                        || entry.getDescription().length() > MAX_DESCRIPTION_LENGTH
                        || entry.getVolumeName().length() > MAX_NAME_LENGTH
                        || entry.getBookName().length() > MAX_NAME_LENGTH
                        || endTick < 0 || total < 0 || total > MAX_COOLDOWN_MILLIS) {
                    throw new IllegalArgumentException("功法投影的身份、文字或冷却范围无效");
                }
            }
            return entries;
        } catch (InvalidProtocolBufferException failure) {
            throw new IllegalArgumentException("已学列表格式无效", failure);
        }
    }

    public static SlotCommand decodeSlot(byte[] payload) {
        // 指令已由服务端 Brigadier 解析；这里只拒绝超长包、未知操作和越界槽号，功法标识留给槽位语义层校验并提示。
        if (payload.length == 0 || payload.length > MAX_SLOT_BYTES) {
            throw new IllegalArgumentException("槽位指令大小无效");
        }
        try {
            SlotCommand command = SlotCommand.parseFrom(payload);
            switch (command.getOperation()) {
                case SLOT_OPERATION_SET, SLOT_OPERATION_CLEAR -> {
                    CombatIds.slotIndex(command.getSlot());
                }
                case SLOT_OPERATION_LIST -> {
                }
                default -> {
                    throw new IllegalArgumentException("未知的槽位操作");
                }
            }
            return command;
        } catch (InvalidProtocolBufferException failure) {
            throw new IllegalArgumentException("槽位指令格式无效", failure);
        }
    }

    public static OpenScreen decodeScreen(byte[] payload) {
        // 只认已知的界面；未知值说明两端版本不一致，按无效包丢弃。
        if (payload.length == 0 || payload.length > MAX_SCREEN_BYTES) {
            throw new IllegalArgumentException("界面请求大小无效");
        }
        try {
            OpenScreen request = OpenScreen.parseFrom(payload);
            if (request.getScreen() != CombatScreen.COMBAT_SCREEN_TECHNIQUE_FEEL) {
                throw new IllegalArgumentException("未知的界面");
            }
            return request;
        } catch (InvalidProtocolBufferException failure) {
            throw new IllegalArgumentException("界面请求格式无效", failure);
        }
    }
}
