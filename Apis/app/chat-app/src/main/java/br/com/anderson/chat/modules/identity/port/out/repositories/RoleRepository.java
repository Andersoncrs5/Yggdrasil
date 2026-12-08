package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.role.filter.RoleFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends GenericRepository<RoleEntity, RoleFilterDTO> {

    Optional<RoleEntity> findByCode(String code);

    Optional<RoleEntity> findByCodeWithDeleted(String code);

    Map<String, RoleEntity> findAllByCodes(Collection<String> codes);

    boolean existsByCode(String code);

    List<RoleEntity> findAllEffective();

    List<RoleEntity> findEffectiveByUserId(UUID userId);
}