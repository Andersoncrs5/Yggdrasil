package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.modules.identity.application.dto.user.filter.UserFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindAllUserCommand(
        @NonNull UserFilterDTO dto
) implements ICommand {
}