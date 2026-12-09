package br.com.anderson.chat.modules.identity.application.services.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.CreateRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.role.request.CreateRoleDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.roles.CreateRoleUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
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
public class CreateRoleService implements CreateRoleUseCase {

    private final RoleRepository roleRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<RoleEntity> execute(CreateRoleCommand command) {
        CreateRoleDTO dto = command.dto();
        OffsetDateTime now = OffsetDateTime.now(clock);

        Result<RoleEntity> created = RoleEntity.create(
                UUID.randomUUID(),
                dto.code(),
                dto.toDetails(),
                command.createdBy(),
                now
        );

        if (created.isFailure()) {
            return Result.failure(created);
        }

        RoleEntity saved = roleRepository.insert(created.requireData());

        return Result.created(saved);
    }
}