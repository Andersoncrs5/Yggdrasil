package br.com.anderson.chat.shared.contracts.usecases;

import br.com.anderson.chat.shared.contracts.commands.NoCommand;
import br.com.anderson.chat.shared.result.Result;
import org.jspecify.annotations.NonNull;

public interface NoCommandUseCase<R> extends UseCase<NoCommand, R> {

    Result<R> execute();

    @Override
    default @NonNull Result<R> execute(NoCommand command) {
        return execute();
    }
}