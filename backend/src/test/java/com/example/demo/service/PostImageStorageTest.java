package com.example.demo.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 图片上传按文件头识别真实类型，不能只相信客户端声明的 Content-Type。
 */
class PostImageStorageTest {

    @TempDir
    Path uploadDir;

    private PostImageStorage storage() {
        return new PostImageStorage(uploadDir.toString());
    }

    @Test
    @DisplayName("PNG 文件头：即使声明 octet-stream 也按真实内容识别")
    void acceptsPngByMagicBytes() {
        byte[] png = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0};
        PostImageStorage.StoredImage image = storage()
                .save(new MockMultipartFile("images", "a.bin", "application/octet-stream", png));

        assertThat(image.fileName()).endsWith(".png");
        assertThat(image.contentType()).isEqualTo("image/png");
        assertThat(uploadDir.resolve(image.fileName())).exists();
    }

    @Test
    @DisplayName("JPEG 文件头识别为 jpg")
    void acceptsJpegByMagicBytes() {
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
        PostImageStorage.StoredImage image = storage()
                .save(new MockMultipartFile("images", "a.png", "image/png", jpeg));

        assertThat(image.fileName()).endsWith(".jpg");
        assertThat(image.contentType()).isEqualTo("image/jpeg");
    }

    @Test
    @DisplayName("WEBP 文件头识别为 webp")
    void acceptsWebpByMagicBytes() {
        byte[] webp = new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 0};
        PostImageStorage.StoredImage image = storage()
                .save(new MockMultipartFile("images", "a.gif", "image/gif", webp));

        assertThat(image.fileName()).endsWith(".webp");
        assertThat(image.contentType()).isEqualTo("image/webp");
    }

    @Test
    @DisplayName("伪造 Content-Type 的文本文件被拒绝")
    void rejectsFakeImage() {
        byte[] text = "not an image".getBytes();
        assertThatThrownBy(() -> storage()
                .save(new MockMultipartFile("images", "a.png", "image/png", text)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("仅支持 jpg、png、webp");
    }

    @Test
    @DisplayName("超过 5MB 的图片被拒绝")
    void rejectsOversizedImage() {
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        big[0] = (byte) 0x89;
        big[1] = 'P';
        big[2] = 'N';
        big[3] = 'G';
        big[4] = 0x0D;
        big[5] = 0x0A;
        big[6] = 0x1A;
        big[7] = 0x0A;

        assertThatThrownBy(() -> storage()
                .save(new MockMultipartFile("images", "a.png", "image/png", big)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5MB");
    }
}
