package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindUserByWebauthnUserHandleCommand(
        byte @NonNull [] userHandle
) implements ICommand {

    public FindUserByWebauthnUserHandleCommand {
        userHandle = userHandle.clone();
    }

    @Override
    public byte @NonNull [] userHandle() {
        return userHandle.clone();
    }
}