package br.com.anderson.chat.shared.persistence;

import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.result.Result;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.SortField;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class JooqFilterSupport {

    private JooqFilterSupport() {
    }

    /** Colunas de auditoria presentes em todas as tabelas. */
    public record BaseFields(
            Field<UUID> id,
            Field<Long> version,
            Field<OffsetDateTime> createdAt,
            Field<OffsetDateTime> updatedAt,
            Field<OffsetDateTime> deletedAt) {

        public BaseFields {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
            Objects.requireNonNull(deletedAt, "deletedAt");
        }
    }

    // ---------------------------------------------------------------------------------
    // WHERE
    // ---------------------------------------------------------------------------------

    public static Condition baseConditions(FilterBaseDTO filter, BaseFields fields) {
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(fields, "fields");

        Condition condition = DSL.noCondition();

        UUID id = filter.getId();
        if (id != null) {
            condition = condition.and(fields.id().eq(id));
        }

        condition = condition
                .and(range(fields.version(), filter.getVersionMin(), filter.getVersionMax()))
                .and(range(fields.createdAt(), filter.getCreatedAtMin(), filter.getCreatedAtMax()))
                .and(range(fields.updatedAt(), filter.getUpdatedAtMin(), filter.getUpdatedAtMax()))
                .and(range(fields.deletedAt(), filter.getDeletedAtMin(), filter.getDeletedAtMax()));

        return condition.and(switch (filter.getDeleted()) {
            case ACTIVE_ONLY -> fields.deletedAt().isNull();
            case DELETED_ONLY -> fields.deletedAt().isNotNull();
            case ALL -> DSL.noCondition();
        });
    }

    /** min e max inclusivos; null = sem limite. */
    public static <T> Condition range(Field<T> field, @Nullable T min, @Nullable T max) {
        Condition condition = DSL.noCondition();
        if (min != null) {
            condition = condition.and(field.ge(min));
        }
        if (max != null) {
            condition = condition.and(field.le(max));
        }
        return condition;
    }

    // ---------------------------------------------------------------------------------
    // ORDER BY
    // ---------------------------------------------------------------------------------

    /**
     * @param sortable    whitelist do módulo: propriedade da API -> coluna (ex.: "createdAt" -> USERS.CREATED_AT)
     * @param defaultSort usada quando o filtro não pede ordenação
     * @param tieBreaker  desempate para paginação estável (normalmente o id); sempre acrescentado no fim
     * @return validação 400 se alguma propriedade não estiver na whitelist
     */
    public static Result<List<SortField<?>>> sortFields(FilterBaseDTO filter,
                                                        Map<String, Field<?>> sortable,
                                                        SortOrder defaultSort,
                                                        Field<?> tieBreaker) {
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(sortable, "sortable");
        Objects.requireNonNull(defaultSort, "defaultSort");
        Objects.requireNonNull(tieBreaker, "tieBreaker");

        List<SortOrder> requested = filter.getSortOrders();
        List<SortOrder> orders = requested.isEmpty() ? List.of(defaultSort) : requested;

        var result = new ArrayList<SortField<?>>(orders.size() + 1);
        var unknown = new ArrayList<String>();
        boolean tieBreakerIncluded = false;

        for (SortOrder order : orders) {
            Field<?> field = sortable.get(order.property());
            if (field == null) {
                unknown.add("unknown sort property: " + order.property());
                continue;
            }
            if (field.equals(tieBreaker)) {
                tieBreakerIncluded = true;
            }
            result.add(order.isAscending() ? field.asc() : field.desc());
        }

        if (!unknown.isEmpty()) {
            return Result.validation(Map.of("sort", unknown));
        }
        if (!tieBreakerIncluded) {
            result.add(tieBreaker.asc());
        }
        return Result.ok(List.copyOf(result));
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
}