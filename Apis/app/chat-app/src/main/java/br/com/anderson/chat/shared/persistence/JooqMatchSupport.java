package br.com.anderson.chat.shared.persistence;

import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public final class JooqMatchSupport {

    private JooqMatchSupport() {
    }

    public static Condition match(Field<String> field, @Nullable String value, @Nullable StringMatchModeEnum mode) {
        Objects.requireNonNull(field, "field");
        if (value == null || value.isBlank()) {
            return DSL.noCondition();
        }

        String term = value.strip();
        StringMatchModeEnum effective = mode == null ? StringMatchModeEnum.EXACT : mode;

        return switch (effective) {
            case EXACT -> field.equalIgnoreCase(term);
            case STARTS_WITH -> field.startsWithIgnoreCase(term);
            case ENDS_WITH -> field.endsWithIgnoreCase(term);
            case CONTAINS -> field.containsIgnoreCase(term);
        };
    }

    public static Condition presence(Field<?> field, @Nullable Boolean present) {
        Objects.requireNonNull(field, "field");
        if (present == null) {
            return DSL.noCondition();
        }
        return present ? field.isNotNull() : field.isNull();
    }
}