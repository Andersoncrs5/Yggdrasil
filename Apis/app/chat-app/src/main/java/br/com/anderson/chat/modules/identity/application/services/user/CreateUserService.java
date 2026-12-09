package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.CreateUserCommand;
import br.com.anderson.chat.modules.identity.application.dto.user.request.CreateUserDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.CreateUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreateUserService implements CreateUserUseCase {

    private final UserRepository userRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<UserEntity> execute(CreateUserCommand command) {
        CreateUserDTO dto = command.dto();
        OffsetDateTime now = OffsetDateTime.now(clock);

        Result<UserEntity> registered = UserEntity.register(
                UUID.randomUUID(),
                dto.phone(),
                dto.email(),
                dto.displayName(),
                now
        );

        if (registered.isFailure()) {
            return Result.failure(registered);
        }

        UserEntity saved = userRepository.insert(registered.requireData());

        return Result.created(saved);
    }
}