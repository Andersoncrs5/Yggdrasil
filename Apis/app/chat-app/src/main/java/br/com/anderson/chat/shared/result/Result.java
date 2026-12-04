package br.com.anderson.chat.shared.result;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

public final class Result<T> {

    private static final String VALIDATION_FAILED = "Validation failed";

    private final @Nullable T value;
    private final List<String> errors;
    private final Map<String, List<String>> validationErrors;
    private final int status;

    private Result(@Nullable T value, List<String> errors, Map<String, List<String>> validationErrors, int status) {
        Objects.requireNonNull(errors, "errors");
        Objects.requireNonNull(validationErrors, "validationErrors");

        if (status < 100 || status > 599) {
            throw new IllegalArgumentException("Invalid HTTP status: " + status);
        }

        boolean failure = status >= 400;

        if (failure && errors.isEmpty()) {
            throw new IllegalArgumentException("Failure (status " + status + ") requires at least one error");
        }
        if (!failure && (!errors.isEmpty() || !validationErrors.isEmpty())) {
            throw new IllegalArgumentException("Success (status " + status + ") cannot have errors");
        }

        this.value = value;
        this.errors = List.copyOf(errors);
        this.validationErrors = copy(validationErrors);
        this.status = status;
    }

    // ---------------------------------------------------------------------------------
    // Sucesso
    // ---------------------------------------------------------------------------------

    public static <T> Result<T> ok() {
        return new Result<>(null, List.of(), Map.of(), 200);
    }

    public static <T> Result<T> ok(T value) {
        return new Result<>(value, List.of(), Map.of(), 200);
    }

    public static <T> Result<T> created(T value) {
        return new Result<>(value, List.of(), Map.of(), 201);
    }

    public static <T> Result<T> noContent() {
        return new Result<>(null, List.of(), Map.of(), 204);
    }

    public static <T> Result<T> success(@Nullable T value) {
        return new Result<>(value, List.of(), Map.of(), 200);
    }

    public static <T> Result<T> success(@Nullable T value, int status) {
        return new Result<>(value, List.of(), Map.of(), status);
    }

    public static <T> Result<T> success(int status) {
        return new Result<>(null, List.of(), Map.of(), status);
    }

    // ---------------------------------------------------------------------------------
    // Falha
    // ---------------------------------------------------------------------------------

    public static <T> Result<T> badRequest(String error) {
        return failure(error, 400);
    }

    public static <T> Result<T> unauthorized(String error) {
        return failure(error, 401);
    }

    public static <T> Result<T> forbidden(String error) {
        return failure(error, 403);
    }

    public static <T> Result<T> notFound(String error) {
        return failure(error, 404);
    }

    public static <T> Result<T> conflict(String error) {
        return failure(error, 409);
    }

    public static <T> Result<T> unprocessable(String error) {
        return failure(error, 422);
    }

    public static <T> Result<T> tooManyRequests(String error) {
        return failure(error, 429);
    }

    /** Erros por campo. Ex.: {"phone": ["is required"], "name": ["is too long"]}. */
    public static <T> Result<T> validation(Map<String, List<String>> validationErrors) {
        if (validationErrors.isEmpty()) {
            throw new IllegalArgumentException("validationErrors cannot be empty");
        }
        return new Result<>(null, List.of(VALIDATION_FAILED), validationErrors, 400);
    }

    public static <T> Result<T> failure(String error, int status) {
        Objects.requireNonNull(error, "error");
        return new Result<>(null, List.of(error), Map.of(), status);
    }

    public static <T> Result<T> failure(List<String> errors, int status) {
        return new Result<>(null, errors, Map.of(), status);
    }

    /** Reaproveita a falha de outro Result, mesmo com tipo diferente. */
    public static <T> Result<T> failure(Result<?> other) {
        return other.propagate();
    }

    // ---------------------------------------------------------------------------------
    // Operações
    // ---------------------------------------------------------------------------------

    /**
     * Converte esta FALHA para outro tipo, mantendo erros e status.
     * Ex.: {@code if (user.isFailure()) return user.propagate();}
     */
    public <U> Result<U> propagate() {
        if (isSuccess()) {
            throw new IllegalStateException("Cannot propagate a successful Result");
        }
        return new Result<>(null, errors, validationErrors, status);
    }

    /** Transforma o valor em caso de sucesso (mantém o status); falhas passam adiante. */
    public <U> Result<U> map(Function<? super T, ? extends U> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        if (isFailure()) {
            return propagate();
        }
        T current = value;
        U mapped = current == null ? null : mapper.apply(current);
        return new Result<>(mapped, List.of(), Map.of(), status);
    }

    // ---------------------------------------------------------------------------------
    // Leitura
    // ---------------------------------------------------------------------------------

    public @Nullable T getData() {
        return value;
    }

    /** Valor garantidamente presente; use depois de checar isSuccess(). */
    public T requireData() {
        if (isFailure()) {
            throw new IllegalStateException("Result is a failure: " + errors);
        }
        T current = value;
        if (current == null) {
            throw new IllegalStateException("Result has no data (status " + status + ")");
        }
        return current;
    }

    public List<String> getErrors() {
        return errors;
    }

    public Map<String, List<String>> getValidationErrors() {
        return validationErrors;
    }

    public int getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status < 400;
    }

    public boolean isFailure() {
        return !isSuccess();
    }

    public boolean hasValidationErrors() {
        return !validationErrors.isEmpty();
    }

    /** Primeira mensagem de erro, ou "" em caso de sucesso. */
    public String getFirstError() {
        return errors.isEmpty() ? "" : errors.getFirst();
    }

    @Override
    public String toString() {
        return isSuccess()
                ? "Result[success, status=" + status + "]"
                : "Result[failure, status=" + status + ", errors=" + errors + ", validationErrors=" + validationErrors + "]";
    }

    private static Map<String, List<String>> copy(Map<String, List<String>> source) {
        if (source.isEmpty()) {
            return Map.of();
        }
        var copy = new LinkedHashMap<String, List<String>>();
        source.forEach((field, messages) -> copy.put(
                Objects.requireNonNull(field, "field"),
                List.copyOf(Objects.requireNonNull(messages, "messages"))));
        return Collections.unmodifiableMap(copy);
    }
}