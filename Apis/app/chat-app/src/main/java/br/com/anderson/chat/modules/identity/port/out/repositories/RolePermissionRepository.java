package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.RolePermissionFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.util.List;
import java.util.Optional;

public interface RolePermissionRepository extends GenericRepository<RolePermissionEntity, RolePermissionFilterDTO> {
    List<String> findEffectivePermissionCodesByRoleCode(String roleCode);

    Optional<RolePermissionEntity> findActive(String roleCode, String permissionCode);

    boolean existsActive(String roleCode, String permissionCode);

    List<RolePermissionEntity> findAllActiveByRoleCode(String roleCode);

    List<RolePermissionEntity> findAllActiveByPermissionCode(String permissionCode);

    boolean revoke(String roleCode, String permissionCode);

    int revokeAllByRoleCode(String roleCode);

    int revokeAllByPermissionCode(String permissionCode);
}