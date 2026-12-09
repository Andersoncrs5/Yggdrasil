package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindAllRefreshTokensCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;


public interface FindAllRefreshTokensUseCase extends UseCase<FindAllRefreshTokensCommand, Page<RefreshTokenDTO>> {
}