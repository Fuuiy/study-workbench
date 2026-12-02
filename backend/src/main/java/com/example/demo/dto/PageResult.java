package com.example.demo.dto;

import java.util.List;

/**
 * 统一分页返回：items 为当前页，total 为总条数，hasMore 表示是否还有下一页。
 */
public record PageResult<T>(List<T> items, int page, int size, long total, boolean hasMore) {

    public static <T> PageResult<T> of(List<T> items, int page, int size, long total) {
        return new PageResult<>(items, page, size, total, (long) page * size < total);
    }
}
