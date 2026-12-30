package xyz.byqy.vane.common.web;

import java.util.List;

/**
 * 统一分页响应结构（docs/03 §9）：
 * {@code { items, page: { number, size, total, after, hasNext } }}。
 */
public record PageResult<T>(List<T> items, PageMeta page) {

    public record PageMeta(int number, int size, long total, String after, boolean hasNext) {
    }

    public static <T> PageResult<T> of(List<T> items, int number, int size, long total, String after, boolean hasNext) {
        return new PageResult<>(items, new PageMeta(number, size, total, after, hasNext));
    }

    public static <T> PageResult<T> ofPage(List<T> items, int number, int size, long total) {
        boolean hasNext = (long) (number + 1) * size < total;
        return new PageResult<>(items, new PageMeta(number, size, total, null, hasNext));
    }
}
