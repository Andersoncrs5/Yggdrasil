package br.com.anderson.chat.modules.identity.application.commands.roles;

import br.com.anderson.chat.modules.identity.application.dto.role.request.UpdateRoleDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record UpdateRoleCommand(
        @NonNull UUID id,
        @NonNull UpdateRoleDTO dto
) implements ICommand {
}