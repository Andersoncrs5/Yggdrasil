package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.UserRoleFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRoleRepository extends GenericRepository<UserRoleEntity, UserRoleFilterDTO> {

    Optional<UserRoleEntity> findActive(UUID userId, String roleCode);

    boolean existsActive(UUID userId, String roleCode);

    List<UserRoleEntity> findAllActiveByUserId(UUID userId);

    List<String> findActiveRoleCodesByUserId(UUID userId);

    List<UserRoleEntity> findAllActiveByRoleCode(String roleCode);

    long countActiveByRoleCode(String roleCode);

    boolean revoke(UUID userId, String roleCode);

    int revokeAllByUserId(UUID userId);

    int revokeAllByRoleCode(String roleCode);
}