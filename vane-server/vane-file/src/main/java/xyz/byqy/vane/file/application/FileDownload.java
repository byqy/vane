package xyz.byqy.vane.file.application;

import java.util.UUID;

import org.springframework.core.io.Resource;

public record FileDownload(UUID id, String filename, String mime, long sizeBytes, Resource resource) {
}
