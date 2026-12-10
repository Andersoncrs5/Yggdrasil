package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyRegistrationCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FinishPasskeyRegistrationUseCase extends UseCase<FinishPasskeyRegistrationCommand, PasskeyDTO> {
}