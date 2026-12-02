package br.com.anderson.chat.shared.page;

import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public record Page<T>(List<T> content, PageMetadata page) {

    public Page {
        content = List.copyOf(Objects.requireNonNull(content, "content"));
        Objects.requireNonNull(page, "page");
        if (content.size() != page.numberOfElements()) {
            throw new IllegalArgumentException("content size does not match page.numberOfElements");
        }
    }

    public static <T> Page<T> of(List<T> content, long totalElements, int number, int size, List<SortOrder> sort) {
        Objects.requireNonNull(content, "content");
        return new Page<>(content, PageMetadata.of(number, size, totalElements, content.size(), sort));
    }

    public static <T> Page<T> of(List<T> content, long totalElements, int number, int size) {
        return of(content, totalElements, number, size, List.of());
    }

    public static <T> Page<T> of(List<T> content, long totalElements, FilterBaseDTO filter) {
        Objects.requireNonNull(filter, "filter");
        return of(content, totalElements, filter.getPage(), filter.getSize(), filter.getSortOrders());
    }

    public static <T> Page<T> empty(int number, int size) {
        return of(List.of(), 0, number, size, List.of());
    }

    public static <T> Page<T> empty(FilterBaseDTO filter) {
        return of(List.of(), 0, filter);
    }

    public <R> Page<R> map(Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        List<R> converted = content.stream().<R>map(mapper).toList();
        return new Page<>(converted, page);
    }

    public boolean hasContent() {
        return !content.isEmpty();
    }

    public boolean hasNext() {
        return page.hasNext();
    }

    public boolean hasPrevious() {
        return page.hasPrevious();
    }
}