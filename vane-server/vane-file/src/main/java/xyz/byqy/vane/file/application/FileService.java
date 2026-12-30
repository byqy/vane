package xyz.byqy.vane.file.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.common.id.UuidV7;
import xyz.byqy.vane.file.domain.SysFile;
import xyz.byqy.vane.file.domain.SysFileRepository;

/**
 * 附件服务（03 §15）：
 * - 全链路流式上传/下载，避免 200MB 大文件占用堆内存
 * - 类型按文件头魔数识别，不信任客户端声明
 * - 同内容按 SHA-256 复用物理对象，但为每次上传创建独立元数据记录（避免跨用户泄露元数据）
 * - 磁盘写入位于数据库事务之外，写库失败自动清理孤儿文件
 */
@Service
public class FileService {

    private static final Set<String> ALLOWED = Set.of(
            "image/png", "image/jpeg", "image/webp", "image/gif", "application/pdf",
            "video/mp4", "video/webm");
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final int SNIFF_BYTES = 64;

    private final SysFileRepository files;
    private final FileStorage storage;
    private final long maxSizeBytes;
    private final TransactionTemplate tx;

    @Autowired
    public FileService(SysFileRepository files, FileStorage storage,
                       @Value("${vane.file.max-size-mb:20}") long maxSizeMb,
                       PlatformTransactionManager transactionManager) {
        this.files = files;
        this.storage = storage;
        this.maxSizeBytes = maxSizeMb * 1024 * 1024;
        this.tx = transactionManager == null ? null : new TransactionTemplate(transactionManager);
    }

    /** 单元测试构造器（无事务管理器）。 */
    FileService(SysFileRepository files, FileStorage storage, long maxSizeMb) {
        this(files, storage, maxSizeMb, null);
    }

    public FileView upload(MultipartFile upload, String visibility, UUID ownerId) {
        if (upload == null || upload.isEmpty()) {
            throw new ApiException(CommonErrors.FILE_TYPE_NOT_ALLOWED);
        }
        if (upload.getSize() > maxSizeBytes) {
            throw new ApiException(CommonErrors.FILE_TOO_LARGE);
        }

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("vane-upload-", ".tmp");
            SpoolResult spooled = spoolAndHash(upload, tempFile);
            String mime = FileTypeDetector.detect(spooled.header())
                    .filter(ALLOWED::contains)
                    .orElseThrow(() -> new ApiException(CommonErrors.FILE_TYPE_NOT_ALLOWED));

            String targetVisibility = "PUBLIC".equals(visibility) ? "PUBLIC" : "PRIVATE";
            String safeName = safeName(upload.getOriginalFilename());
            var existing = files.findFirstBySha256AndDeletedAtIsNull(spooled.sha256());
            if (existing.isPresent()) {
                SysFile same = existing.get();
                // 仅复用物理对象 key，始终为当前上传者创建独立元数据行，避免泄露他人文件 ID/原文件名
                SysFile copy = new SysFile(UuidV7.next(), same.getStorage(), same.getObjectKey(),
                        safeName, same.getMime(), spooled.size(), spooled.sha256(),
                        targetVisibility, ownerId, Instant.now());
                saveInTx(copy);
                return new FileView(copy.getId(), copy.getOriginalName(), copy.getMime(),
                        copy.getSizeBytes(), copy.getVisibility());
            }

            String objectKey = objectKeyFor(mime);
            storage.put(objectKey, tempFile);
            try {
                SysFile file = new SysFile(UuidV7.next(), storage.name(), objectKey,
                        safeName, mime, spooled.size(), spooled.sha256(),
                        targetVisibility, ownerId, Instant.now());
                saveInTx(file);
                return new FileView(file.getId(), file.getOriginalName(), file.getMime(),
                        file.getSizeBytes(), file.getVisibility());
            } catch (RuntimeException ex) {
                try {
                    storage.delete(objectKey);
                } catch (IOException ignored) {
                    // 清理孤儿文件失败不影响原始异常抛出
                }
                throw ex;
            }
        } catch (IOException ex) {
            throw new ApiException(CommonErrors.SYS_DEPENDENCY_UNAVAILABLE);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // ignore
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public FileDownload load(UUID id, boolean publicOnly) {
        SysFile file = files.findByIdAndDeletedAtIsNull(id)
                .filter(f -> !publicOnly || f.isPublic())
                .orElseThrow(() -> new ApiException(CommonErrors.FILE_NOT_FOUND));
        try {
            Resource resource = storage.loadAsResource(file.getObjectKey());
            return new FileDownload(file.getId(), file.getOriginalName(), file.getMime(),
                    file.getSizeBytes(), resource);
        } catch (IOException ex) {
            throw new ApiException(CommonErrors.FILE_NOT_FOUND);
        }
    }

    private SpoolResult spoolAndHash(MultipartFile upload, Path tempFile) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
        byte[] header = new byte[SNIFF_BYTES];
        int headerLen = 0;
        long total = 0;
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = new DigestInputStream(upload.getInputStream(), digest);
             OutputStream out = Files.newOutputStream(tempFile)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxSizeBytes) {
                    throw new ApiException(CommonErrors.FILE_TOO_LARGE);
                }
                if (headerLen < SNIFF_BYTES) {
                    int copy = Math.min(read, SNIFF_BYTES - headerLen);
                    System.arraycopy(buffer, 0, header, headerLen, copy);
                    headerLen += copy;
                }
                out.write(buffer, 0, read);
            }
        }
        return new SpoolResult(Arrays.copyOf(header, headerLen), total, HexFormat.of().formatHex(digest.digest()));
    }

    private void saveInTx(SysFile file) {
        if (tx == null) {
            files.save(file);
            return;
        }
        tx.executeWithoutResult(status -> files.save(file));
    }

    private record SpoolResult(byte[] header, long size, String sha256) {
    }

    private String objectKeyFor(String mime) {
        String ext = switch (mime) {
            case "image/png" -> "png";
            case "image/jpeg" -> "jpg";
            case "image/webp" -> "webp";
            case "image/gif" -> "gif";
            case "application/pdf" -> "pdf";
            case "video/mp4" -> "mp4";
            case "video/webm" -> "webm";
            default -> "bin";
        };
        LocalDate today = LocalDate.now();
        return "%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), UuidV7.next(), ext);
    }

    private String safeName(String original) {
        if (original == null || original.isBlank()) {
            return "file";
        }
        String normalized = original.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String base = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        return base.length() > 180 ? base.substring(base.length() - 180) : base;
    }
}
