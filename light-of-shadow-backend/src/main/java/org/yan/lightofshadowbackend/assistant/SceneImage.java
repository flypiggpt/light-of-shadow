package org.yan.lightofshadowbackend.assistant;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.yan.lightofshadowbackend.common.ErrorCode;
import org.yan.lightofshadowbackend.exception.ApiException;

final class SceneImage {
    private SceneImage() {}

    static void validate(String encoded) {
        if (encoded.length() > 409600 || !encoded.startsWith("/9j/")) throw invalid();
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            if (bytes.length < 4 || bytes[bytes.length - 2] != (byte) 0xff || bytes[bytes.length - 1] != (byte) 0xd9)
                throw invalid();
            try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw invalid();
                var reader = readers.next();
                try {
                    reader.setInput(stream, true, true);
                    if (!"JPEG".equalsIgnoreCase(reader.getFormatName()) ||
                            reader.getWidth(0) > 1280 || reader.getHeight(0) > 1280) throw invalid();
                } finally { reader.dispose(); }
            }
        } catch (IllegalArgumentException | IOException e) {
            throw invalid();
        }
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.BAD_REQUEST, "请上传长边不超过 1280 像素、大小不超过 300 KB 的 JPEG");
    }
}
