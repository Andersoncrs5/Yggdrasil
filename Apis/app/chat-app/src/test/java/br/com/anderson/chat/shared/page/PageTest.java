package br.com.anderson.chat.shared.page;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import org.junit.jupiter.api.Test;

class PageTest {

    @Test
    void calculaMetadadosDaPrimeiraPagina() {
        Page<String> page = Page.of(List.of("a", "b"), 5, 0, 2);

        PageMetadata meta = page.page();
        assertThat(meta.totalPages()).isEqualTo(3);
        assertThat(meta.numberOfElements()).isEqualTo(2);
        assertThat(meta.first()).isTrue();
        assertThat(meta.last()).isFalse();
        assertThat(meta.hasNext()).isTrue();
        assertThat(meta.hasPrevious()).isFalse();
        assertThat(meta.empty()).isFalse();
    }

    @Test
    void ultimaPaginaIncompleta() {
        Page<String> page = Page.of(List.of("e"), 5, 2, 2);

        assertThat(page.page().last()).isTrue();
        assertThat(page.hasNext()).isFalse();
        assertThat(page.hasPrevious()).isTrue();
    }

    @Test
    void totalMultiploExatoDoTamanho() {
        assertThat(Page.of(List.of("a", "b"), 4, 1, 2).page().totalPages()).isEqualTo(2);
        assertThat(Page.of(List.of("a", "b"), 4, 1, 2).page().last()).isTrue();
    }

    @Test
    void paginaVazia() {
        Page<String> page = Page.empty(0, 20);

        assertThat(page.page().totalPages()).isZero();
        assertThat(page.page().first()).isTrue();
        assertThat(page.page().last()).isTrue();
        assertThat(page.page().empty()).isTrue();
        assertThat(page.hasContent()).isFalse();
    }

    @Test
    void paginaAlemDaUltimaEVaziaEMarcadaComoUltima() {
        Page<String> page = Page.of(List.of(), 5, 10, 2);

        assertThat(page.page().last()).isTrue();
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    void totalGrandeNaoPerdePrecisao() {
        Page<String> page = Page.of(List.of("a"), 4_000_000_001L, 0, 100);

        assertThat(page.page().totalPages()).isEqualTo(40_000_001);
    }

    @Test
    void mapConverteConteudoEMantemMetadados() {
        Page<String> page = Page.of(List.of("abc", "de"), 10, 1, 2, List.of(SortOrder.desc("createdAt")));

        Page<Integer> mapped = page.map(String::length);

        assertThat(mapped.content()).containsExactly(3, 2);
        assertThat(mapped.page()).isEqualTo(page.page());
    }

    @Test
    void conteudoEImutavelECopiado() {
        var source = new ArrayList<>(List.of("a"));
        Page<String> page = Page.of(source, 1, 0, 10);

        source.add("b");

        assertThat(page.content()).containsExactly("a");
        assertThatThrownBy(() -> page.content().add("c")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void usaPaginaTamanhoEOrdenacaoDoFiltro() {
        FilterBaseDTO filter = FilterBaseDTO.builder().page(1).size(2).sort(List.of("createdAt,desc")).build();

        Page<String> page = Page.of(List.of("c", "d"), 6, filter);

        assertThat(page.page().number()).isEqualTo(1);
        assertThat(page.page().size()).isEqualTo(2);
        assertThat(page.page().sort()).containsExactly(SortOrder.desc("createdAt"));
    }

    @Test
    void rejeitaValoresInvalidos() {
        assertThatThrownBy(() -> Page.of(List.of(), 0, -1, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Page.of(List.of(), 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Page.of(List.of("a", "b", "c"), 3, 0, 2)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sortParse() {
        assertThat(SortOrder.parse("createdAt")).isEqualTo(SortOrder.asc("createdAt"));
        assertThat(SortOrder.parse("createdAt,DESC")).isEqualTo(SortOrder.desc("createdAt"));
        assertThatThrownBy(() -> SortOrder.parse("createdAt,up")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SortOrder.parse("a,b,c")).isInstanceOf(IllegalArgumentException.class);
    }
}