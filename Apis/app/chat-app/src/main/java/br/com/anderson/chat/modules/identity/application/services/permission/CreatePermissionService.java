package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.CreatePermissionCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.request.CreatePermissionDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.CreatePermissionUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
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
public class CreatePermissionService implements CreatePermissionUseCase {

    private final PermissionRepository permissionRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<PermissionEntity> execute(CreatePermissionCommand command) {
        CreatePermissionDTO dto = command.dto();
        OffsetDateTime now = OffsetDateTime.now(clock);

        Result<PermissionEntity> created = PermissionEntity.create(
                UUID.randomUUID(),
                dto.code(),
                dto.toDetails(),
                command.createdBy(),
                now
        );

        if (created.isFailure()) {
            return Result.failure(created);
        }

        PermissionEntity saved = permissionRepository.insert(created.requireData());

        return Result.created(saved);
    }
}