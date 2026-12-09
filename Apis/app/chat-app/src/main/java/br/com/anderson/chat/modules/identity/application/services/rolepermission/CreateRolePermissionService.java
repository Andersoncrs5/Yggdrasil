package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.CreateRolePermissionCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission.CreateRolePermissionUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreateRolePermissionService implements CreateRolePermissionUseCase {

    private final RolePermissionRepository rolePermissionRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<RolePermissionEntity> execute(CreateRolePermissionCommand command) {
        Result<RolePermissionCodes> parsed = RolePermissionCodes.parse(command.roleCode(), command.permissionCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        RolePermissionCodes codes = parsed.requireData();

        Optional<RoleEntity> role = roleRepository.findByCode(codes.roleCode());
        if (role.isEmpty()) {
            return Result.notFound("Role not found");
        }

        Optional<PermissionEntity> permission = permissionRepository.findByCode(codes.permissionCode());
        if (permission.isEmpty()) {
            return Result.notFound("Permission not found");
        }

        Result<RolePermissionEntity> granted = RolePermissionEntity.grant(
                UUID.randomUUID(),
                role.get(),
                permission.get(),
                OffsetDateTime.now(clock)
        );

        if (granted.isFailure()) {
            return Result.failure(granted);
        }

        RolePermissionEntity saved = rolePermissionRepository.insert(granted.requireData());

        return Result.created(saved);
    }
}