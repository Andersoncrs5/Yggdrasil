package br.com.anderson.chat.modules.identity.application.commands.refreshtoken;

import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter.RefreshTokenFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindAllRefreshTokensCommand(
        @NonNull RefreshTokenFilterDTO dto
) implements ICommand {
}