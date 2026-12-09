package br.com.anderson.chat.modules.identity.application.commands.permission;

import br.com.anderson.chat.modules.identity.application.dto.permission.request.CreatePermissionDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record CreatePermissionCommand(
        @NonNull CreatePermissionDTO dto,
        @NonNull UUID createdBy
) implements ICommand {
}