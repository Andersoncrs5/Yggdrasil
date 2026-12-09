package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.shared.contracts.usecases.NoCommandUseCase;

public interface PurgeExpiredRefreshTokensUseCase extends NoCommandUseCase<Integer> {
}