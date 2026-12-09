package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByWebauthnUserHandleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.FindUserByWebauthnUserHandleUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FindUserByWebauthnUserHandleService implements FindUserByWebauthnUserHandleUseCase {

    private final UserRepository userRepository;

    @Override
    public @NonNull Result<UserEntity> execute(FindUserByWebauthnUserHandleCommand command) {
        byte[] userHandle = command.userHandle();

        if (userHandle.length == 0 || userHandle.length > UserEntity.WEBAUTHN_USER_HANDLE_MAX_BYTES) {
            return Result.validation(Map.of("userHandle",
                    List.of("must have between 1 and " + UserEntity.WEBAUTHN_USER_HANDLE_MAX_BYTES + " bytes")));
        }

        return userRepository.findByWebauthnUserHandle(userHandle)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("User not found"));
    }
}