package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeDeviceCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RevokeDeviceUseCase extends UseCase<RevokeDeviceCommand, Void> {
}