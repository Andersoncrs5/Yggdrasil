package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

public record StartPasskeyEnrollmentCommand(@NonNull String code) implements ICommand {

    public StartPasskeyEnrollmentCommand {
        Objects.requireNonNull(code, "code");
    }

    @Override
    public String toString() {
        return "StartPasskeyEnrollmentCommand[code=***]";
    }
}