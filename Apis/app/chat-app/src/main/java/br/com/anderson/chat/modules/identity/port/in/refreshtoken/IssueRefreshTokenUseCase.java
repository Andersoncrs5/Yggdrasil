package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.IssueRefreshTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.IssuedRefreshToken;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface IssueRefreshTokenUseCase extends UseCase<IssueRefreshTokenCommand, IssuedRefreshToken> {
}