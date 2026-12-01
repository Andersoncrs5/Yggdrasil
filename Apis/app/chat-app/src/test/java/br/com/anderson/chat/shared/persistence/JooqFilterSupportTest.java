package br.com.anderson.chat.shared.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.anderson.chat.shared.bases.filter.enums.DeletedFilterEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.result.Result;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.SQLDialect;
import org.jooq.SortField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.junit.jupiter.api.Test;

class JooqFilterSupportTest {

    private static final DSLContext DSL_CTX = DSL.using(SQLDialect.POSTGRES);

    private static final Field<UUID> ID = DSL.field(DSL.name("id"), SQLDataType.UUID);
    private static final Field<Long> VERSION = DSL.field(DSL.name("version"), SQLDataType.BIGINT);
    private static final Field<OffsetDateTime> CREATED_AT = DSL.field(DSL.name("created_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<OffsetDateTime> UPDATED_AT = DSL.field(DSL.name("updated_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<OffsetDateTime> DELETED_AT = DSL.field(DSL.name("deleted_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);

    private static final JooqFilterSupport.BaseFields BASE =
            new JooqFilterSupport.BaseFields(ID, VERSION, CREATED_AT, UPDATED_AT, DELETED_AT);

    private static final Map<String, Field<?>> SORTABLE = Map.of("createdAt", CREATED_AT, "id", ID);

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);

    private static String sql(org.jooq.QueryPart part) {
        return DSL_CTX.renderInlined(part);
    }

    @Test
    void padraoFiltraSoAtivos() {
        String where = sql(JooqFilterSupport.baseConditions(FilterBaseDTO.builder().build(), BASE));

        assertThat(where).containsIgnoringCase("\"deleted_at\" is null");
    }

    @Test
    void deletedOnlyEAll() {
        String deletedOnly = sql(JooqFilterSupport.baseConditions(
                FilterBaseDTO.builder().deleted(DeletedFilterEnum.DELETED_ONLY).build(), BASE));
        String all = sql(JooqFilterSupport.baseConditions(
                FilterBaseDTO.builder().deleted(DeletedFilterEnum.ALL).build(), BASE));

        assertThat(deletedOnly).containsIgnoringCase("\"deleted_at\" is not null");
        assertThat(all).doesNotContainIgnoringCase("deleted_at");
    }

    @Test
    void intervalosViramMaiorIgualEMenorIgual() {
        FilterBaseDTO filter = FilterBaseDTO.builder()
                .createdAtMin(T0).createdAtMax(T0.plusDays(1))
                .versionMin(2L)
                .build();

        String where = sql(JooqFilterSupport.baseConditions(filter, BASE));

        assertThat(where).contains("\"created_at\" >=", "\"created_at\" <=", "\"version\" >= 2");
    }

    @Test
    void ordenacaoPadraoComDesempatePorId() {
        Result<List<SortField<?>>> result = JooqFilterSupport.sortFields(
                FilterBaseDTO.builder().build(), SORTABLE, SortOrder.desc("createdAt"), ID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).hasSize(2);
        assertThat(sql(result.requireData().get(0))).containsIgnoringCase("\"created_at\" desc");
        assertThat(sql(result.requireData().get(1))).containsIgnoringCase("\"id\" asc");
    }

    @Test
    void naoDuplicaDesempateQuandoJaOrdenaPorId() {
        Result<List<SortField<?>>> result = JooqFilterSupport.sortFields(
                FilterBaseDTO.builder().sort(List.of("id,desc")).build(), SORTABLE, SortOrder.desc("createdAt"), ID);

        assertThat(result.requireData()).hasSize(1);
    }

    @Test
    void propriedadeForaDaWhitelistViraErroDeValidacao() {
        Result<List<SortField<?>>> result = JooqFilterSupport.sortFields(
                FilterBaseDTO.builder().sort(List.of("passwordHash")).build(), SORTABLE, SortOrder.desc("createdAt"), ID);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getValidationErrors()).containsKey("sort");
    }
}