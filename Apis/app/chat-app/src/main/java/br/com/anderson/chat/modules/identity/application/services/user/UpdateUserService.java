package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.UpdateUserCommand;
import br.com.anderson.chat.modules.identity.application.dto.user.request.UpdateUserDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.UpdateUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UpdateUserService implements UpdateUserUseCase {

    private final UserRepository userRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<UserEntity> execute(UpdateUserCommand command) {
        UpdateUserDTO dto = command.dto();

        Optional<UserEntity> found = userRepository.findById(command.id());
        if (found.isEmpty())
            return Result.notFound("User not found");

        UserEntity user = found.get();
        if (user.getVersion() != dto.version())
            return Result.conflict("User was modified by another request");

        OffsetDateTime now = OffsetDateTime.now(clock);

        Result<Void> applied = applyChanges(user, dto, now);
        if (applied.isFailure())
            return Result.failure(applied);

        UserEntity updated = userRepository.update(user);

        return Result.ok(updated);
    }

    private static Result<Void> applyChanges(UserEntity user, UpdateUserDTO dto, OffsetDateTime now) {
        if (dto.displayName() != null) {
            Result<Void> changed = user.changeDisplayName(dto.displayName(), now);
            if (changed.isFailure()) {
                return changed;
            }
        }

        if (dto.username() != null) {
            Result<Void> changed = user.changeUsername(dto.username(), now);
            if (changed.isFailure()) {
                return changed;
            }
        }

        if (dto.bio() != null) {
            Result<Void> changed = user.changeBio(dto.bio(), now);
            if (changed.isFailure()) {
                return changed;
            }
        }

        if (dto.avatarKey() != null) {
            Result<Void> changed = user.changeAvatar(dto.avatarKey(), now);
            if (changed.isFailure()) {
                return changed;
            }
        }

        return Result.ok();
    }
}