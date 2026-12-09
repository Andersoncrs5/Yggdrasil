package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindRolesOfUserCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.FindRolesOfUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FindRolesOfUserService implements FindRolesOfUserUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    public @NonNull Result<List<UserRoleEntity>> execute(FindRolesOfUserCommand command) {
        return Result.ok(userRoleRepository.findAllActiveByUserId(command.userId()));
    }
}