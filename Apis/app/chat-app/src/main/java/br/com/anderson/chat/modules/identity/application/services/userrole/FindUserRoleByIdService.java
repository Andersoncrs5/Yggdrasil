package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindUserRoleByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.FindUserRoleByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindUserRoleByIdService implements FindUserRoleByIdUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    public @NonNull Result<UserRoleEntity> execute(FindUserRoleByIdCommand command) {
        return userRoleRepository.findById(command.id())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("User role not found"));
    }
}