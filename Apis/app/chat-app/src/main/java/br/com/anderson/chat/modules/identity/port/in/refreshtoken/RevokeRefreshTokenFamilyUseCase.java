package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RevokeRefreshTokenFamilyCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RevokeRefreshTokenFamilyUseCase extends UseCase<RevokeRefreshTokenFamilyCommand, Integer> {
}