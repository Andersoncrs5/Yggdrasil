package br.com.anderson.chat.modules.identity.application.commands.refreshtoken;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;

public record RefreshSessionCommand(
        @NonNull String refreshToken,
        @NonNull Optional<String> appVersion
) implements ICommand {

    public RefreshSessionCommand {
        Objects.requireNonNull(refreshToken, "refreshToken");
        Objects.requireNonNull(appVersion, "appVersion");
    }

    @Override
    public String toString() {
        return "RefreshSessionCommand[appVersion=" + appVersion + "]";
    }
}