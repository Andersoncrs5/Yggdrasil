package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeAllDevicesOfUserCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RevokeAllDevicesOfUserUseCase extends UseCase<RevokeAllDevicesOfUserCommand, Integer> {
}