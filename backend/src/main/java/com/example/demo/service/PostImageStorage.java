package com.example.demo.service;

import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;

/**
 * 广场图片本地存储：仅接受 jpg / png / webp，单张不超过 5MB。
 * 通过文件头（magic bytes）识别真实类型，不只信任客户端声明的 Content-Type；
 * 文件名为随机 UUID，读取时严格限制在配置的上传目录内。
 */
@Component
public class PostImageStorage {

    private static final Logger log = LoggerFactory.getLogger(PostImageStorage.class);
    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path root;

    public PostImageStorage(@Value("${app.upload-dir:./data/uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public StoredImage save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.IMAGE_INVALID, "图片不能为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE, "单张图片不能超过 5MB");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.IMAGE_INVALID, "图片读取失败，请重新选择文件");
        }
        if (data.length > MAX_BYTES) {
            throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE, "单张图片不能超过 5MB");
        }
        String extension = detectExtension(data);
        if (extension == null) {
            throw new BusinessException(ErrorCode.IMAGE_TYPE_INVALID,
                    "仅支持 jpg、png、webp 图片，且文件内容需与格式一致");
        }
        String contentType = switch (extension) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try {
            Files.createDirectories(root);
            Path target = root.resolve(fileName).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException(ErrorCode.IMAGE_NAME_INVALID, "图片文件名不合法");
            }
            Files.write(target, data);
            return new StoredImage(fileName, contentType, data.length);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.IMAGE_SAVE_FAILED, "图片保存失败，请稍后重试");
        }
    }

    private String detectExtension(byte[] data) {
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "png";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "webp";
        }
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        return null;
    }

    public Resource load(String fileName) {
        if (fileName == null || !fileName.matches("[A-Za-z0-9._-]{1,160}") || fileName.contains("..")) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND, "图片不存在");
        }
        Path target = root.resolve(fileName).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target)) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND, "图片不存在");
        }
        return new FileSystemResource(target);
    }

    public String contentTypeOf(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    public void deleteQuietly(String fileName) {
        if (fileName == null || !fileName.matches("[A-Za-z0-9._-]{1,160}") || fileName.contains("..")) {
            return;
        }
        try {
            Files.deleteIfExists(root.resolve(fileName).normalize());
        } catch (IOException e) {
            log.warn("删除帖子图片失败：{}，{}", fileName, e.getMessage());
        }
    }

    public record StoredImage(String fileName, String contentType, long sizeBytes) {
    }
}
