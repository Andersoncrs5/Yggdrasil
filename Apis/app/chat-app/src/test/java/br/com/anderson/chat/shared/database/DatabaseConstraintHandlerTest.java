package br.com.anderson.chat.shared.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.BatchUpdateException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

class DatabaseConstraintHandlerTest {

    private static DataIntegrityViolationException withState(String sqlState) {
        return new DataIntegrityViolationException("db error", new SQLException("message", sqlState));
    }

    private static DataIntegrityViolationException withServerMessage(String fields) {
        var psql = new PSQLException(new ServerErrorMessage(fields));
        return new DataIntegrityViolationException("db error", new RuntimeException("jOOQ wrapper", psql));
    }

    @Test
    void uniqueViraConflict() {
        Result<Object> result = DatabaseConstraintHandler.handle(withState("23505"));

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getFirstError()).isEqualTo("A record with this unique value already exists");
    }

    @Test
    void mensagemPorConstraintTemPrioridade() {
        var e = withServerMessage("SERROR\0C23505\0Mduplicate key\0nuq_example_phone\0tusers\0");

        Result<Object> result = DatabaseConstraintHandler.handle(e, Map.of("uq_example_phone", "Phone already registered"));

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getFirstError()).isEqualTo("Phone already registered");
    }

    @Test
    void notNullViraErroDeValidacaoNaColuna() {
        var e = withServerMessage("SERROR\0C23502\0Mnull value\0cdisplay_name\0tusers\0");

        Result<Object> result = DatabaseConstraintHandler.handle(e);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getValidationErrors()).containsEntry("display_name", List.of("is required"));
    }

    @Test
    void notNullSemColunaUsaUnknown() {
        Result<Object> result = DatabaseConstraintHandler.handle(withState("23502"));

        assertThat(result.getValidationErrors()).containsEntry("unknown", List.of("is required"));
    }

    @Test
    void fkComRegistroAindaReferenciadoViraConflict() {
        var e = withServerMessage("SERROR\0C23503\0Mfk violation\0DKey (id)=(1) is still referenced from table \"messages\".\0");

        Result<Object> result = DatabaseConstraintHandler.handle(e);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getFirstError()).isEqualTo("Resource is currently in use");
    }

    @Test
    void fkComReferenciaInexistenteViraNotFound() {
        var e = withServerMessage("SERROR\0C23503\0Mfk violation\0DKey (conversation_id)=(9) is not present in table \"conversations\".\0");

        Result<Object> result = DatabaseConstraintHandler.handle(e);

        assertThat(result.getStatus()).isEqualTo(404);
    }

    @Test
    void fkSemDetailViraConflictGenerico() {
        Result<Object> result = DatabaseConstraintHandler.handle(withState("23503"));

        assertThat(result.getStatus()).isEqualTo(409);
    }

    @Test
    void checkETextoLongoEFormatoInvalidoViramBadRequest() {
        assertThat(DatabaseConstraintHandler.handle(withState("23514")).getStatus()).isEqualTo(400);
        assertThat(DatabaseConstraintHandler.handle(withState("22001")).getStatus()).isEqualTo(400);
        assertThat(DatabaseConstraintHandler.handle(withState("22P02")).getStatus()).isEqualTo(400);
        assertThat(DatabaseConstraintHandler.handle(withState("22003")).getStatus()).isEqualTo(400);
    }

    @Test
    void sqlStateDesconhecidoRelancaAExcecao() {
        var e = withState("23P01");

        assertThatThrownBy(() -> DatabaseConstraintHandler.handle(e)).isSameAs(e);
    }

    @Test
    void semSqlExceptionNaCadeiaRelancaAExcecao() {
        var e = new DataIntegrityViolationException("sem causa");

        assertThatThrownBy(() -> DatabaseConstraintHandler.handle(e)).isSameAs(e);
    }

    @Test
    void encontraASqlExceptionDentroDeBatch() {
        var batch = new BatchUpdateException("batch", new int[0]);
        batch.setNextException(new SQLException("duplicate", "23505"));
        var e = new DataIntegrityViolationException("db error", batch);

        assertThat(DatabaseConstraintHandler.handle(e).getStatus()).isEqualTo(409);
    }
}