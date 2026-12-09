package br.com.anderson.chat.modules.identity.application.commands.permission;

import br.com.anderson.chat.modules.identity.application.dto.permission.request.UpdatePermissionDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record UpdatePermissionCommand(
        @NonNull UUID id,
        @NonNull UpdatePermissionDTO dto
) implements ICommand {
}