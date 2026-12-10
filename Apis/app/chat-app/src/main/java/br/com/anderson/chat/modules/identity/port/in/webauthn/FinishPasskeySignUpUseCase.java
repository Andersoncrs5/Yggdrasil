package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeySignUpCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FinishPasskeySignUpUseCase extends UseCase<FinishPasskeySignUpCommand, AuthTokensDTO> {
}