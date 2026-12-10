package dev.kizuna.meridian.combat.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.function.Function;

/**
 * 客户端本地 JSON 配置的公共保护：读取有大小上限，整份解码成功才发布；损坏或版本不认识时保留原件并禁止本会话写回；
 * 正常保存先写同目录临时文件再整份替换，成功和失败都清理临时文件。十槽配置和附属的本地配置共用这一套。
 */
public final class ProtectedJsonFile {
    public static final int MAX_FILE_BYTES = 1_048_576;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path path;
    private final String temporaryPrefix;
    private boolean writable = true;

    public ProtectedJsonFile(Path path, String temporaryPrefix) {
        // 路径由客户端配置目录提供，不依赖进程当前目录；临时文件前缀区分不同配置。
        this.path = path.toAbsolutePath();
        this.temporaryPrefix = temporaryPrefix;
    }

    public <T> Optional<T> load(Function<JsonObject, T> decoder) throws IOException {
        // 文件不存在返回空；解码器抛出的任何异常都按损坏处理，原件保留且本会话不再写回。
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) {
                throw new IllegalArgumentException("配置超过大小上限");
            }
            JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            return Optional.of(decoder.apply(root));
        } catch (RuntimeException | IOException failure) {
            writable = false;
            throw new IOException(path.getFileName() + " 无法读取，原文件已保留，本次使用空配置", failure);
        }
    }

    public boolean writable() {
        // 调用方据此提示只在内存生效，不能覆盖损坏或更新版本的原文件。
        return writable;
    }

    public void save(JsonObject root) throws IOException {
        // 只读保护在创建临时文件之前检查。
        if (!writable) {
            throw new IOException(path.getFileName() + " 处于只读保护，原文件已保留");
        }
        Path parent = path.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, temporaryPrefix, ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(root), StandardCharsets.UTF_8);
            replace(temporary);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void replace(Path temporary) throws IOException {
        // 不支持原子移动的文件系统仍只执行完整文件替换。
        try {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
