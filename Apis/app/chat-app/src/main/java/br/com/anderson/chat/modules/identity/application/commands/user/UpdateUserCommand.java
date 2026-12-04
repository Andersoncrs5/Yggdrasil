package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.modules.identity.application.dto.user.request.UpdateUserDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record UpdateUserCommand(
        @NonNull UUID id,
        @NonNull UpdateUserDTO dto
) implements ICommand {
}