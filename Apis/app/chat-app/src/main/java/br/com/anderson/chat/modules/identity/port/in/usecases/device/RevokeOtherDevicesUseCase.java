package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeOtherDevicesCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RevokeOtherDevicesUseCase extends UseCase<RevokeOtherDevicesCommand, Integer> {
}