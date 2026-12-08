package br.com.anderson.chat.shared.contracts.usecases;


import br.com.anderson.chat.shared.contracts.commands.ICommand;
import br.com.anderson.chat.shared.result.Result;
import org.jspecify.annotations.NonNull;

public interface UseCase<C extends ICommand, R> {

    @NonNull Result<R> execute(C command);
}