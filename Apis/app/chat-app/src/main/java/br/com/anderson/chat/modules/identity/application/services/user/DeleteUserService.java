package br.com.anderson.chat.modules.identity.application.services.user;

import br.com.anderson.chat.modules.identity.application.commands.user.DeleteUserCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.user.DeleteUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeleteUserService implements DeleteUserUseCase {

    private final UserRepository userRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(DeleteUserCommand command) {
        if (userRepository.softDeleteById(command.id(), command.version())) {
            return Result.ok();
        }

        if (userRepository.existsById(command.id())) {
            return Result.conflict("User was modified by another request");
        }

        return Result.notFound("User not found");
    }
}