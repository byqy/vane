package xyz.byqy.vane.file.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import xyz.byqy.vane.file.application.FileStorage;

/** 本地磁盘实现：支持流式写入与 {@link FileSystemResource} 下载，避免大文件堆内存溢出。 */
@Component
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${vane.file.local-root:./data/files}") String root) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
    }

    @Override
    public void put(String objectKey, byte[] content) throws IOException {
        Path target = resolve(objectKey);
        Files.createDirectories(target.getParent());
        Files.write(target, content);
    }

    @Override
    public void put(String objectKey, Path sourceFile) throws IOException {
        Path target = resolve(objectKey);
        Files.createDirectories(target.getParent());
        Files.copy(sourceFile, target, StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public byte[] get(String objectKey) throws IOException {
        return Files.readAllBytes(resolve(objectKey));
    }

    @Override
    public Resource loadAsResource(String objectKey) throws IOException {
        Path target = resolve(objectKey);
        if (!Files.exists(target)) {
            throw new IOException("Object not found: " + objectKey);
        }
        return new FileSystemResource(target);
    }

    @Override
    public void delete(String objectKey) throws IOException {
        Files.deleteIfExists(resolve(objectKey));
    }

    @Override
    public String name() {
        return "LOCAL";
    }

    private Path resolve(String objectKey) {
        Path target = root.resolve(objectKey).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid object key");
        }
        return target;
    }
}
