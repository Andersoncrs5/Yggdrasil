package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.modules.identity.application.dto.user.request.CreateUserDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record CreateUserCommand(
        @NonNull CreateUserDTO dto
) implements ICommand {
}