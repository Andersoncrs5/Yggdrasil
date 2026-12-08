package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.user.filter.UserFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends GenericRepository<UserEntity, UserFilterDTO> {

    Optional<UserEntity> findByEmail(String email);

    Optional<UserEntity> findByPhone(String phone);

    Optional<UserEntity> findByUsername(String username);

    Optional<UserEntity> findByWebauthnUserHandle(byte[] userHandle);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByUsername(String username);

    boolean existsByUsername(String username, UUID excludingUserId);

    boolean updateLastSeen(UUID userId, OffsetDateTime lastSeenAt);
}