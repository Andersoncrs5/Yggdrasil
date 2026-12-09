package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByUsernameCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.ExistsUserByUsernameUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExistsUserByUsernameService implements ExistsUserByUsernameUseCase {

    private final UserRepository userRepository;

    @Override
    public @NonNull Result<Boolean> execute(ExistsUserByUsernameCommand command) {
        String username = command.username() == null ? "" : command.username().strip().toLowerCase(Locale.ROOT);

        if (username.isEmpty()) {
            return Result.validation(Map.of("username", List.of("is required")));
        }
        if (!UserEntity.USERNAME_PATTERN.matcher(username).matches()) {
            return Result.validation(Map.of("username",
                    List.of("must have 5 to 32 characters: lowercase letters, digits or underscore")));
        }

        return Result.ok(userRepository.existsByUsername(username));
    }
}