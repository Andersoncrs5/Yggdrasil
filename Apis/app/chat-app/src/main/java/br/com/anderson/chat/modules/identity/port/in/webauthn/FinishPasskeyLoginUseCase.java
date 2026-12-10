package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyLoginCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FinishPasskeyLoginUseCase extends UseCase<FinishPasskeyLoginCommand, AuthTokensDTO> {
}