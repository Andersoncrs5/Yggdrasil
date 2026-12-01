package br.com.anderson.chat.shared.database;

import br.com.anderson.chat.shared.database.DatabaseErrorUtils.SqlError;
import br.com.anderson.chat.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

public final class DatabaseConstraintHandler {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConstraintHandler.class);

    private static final String NOT_NULL_VIOLATION = "23502";
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String CHECK_VIOLATION = "23514";
    private static final String STRING_DATA_RIGHT_TRUNCATION = "22001";
    private static final String NUMERIC_VALUE_OUT_OF_RANGE = "22003";
    private static final String INVALID_DATETIME_FORMAT = "22007";
    private static final String INVALID_TEXT_REPRESENTATION = "22P02";

    private static final String UNKNOWN_FIELD = "unknown";

    private DatabaseConstraintHandler() {
    }

    public static <T> Result<T> handle(DataIntegrityViolationException e) {
        return handle(e, Map.of());
    }

    /**
     * @param constraintMessages mensagens específicas por nome de constraint, definidas pelo módulo dono da tabela
     *                           (ex.: unique de telefone -> "Phone already registered")
     * @throws DataIntegrityViolationException
     */
    public static <T> Result<T> handle(DataIntegrityViolationException e, Map<String, String> constraintMessages) {
        SqlError error = DatabaseErrorUtils.extract(e);
        String state = error.sqlState() == null ? "" : error.sqlState();

        String constraint = error.constraint();
        if (constraint != null) {
            String custom = constraintMessages.get(constraint);
            if (custom != null) {
                return Result.failure(custom, statusFor(state));
            }
        }

        return switch (state) {
            case UNIQUE_VIOLATION -> {
                log.debug("Unique violation constraint={} table={}", constraint, error.table());
                yield Result.conflict("A record with this unique value already exists");
            }
            case FOREIGN_KEY_VIOLATION -> handleForeignKey(error);
            case NOT_NULL_VIOLATION -> {
                log.warn("Not-null violation reached the database column={} table={}", error.column(), error.table());
                yield Result.validation(Map.of(fieldOf(error), List.of("is required")));
            }
            case STRING_DATA_RIGHT_TRUNCATION -> {
                log.warn("Value too long reached the database column={} table={}", error.column(), error.table());
                yield Result.validation(Map.of(fieldOf(error), List.of("exceeds the allowed size")));
            }
            case CHECK_VIOLATION -> {
                log.warn("Check violation constraint={} table={}", constraint, error.table());
                yield Result.badRequest("Operation violated database validation rules");
            }
            case NUMERIC_VALUE_OUT_OF_RANGE, INVALID_DATETIME_FORMAT, INVALID_TEXT_REPRESENTATION -> {
                log.warn("Invalid value reached the database sqlState={} column={}", state, error.column());
                yield Result.badRequest("Invalid data format or value out of allowed range");
            }
            default -> {
                log.error("Unmapped integrity violation sqlState={} constraint={} table={}", state, constraint, error.table(), e);
                throw e;
            }
        };
    }

    private static <T> Result<T> handleForeignKey(SqlError error) {
        String detail = error.detail();

        if (detail != null && detail.contains("is still referenced")) {
            log.debug("FK violation: resource in use constraint={}", error.constraint());
            return Result.conflict("Resource is currently in use");
        }
        if (detail != null && detail.contains("is not present")) {
            log.debug("FK violation: referenced resource missing constraint={}", error.constraint());
            return Result.notFound("Referenced resource does not exist");
        }

        log.warn("FK violation without recognizable detail constraint={} table={}", error.constraint(), error.table());
        return Result.conflict("Referenced resource does not exist or is currently in use");
    }

    private static int statusFor(String sqlState) {
        return switch (sqlState) {
            case UNIQUE_VIOLATION, FOREIGN_KEY_VIOLATION -> 409;
            default -> 400;
        };
    }

    private static String fieldOf(SqlError error) {
        return error.column() == null ? UNKNOWN_FIELD : error.column();
    }
}