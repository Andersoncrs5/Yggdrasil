package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByEmailCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.FindUserByEmailUseCase;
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
public class FindUserByEmailService implements FindUserByEmailUseCase {

    private final UserRepository userRepository;

    @Override
    public @NonNull Result<UserEntity> execute(FindUserByEmailCommand command) {
        String email = command.email().strip().toLowerCase(Locale.ROOT);

        if (email.isEmpty()) {
            return Result.validation(Map.of("email", List.of("is required")));
        }
        if (email.length() > UserEntity.EMAIL_MAX_LENGTH) {
            return Result.validation(Map.of("email", List.of("exceeds the allowed size")));
        }

        return userRepository.findByEmail(email)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("User not found"));
    }
}