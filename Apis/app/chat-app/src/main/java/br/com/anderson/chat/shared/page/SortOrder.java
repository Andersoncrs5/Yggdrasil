package br.com.anderson.chat.shared.page;

import java.util.Locale;
import java.util.Objects;

public record SortOrder(String property, Direction direction) {

    public enum Direction {
        ASC,
        DESC
    }

    public SortOrder {
        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(direction, "direction");
        if (property.isBlank()) {
            throw new IllegalArgumentException("property cannot be blank");
        }
    }

    public static SortOrder asc(String property) {
        return new SortOrder(property, Direction.ASC);
    }

    public static SortOrder desc(String property) {
        return new SortOrder(property, Direction.DESC);
    }

    public static SortOrder parse(String value) {
        Objects.requireNonNull(value, "value");
        String[] parts = value.strip().split(",", -1);

        if (parts.length > 2 || parts[0].isBlank()) {
            throw new IllegalArgumentException("Invalid sort: " + value);
        }
        if (parts.length == 1) {
            return asc(parts[0].strip());
        }

        Direction direction = switch (parts[1].strip().toUpperCase(Locale.ROOT)) {
            case "ASC" -> Direction.ASC;
            case "DESC" -> Direction.DESC;
            default -> throw new IllegalArgumentException("Invalid sort direction: " + value);
        };
        return new SortOrder(parts[0].strip(), direction);
    }

    public boolean isAscending() {
        return direction == Direction.ASC;
    }
}