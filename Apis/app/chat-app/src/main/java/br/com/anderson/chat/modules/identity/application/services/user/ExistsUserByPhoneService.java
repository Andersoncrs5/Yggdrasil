package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByPhoneCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.ExistsUserByPhoneUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExistsUserByPhoneService implements ExistsUserByPhoneUseCase {

    private final UserRepository userRepository;

    @Override
    public @NonNull Result<Boolean> execute(ExistsUserByPhoneCommand command) {
        String phone = command.phone() == null ? "" : command.phone().strip();

        if (phone.isEmpty()) {
            return Result.validation(Map.of("phone", List.of("is required")));
        }
        if (!UserEntity.PHONE_PATTERN.matcher(phone).matches()) {
            return Result.validation(Map.of("phone", List.of("must be in E.164 format, e.g. +5586999999999")));
        }

        return Result.ok(userRepository.existsByPhone(phone));
    }
}