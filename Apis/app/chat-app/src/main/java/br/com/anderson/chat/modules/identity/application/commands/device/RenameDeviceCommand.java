package br.com.anderson.chat.modules.identity.application.commands.device;

import br.com.anderson.chat.modules.identity.application.dto.device.request.RenameDeviceDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record RenameDeviceCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId,
        @NonNull RenameDeviceDTO dto
) implements ICommand {
}