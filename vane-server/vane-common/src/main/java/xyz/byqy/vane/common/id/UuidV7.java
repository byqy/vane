package xyz.byqy.vane.common.id;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * RFC 9562 UUIDv7 生成器（ADR-003）：
 * 48 位 Unix 毫秒时间戳 + 4 位版本号(7) + 12 位递增序列/随机 + 2 位变体(10) + 62 位随机。
 * 保证同毫秒内单调有序，兼容 PostgreSQL 18 内置 {@code uuidv7()}。
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static long lastTimestampMs = -1L;
    private static int lastSequence = 0;

    private UuidV7() {
    }

    public static synchronized UUID next() {
        long now = System.currentTimeMillis();
        int seq;
        if (now <= lastTimestampMs) {
            lastSequence = (lastSequence + 1) & 0x0FFF;
            if (lastSequence == 0) {
                lastTimestampMs++;
            }
            now = lastTimestampMs;
            seq = lastSequence;
        } else {
            lastTimestampMs = now;
            seq = RANDOM.nextInt(1 << 11);
            lastSequence = seq;
        }

        long msb = (now << 16) | 0x7000L | (seq & 0x0FFFL);
        long lsb = (RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(msb, lsb);
    }
}
