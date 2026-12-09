package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByPhoneCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.FindUserByPhoneUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FindUserByPhoneService implements FindUserByPhoneUseCase {

    private final UserRepository userRepository;

    @Override
    public @NonNull Result<UserEntity> execute(FindUserByPhoneCommand command) {
        String phone = command.phone().strip();

        if (phone.isEmpty()) {
            return Result.validation(Map.of("phone", List.of("is required")));
        }
        if (!UserEntity.PHONE_PATTERN.matcher(phone).matches()) {
            return Result.validation(Map.of("phone", List.of("must be in E.164 format, e.g. +5586999999999")));
        }

        return userRepository.findByPhone(phone)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("User not found"));
    }
}