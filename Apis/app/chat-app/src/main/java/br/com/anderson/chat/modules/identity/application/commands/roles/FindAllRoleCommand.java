package br.com.anderson.chat.modules.identity.application.commands.roles;

import br.com.anderson.chat.modules.identity.application.dto.role.filter.RoleFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindAllRoleCommand(
        @NonNull RoleFilterDTO dto
) implements ICommand {
}