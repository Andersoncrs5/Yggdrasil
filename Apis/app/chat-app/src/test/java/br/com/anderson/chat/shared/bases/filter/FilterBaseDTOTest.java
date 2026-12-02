package br.com.anderson.chat.shared.bases.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import br.com.anderson.chat.shared.bases.filter.enums.DeletedFilterEnum;
import br.com.anderson.chat.shared.page.SortOrder;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FilterBaseDTOTest {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static Set<String> invalidProperties(FilterBaseDTO filter) {
        return validator.validate(filter).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void valoresPadrao() {
        FilterBaseDTO filter = FilterBaseDTO.builder().build();

        assertThat(filter.getPage()).isZero();
        assertThat(filter.getSize()).isEqualTo(20);
        assertThat(filter.getDeleted()).isEqualTo(DeletedFilterEnum.ACTIVE_ONLY);
        assertThat(filter.getSort()).isEmpty();
        assertThat(invalidProperties(filter)).isEmpty();
    }

    @Test
    void construtorVazioTambemAplicaOsPadroes() {
        FilterBaseDTO filter = new FilterBaseDTO();

        assertThat(filter.getSize()).isEqualTo(20);
        assertThat(filter.getDeleted()).isEqualTo(DeletedFilterEnum.ACTIVE_ONLY);
    }

    @Test
    void offsetEmLongSemEstouro() {
        FilterBaseDTO filter = FilterBaseDTO.builder().page(3).size(25).build();

        assertThat(filter.getOffset()).isEqualTo(75L);
    }

    @Test
    void limitesDePaginaETamanho() {
        assertThat(invalidProperties(FilterBaseDTO.builder().page(-1).build())).contains("page");
        assertThat(invalidProperties(FilterBaseDTO.builder().page(1001).build())).contains("page");
        assertThat(invalidProperties(FilterBaseDTO.builder().size(0).build())).contains("size");
        assertThat(invalidProperties(FilterBaseDTO.builder().size(101).build())).contains("size");
    }

    @Test
    void intervalosInvertidosSaoInvalidos() {
        FilterBaseDTO filter = FilterBaseDTO.builder()
                .createdAtMin(T0.plusDays(1)).createdAtMax(T0)
                .versionMin(5L).versionMax(1L)
                .build();

        assertThat(invalidProperties(filter)).contains("createdAtRangeValid", "versionRangeValid");
    }

    @Test
    void filtroPorDataDeExclusaoExigeIncluirApagados() {
        FilterBaseDTO soAtivos = FilterBaseDTO.builder().deletedAtMin(T0).build();
        FilterBaseDTO todos = FilterBaseDTO.builder().deletedAtMin(T0).deleted(DeletedFilterEnum.ALL).build();

        assertThat(invalidProperties(soAtivos)).contains("deletedAtFilterConsistent");
        assertThat(invalidProperties(todos)).isEmpty();
    }

    @Test
    void sortValidoEConvertido() {
        FilterBaseDTO filter = FilterBaseDTO.builder().sort(List.of("createdAt,desc", "displayName")).build();

        assertThat(invalidProperties(filter)).isEmpty();
        assertThat(filter.getSortOrders()).containsExactly(SortOrder.desc("createdAt"), SortOrder.asc("displayName"));
    }

    @Test
    void sortComFormatoInvalidoOuDemaisCriterios() {
        assertThat(invalidProperties(FilterBaseDTO.builder().sort(List.of("created_at; drop table users")).build()))
                .anyMatch(p -> p.startsWith("sort"));
        assertThat(invalidProperties(FilterBaseDTO.builder().sort(List.of("a", "b", "c", "d")).build()))
                .contains("sort");
    }
}