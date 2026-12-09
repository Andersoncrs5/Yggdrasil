package br.com.anderson.chat.modules.identity.application.commands.device;

import br.com.anderson.chat.modules.identity.application.dto.device.filter.DeviceFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindAllDevicesCommand(
        @NonNull DeviceFilterDTO dto
) implements ICommand {
}