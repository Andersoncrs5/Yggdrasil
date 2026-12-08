package br.com.anderson.chat.shared.contracts.bootstraps;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import br.com.anderson.chat.shared.result.Result;

public interface Bootstrap<C extends ICommand, R> {

    Result<R> bootstrap(C command);
}