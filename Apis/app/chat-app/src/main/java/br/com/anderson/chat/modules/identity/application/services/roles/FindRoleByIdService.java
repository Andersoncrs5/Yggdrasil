package br.com.anderson.chat.modules.identity.application.services.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindRoleByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.roles.FindRoleByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindRoleByIdService implements FindRoleByIdUseCase {

    private final RoleRepository roleRepository;

    @Override
    public @NonNull Result<RoleEntity> execute(FindRoleByIdCommand command) {
        return roleRepository.findById(command.id())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Role not found"));
    }
}