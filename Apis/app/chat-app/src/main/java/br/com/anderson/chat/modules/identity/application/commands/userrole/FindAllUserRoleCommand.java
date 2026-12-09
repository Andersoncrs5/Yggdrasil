package br.com.anderson.chat.modules.identity.application.commands.userrole;

import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.UserRoleFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindAllUserRoleCommand(
        @NonNull UserRoleFilterDTO dto
) implements ICommand {
}