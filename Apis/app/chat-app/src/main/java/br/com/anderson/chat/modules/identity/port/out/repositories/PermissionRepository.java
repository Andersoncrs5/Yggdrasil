package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.permission.filter.PermissionFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PermissionRepository extends GenericRepository<PermissionEntity, PermissionFilterDTO> {

    Optional<PermissionEntity> findByCode(String code);

    Optional<PermissionEntity> findByCodeWithDeleted(String code);

    Map<String, PermissionEntity> findAllByCodes(Collection<String> codes);

    boolean existsByCode(String code);

    List<PermissionEntity> findAllEffective();

    Set<String> findEffectiveCodesByRoleCode(String roleCode);

    Set<String> findEffectiveCodesByUserId(UUID userId);
}