package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindRefreshTokenByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindRefreshTokenByIdUseCase extends UseCase<FindRefreshTokenByIdCommand, RefreshTokenDTO> {
}