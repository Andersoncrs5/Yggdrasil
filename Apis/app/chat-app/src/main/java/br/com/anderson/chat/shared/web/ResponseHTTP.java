package br.com.anderson.chat.shared.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ResponseHTTP", description = "Global standard uniform api transactional envelope wrapper")
public record ResponseHTTP<T>(

        @Schema(description = "The core contextual dynamic data model payload. Omitted from structural payload if null.", nullable = true)
        @Nullable T data,

        @NotBlank
        @Schema(description = "A user-friendly, descriptive semantic message or business result summary string", requiredMode = Schema.RequiredMode.REQUIRED, example = "Operation executed successfully")
        String message,

        @NotBlank
        @Schema(description = "Unique core identifier generated for microservices observability tracing and debugging logs", requiredMode = Schema.RequiredMode.REQUIRED, example = "b58f89e4-39fa-47cb-bc68-bc238ef1284d")
        String traceId,

        @NotNull
        @Schema(description = "The architectural payload data schema contract structure version layout integer", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        Integer version,

        @NotNull
        @Schema(description = "The operation boolean status marker. True for business success, False for operational issues/failures", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        boolean status,

        @NotNull
        @Schema(description = "The exact high-precision ISO-8601 server clock datetime marker string when the response frame was generated", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-07-02T15:47:28.123-03:00")
        OffsetDateTime timestamp,

        @Schema(description = "Field validation errors. Omitted when there are none.", nullable = true)
        @Nullable LinkedHashMap<String, List<String>> errors
) {

    private static final int DEFAULT_VERSION = 1;

    public static <T> ResponseHTTP<T> success(@Nullable T data, String message) {
        return new ResponseHTTP<>(data, message, randomTraceId(), DEFAULT_VERSION, true, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> success(String message, String traceId) {
        return new ResponseHTTP<>(null, message, traceId, DEFAULT_VERSION, true, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> success(@Nullable T data, String message, String traceId) {
        return new ResponseHTTP<>(data, message, traceId, DEFAULT_VERSION, true, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> success(@Nullable T data, String message, int version) {
        return new ResponseHTTP<>(data, message, randomTraceId(), version, true, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> error(String message) {
        return new ResponseHTTP<>(null, message, randomTraceId(), DEFAULT_VERSION, false, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> error(String message, String traceId) {
        return new ResponseHTTP<>(null, message, traceId, DEFAULT_VERSION, false, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> error(@Nullable T value, String message, String traceId) {
        return new ResponseHTTP<>(value, message, traceId, DEFAULT_VERSION, false, OffsetDateTime.now(), null);
    }

    public static <T> ResponseHTTP<T> error(String message, String traceId, @Nullable Map<String, List<String>> errors) {
        LinkedHashMap<String, List<String>> copy = errors == null || errors.isEmpty() ? null : new LinkedHashMap<>(errors);
        return new ResponseHTTP<>(null, message, traceId, DEFAULT_VERSION, false, OffsetDateTime.now(), copy);
    }

    private static String randomTraceId() {
        return UUID.randomUUID().toString();
    }
}