package br.com.anderson.chat.shared.result;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ResultTest {

    @Test
    void okComValorESucesso() {
        Result<String> result = Result.ok("oi");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData()).isEqualTo("oi");
        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getFirstError()).isEmpty();
    }

    @Test
    void createdENoContentTemOStatusCerto() {
        assertThat(Result.created("x").getStatus()).isEqualTo(201);
        assertThat(Result.noContent().getStatus()).isEqualTo(204);
        assertThat(Result.noContent().getData()).isNull();
    }

    @Test
    void fabricasDeFalhaTemStatusEMensagem() {
        assertThat(Result.badRequest("a").getStatus()).isEqualTo(400);
        assertThat(Result.unauthorized("a").getStatus()).isEqualTo(401);
        assertThat(Result.forbidden("a").getStatus()).isEqualTo(403);
        assertThat(Result.notFound("a").getStatus()).isEqualTo(404);
        assertThat(Result.conflict("a").getStatus()).isEqualTo(409);
        assertThat(Result.unprocessable("a").getStatus()).isEqualTo(422);
        assertThat(Result.tooManyRequests("a").getStatus()).isEqualTo(429);
        assertThat(Result.notFound("Conversation not found").getFirstError()).isEqualTo("Conversation not found");
    }

    @Test
    void falhaSemErroNaoEPermitida() {
        assertThatThrownBy(() -> Result.failure(List.of(), 400))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requires at least one error");
    }

    @Test
    void sucessoComErroNaoEPermitido() {
        assertThatThrownBy(() -> Result.failure("erro", 200))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot have errors");
    }

    @Test
    void statusInvalidoNaoEPermitido() {
        assertThatThrownBy(() -> Result.success(42))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validationGuardaErrosPorCampo() {
        Result<String> result = Result.validation(Map.of("phone", List.of("is required")));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.hasValidationErrors()).isTrue();
        assertThat(result.getValidationErrors()).containsEntry("phone", List.of("is required"));
        assertThat(result.getFirstError()).isEqualTo("Validation failed");
    }

    @Test
    void propagateConverteFalhaParaOutroTipoMantendoTudo() {
        Result<String> original = Result.validation(Map.of("name", List.of("is too long")));

        Result<Integer> propagated = original.propagate();
        Result<Long> viaFactory = Result.failure(original);

        assertThat(propagated.getStatus()).isEqualTo(400);
        assertThat(propagated.getValidationErrors()).containsEntry("name", List.of("is too long"));
        assertThat(viaFactory.getErrors()).isEqualTo(original.getErrors());
    }

    @Test
    void propagateDeSucessoLancaExcecao() {
        assertThatThrownBy(() -> Result.ok("x").propagate())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void mapTransformaSucessoEMantemStatus() {
        Result<Integer> result = Result.created("abc").map(String::length);

        assertThat(result.getData()).isEqualTo(3);
        assertThat(result.getStatus()).isEqualTo(201);
    }

    @Test
    void mapEmFalhaNaoChamaAFuncao() {
        Result<Integer> result = Result.<String>notFound("not found")
                .map(s -> { throw new AssertionError("não deveria executar"); });

        assertThat(result.getStatus()).isEqualTo(404);
    }

    @Test
    void mapComValorNuloMantemNulo() {
        Result<Integer> result = Result.<String>noContent().map(String::length);

        assertThat(result.getData()).isNull();
        assertThat(result.getStatus()).isEqualTo(204);
    }

    @Test
    void requireDataDevolveValorOuLanca() {
        assertThat(Result.ok("x").requireData()).isEqualTo("x");
        assertThatThrownBy(() -> Result.noContent().requireData()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Result.notFound("x").requireData()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void errosSaoCopiadosEImutaveis() {
        var errors = new ArrayList<>(List.of("a"));
        Result<String> result = Result.failure(errors, 400);

        errors.add("b");

        assertThat(result.getErrors()).containsExactly("a");
        assertThatThrownBy(() -> result.getErrors().add("c")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> Result.validation(Map.of("f", List.of("x"))).getValidationErrors().put("g", List.of()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void toStringNaoExpoeOValor() {
        assertThat(Result.ok("+5586999999999").toString()).doesNotContain("+5586999999999");
    }
}