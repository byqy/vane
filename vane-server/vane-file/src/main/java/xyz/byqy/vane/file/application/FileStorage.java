package xyz.byqy.vane.file.application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

/** 存储抽象（ADR-011）：默认本地磁盘，可切换 S3 兼容实现。 */
public interface FileStorage {

    void put(String objectKey, byte[] content) throws IOException;

    /** 流式写入：避免 200MB 大文件全部加载到堆内存。 */
    default void put(String objectKey, Path sourceFile) throws IOException {
        put(objectKey, Files.readAllBytes(sourceFile));
    }

    byte[] get(String objectKey) throws IOException;

    /** 流式读取：供控制器以 {@code Resource} 直接写出。 */
    default Resource loadAsResource(String objectKey) throws IOException {
        return new ByteArrayResource(get(objectKey));
    }

    void delete(String objectKey) throws IOException;

    String name();
}
