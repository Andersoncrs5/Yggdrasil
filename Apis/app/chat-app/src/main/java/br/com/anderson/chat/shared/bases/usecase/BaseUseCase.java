package br.com.anderson.chat.shared.bases.usecase;

import br.com.anderson.chat.shared.database.DatabaseConstraintHandler;
import br.com.anderson.chat.shared.exceptions.InternalServerErrorException;
import br.com.anderson.chat.shared.result.Result;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public abstract class BaseUseCase<T> {

    protected Map<String, Supplier<Result<T>>> getConstraintHandlers() {
        return Collections.emptyMap();
    }

    protected Result<T> executeSafely(Supplier<Result<T>> action) {
        try {
            return action.get();
        } catch (DataIntegrityViolationException e) {
            return handleConstraintException(e);
        } catch (Exception e) {
            throw new InternalServerErrorException(e.getMessage(), e);
        }
    }

    protected Optional<Result<T>> validate(boolean condition, Supplier<Result<T>> failureResult) {
        if (!condition) {
            return Optional.of(failureResult.get());
        }
        return Optional.empty();
    }

    protected Result<T> resultFromOptional(Optional<T> optional, String notFoundMessage) {
        return optional.map(Result::success)
                .orElseGet(() -> Result.notFound(notFoundMessage));
    }

    protected Result<T> handleConstraintException(DataIntegrityViolationException e) {
        String message = e.getCause() != null &&
                e.getCause().getMessage() != null
                ? e.getCause().getMessage()
                : e.getMessage();

        if (message != null) {
            String lowerMessage = message.toLowerCase();

            for (var entry : getConstraintHandlers().entrySet()) {
                if (lowerMessage.contains(entry.getKey().toLowerCase())) {
                    return entry.getValue().get();
                }
            }
        }

        return DatabaseConstraintHandler.handle(e);
    }

    protected Result<T> handleConstraintException(
            DataIntegrityViolationException e,
            Map<String, Supplier<Result<T>>> customHandlers
    ) {
        String message = e.getCause() != null &&
                e.getCause().getMessage() != null
                ? e.getCause().getMessage()
                : e.getMessage();

        if (message != null && customHandlers != null) {
            String lowerMessage = message.toLowerCase();

            for (var entry : customHandlers.entrySet()) {
                if (lowerMessage.contains(entry.getKey().toLowerCase())) {
                    return entry.getValue().get();
                }
            }
        }

        return handleConstraintException(e);
    }
}