package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.ClearPushTokenCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ClearPushTokenUseCase extends UseCase<ClearPushTokenCommand, Void> {
}