package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RemovePasskeyCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RemovePasskeyUseCase extends UseCase<RemovePasskeyCommand, Void> {
}