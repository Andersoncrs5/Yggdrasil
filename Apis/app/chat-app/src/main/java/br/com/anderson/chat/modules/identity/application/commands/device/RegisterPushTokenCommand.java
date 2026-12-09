package br.com.anderson.chat.modules.identity.application.commands.device;

import br.com.anderson.chat.modules.identity.application.dto.device.request.RegisterPushTokenDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record RegisterPushTokenCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId,
        @NonNull RegisterPushTokenDTO dto
) implements ICommand {
}