package dev.kizuna.meridian.combat.core;

import com.google.gson.JsonObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

/** 公共文件保护：缺文件为空、损坏保留原件并禁止写回、正常保存不留临时文件。 */
public final class ProtectedJsonFileTest {
    private static final String BROKEN = "{ not json";
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void missingFileLoadsEmpty() throws Exception {
        // 第一次启动没有文件，不算损坏。
        var file = new ProtectedJsonFile(temporary.getRoot().toPath().resolve("addon.json"), "addon-");
        assertTrue(file.load(root -> root).isEmpty());
        assertTrue(file.writable());
    }

    @Test
    public void roundTripLeavesNoTemporaryFiles() throws Exception {
        // 保存后目录里只有目标文件。
        var path = temporary.getRoot().toPath().resolve("addon.json");
        var file = new ProtectedJsonFile(path, "addon-");
        var root = new JsonObject();
        root.addProperty("format_version", 1);
        file.save(root);
        assertEquals(1, file.load(loaded -> loaded.get("format_version").getAsInt()).orElseThrow().intValue());
        try (var listing = Files.list(temporary.getRoot().toPath())) {
            assertEquals(1, listing.count());
        }
    }

    @Test
    public void brokenFileIsKeptAndWritesAreRefused() throws Exception {
        // 损坏原件保留，本会话再保存也不覆盖。
        var path = temporary.getRoot().toPath().resolve("addon.json");
        Files.writeString(path, BROKEN, StandardCharsets.UTF_8);
        var file = new ProtectedJsonFile(path, "addon-");
        assertThrows(IOException.class, () -> file.load(root -> root));
        assertFalse(file.writable());
        assertThrows(IOException.class, () -> file.save(new JsonObject()));
        assertEquals(BROKEN, Files.readString(path, StandardCharsets.UTF_8));
    }

    @Test
    public void decoderFailureProtectsTheFileToo() throws Exception {
        // 格式对但内容不认识（解码器抛异常）同样保护原件。
        var path = temporary.getRoot().toPath().resolve("addon.json");
        Files.writeString(path, "{\"format_version\": 99}", StandardCharsets.UTF_8);
        var file = new ProtectedJsonFile(path, "addon-");
        assertThrows(IOException.class, () -> file.load(root -> {
            throw new IllegalArgumentException("版本不受支持");
        }));
        assertFalse(file.writable());
    }
}
