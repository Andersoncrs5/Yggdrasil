package br.com.anderson.chat.shared.bases.filter.rules;

import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import org.jspecify.annotations.Nullable;

public final class StringMatchRules {

    public static final String TOO_SHORT_MESSAGE = "search term is too short for the selected match mode (ENDS_WITH and CONTAINS require at least 3 characters)";

    private StringMatchRules() {
    }

    public static boolean longEnough(@Nullable String value, @Nullable StringMatchModeEnum mode) {
        return (mode == null ? StringMatchModeEnum.EXACT : mode).accepts(value);
    }

    public static boolean hasText(@Nullable String value) {
        return value != null && !value.isBlank();
    }

    public static boolean presenceConsistent(@Nullable String value, @Nullable Boolean has) {
        return !hasText(value) || !Boolean.FALSE.equals(has);
    }
}