package br.com.anderson.chat.shared.database;

import org.jspecify.annotations.Nullable;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.BatchUpdateException;
import java.sql.SQLException;

public final class DatabaseErrorUtils {

    private static final int MAX_CAUSE_DEPTH = 20;

    private DatabaseErrorUtils() {
    }

    public record SqlError(
            @Nullable String sqlState,
            @Nullable String constraint,
            @Nullable String column,
            @Nullable String table,
            @Nullable String detail) {

        static SqlError empty() {
            return new SqlError(null, null, null, null, null);
        }
    }

    public static SqlError extract(Throwable throwable) {
        SQLException sql = findSqlException(throwable);
        if (sql == null) {
            return SqlError.empty();
        }

        if (sql instanceof PSQLException psql) {
            ServerErrorMessage server = psql.getServerErrorMessage();
            if (server != null) {
                return new SqlError(
                        sql.getSQLState(),
                        server.getConstraint(),
                        server.getColumn(),
                        server.getTable(),
                        server.getDetail());
            }
        }

        return new SqlError(sql.getSQLState(), null, null, null, null);
    }

    /** Primeira SQLException com SQLSTATE na cadeia de causas (inclui a próxima exceção de um batch). */
    static @Nullable SQLException findSqlException(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;

        while (current != null && depth++ < MAX_CAUSE_DEPTH) {
            if (current instanceof BatchUpdateException batch && batch.getNextException() != null) {
                current = batch.getNextException();
                continue;
            }
            if (current instanceof SQLException sql && sql.getSQLState() != null) {
                return sql;
            }
            current = current.getCause();
        }
        return null;
    }
}