package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RefreshSessionCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RefreshSessionUseCase extends UseCase<RefreshSessionCommand, AuthTokensDTO> {
}