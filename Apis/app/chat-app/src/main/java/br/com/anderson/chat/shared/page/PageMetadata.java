package br.com.anderson.chat.shared.page;

import java.util.List;
import java.util.Objects;

public record PageMetadata(
        int number,
        int size,
        long totalElements,
        int totalPages,
        int numberOfElements,
        boolean first,
        boolean last,
        boolean hasNext,
        boolean hasPrevious,
        boolean empty,
        List<SortOrder> sort) {

    public PageMetadata {
        if (number < 0) {
            throw new IllegalArgumentException("number must be >= 0");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be >= 1");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must be >= 0");
        }
        if (numberOfElements < 0 || numberOfElements > size) {
            throw new IllegalArgumentException("numberOfElements must be between 0 and size");
        }
        sort = List.copyOf(Objects.requireNonNull(sort, "sort"));
    }

    public static PageMetadata of(int number, int size, long totalElements, int numberOfElements, List<SortOrder> sort) {
        if (size < 1) {
            throw new IllegalArgumentException("size must be >= 1");
        }

        int totalPages = Math.toIntExact((totalElements + size - 1) / size);

        return new PageMetadata(
                number,
                size,
                totalElements,
                totalPages,
                numberOfElements,
                number == 0,
                number >= totalPages - 1,
                number + 1 < totalPages,
                number > 0,
                numberOfElements == 0,
                sort);
    }
}