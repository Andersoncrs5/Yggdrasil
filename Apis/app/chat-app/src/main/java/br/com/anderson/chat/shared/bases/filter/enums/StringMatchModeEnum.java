package br.com.anderson.chat.shared.bases.filter.enums;

import org.jspecify.annotations.Nullable;

public enum StringMatchModeEnum {

    EXACT(1),
    STARTS_WITH(1),
    ENDS_WITH(3),
    CONTAINS(3);

    private final int minLength;

    StringMatchModeEnum(int minLength) {
        this.minLength = minLength;
    }

    public int minLength() {
        return minLength;
    }

    public boolean accepts(@Nullable String term) {
        return term == null || term.isBlank() || term.strip().length() >= minLength;
    }
}