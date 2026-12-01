package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USERS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;

import br.com.anderson.chat.modules.identity.application.dto.user.filter.UserFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.UserRepository;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.UsersRecord;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserJooqRepository extends AbstractJooqRepository<UsersRecord, UserEntity, UserFilterDTO>
        implements UserRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", USERS.CREATED_AT,
            "updatedAt", USERS.UPDATED_AT,
            "displayName", USERS.DISPLAY_NAME,
            "username", USERS.USERNAME,
            "lastSeenAt", USERS.LAST_SEEN_AT,
            "status", USERS.STATUS);

    public UserJooqRepository(DSLContext dsl, Clock clock) {
        super(dsl, USERS, new JooqFilterSupport.BaseFields(
                USERS.ID, USERS.VERSION, USERS.CREATED_AT, USERS.UPDATED_AT, USERS.DELETED_AT), clock);
    }

    @Override
    public Optional<UserEntity> findByEmail(String email) {
        String normalized = normalizeLower(email);
        if (normalized == null) {
            return Optional.empty();
        }
        return findActiveBy(USERS.EMAIL.eq(normalized));
    }

    @Override
    public Optional<UserEntity> findByPhone(String phone) {
        String normalized = normalize(phone);
        if (normalized == null) {
            return Optional.empty();
        }
        return findActiveBy(USERS.PHONE.eq(normalized));
    }

    @Override
    public Optional<UserEntity> findByUsername(String username) {
        String normalized = normalizeLower(username);
        if (normalized == null) {
            return Optional.empty();
        }
        return findActiveBy(USERS.USERNAME.eq(normalized));
    }

    @Override
    public Optional<UserEntity> findByWebauthnUserHandle(byte[] userHandle) {
        Objects.requireNonNull(userHandle, "userHandle");
        if (userHandle.length == 0) {
            return Optional.empty();
        }
        return findActiveBy(USERS.WEBAUTHN_USER_HANDLE.eq(userHandle));
    }

    @Override
    public boolean existsByEmail(String email) {
        String normalized = normalizeLower(email);
        return normalized != null && dsl.fetchExists(USERS, USERS.EMAIL.eq(normalized));
    }

    @Override
    public boolean existsByPhone(String phone) {
        String normalized = normalize(phone);
        return normalized != null && dsl.fetchExists(USERS, USERS.PHONE.eq(normalized));
    }

    @Override
    public boolean existsByUsername(String username) {
        String normalized = normalizeLower(username);
        return normalized != null && dsl.fetchExists(USERS, USERS.USERNAME.eq(normalized));
    }

    @Override
    public boolean existsByUsername(String username, UUID excludingUserId) {
        Objects.requireNonNull(excludingUserId, "excludingUserId");
        String normalized = normalizeLower(username);
        return normalized != null
                && dsl.fetchExists(USERS, USERS.USERNAME.eq(normalized).and(USERS.ID.ne(excludingUserId)));
    }

    @Override
    public boolean updateLastSeen(UUID userId, OffsetDateTime lastSeenAt) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
        return dsl.update(USERS)
                .set(USERS.LAST_SEEN_AT, lastSeenAt)
                .where(USERS.ID.eq(userId))
                .and(USERS.DELETED_AT.isNull())
                .execute() == 1;
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected Condition filterConditions(UserFilterDTO filter) {
        return (filter.getIds().isEmpty() ? DSL.noCondition() : USERS.ID.in(filter.getIds()))
                .and(JooqMatchSupport.match(USERS.USERNAME, filter.getUsername(), filter.getUsernameMatch()))
                .and(JooqMatchSupport.match(USERS.PHONE, filter.getPhone(), filter.getPhoneMatch()))
                .and(JooqMatchSupport.match(USERS.EMAIL, filter.getEmail(), filter.getEmailMatch()))
                .and(JooqMatchSupport.match(USERS.DISPLAY_NAME, filter.getDisplayName(), filter.getDisplayNameMatch()))
                .and(filter.getStatuses().isEmpty() ? DSL.noCondition() : USERS.STATUS.in(filter.getStatuses().stream().map(UserStatusEnum::dbValue).toList()))
                .and(JooqMatchSupport.presence(USERS.USERNAME, filter.getHasUsername()))
                .and(JooqMatchSupport.presence(USERS.EMAIL, filter.getHasEmail()))
                .and(JooqMatchSupport.presence(USERS.PHONE, filter.getHasPhone()))
                .and(JooqMatchSupport.presence(USERS.AVATAR_KEY, filter.getHasAvatar()))
                .and(JooqMatchSupport.presence(USERS.WEBAUTHN_USER_HANDLE, filter.getHasPasskey()))
                .and(JooqMatchSupport.presence(USERS.LAST_SEEN_AT, filter.getHasLastSeen()))
                .and(JooqFilterSupport.range(USERS.LAST_SEEN_AT, filter.getLastSeenAtMin(), filter.getLastSeenAtMax()))
                .and(filter.getRoleCodes().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(USER_ROLES)
                        .where(USER_ROLES.USER_ID.eq(USERS.ID))
                        .and(USER_ROLES.ROLE_CODE.in(filter.getRoleCodes().stream()
                                .map(code -> code.toUpperCase(Locale.ROOT))
                                .toList()))
                        .and(USER_ROLES.DELETED_AT.isNull())));
    }

    @Override
    protected UserEntity toEntity(UsersRecord record) {
        return UserEntity.builder()
                .id(record.getId())
                .version(record.getVersion())
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .deletedAt(record.getDeletedAt())
                .username(record.getUsername())
                .phone(record.getPhone())
                .email(record.getEmail())
                .displayName(record.getDisplayName())
                .avatarKey(record.getAvatarKey())
                .bio(record.getBio())
                .status(UserStatusEnum.fromDbValue(record.getStatus()))
                .webauthnUserHandle(record.getWebauthnUserHandle())
                .lastSeenAt(record.getLastSeenAt())
                .build();
    }

    @Override
    protected void fillRecord(UserEntity entity, UsersRecord record) {
        record.setId(entity.getId());
        record.setVersion(entity.getVersion());
        record.setCreatedAt(entity.getCreatedAt());
        record.setUpdatedAt(entity.getUpdatedAt());
        record.setDeletedAt(entity.getDeletedAt());
        record.setUsername(entity.getUsername());
        record.setPhone(entity.getPhone());
        record.setEmail(entity.getEmail());
        record.setDisplayName(entity.getDisplayName());
        record.setAvatarKey(entity.getAvatarKey());
        record.setBio(entity.getBio());
        record.setStatus(entity.getStatus().dbValue());
        record.setWebauthnUserHandle(entity.getWebauthnUserHandle());
        record.setLastSeenAt(entity.getLastSeenAt());
    }

    private Optional<UserEntity> findActiveBy(Condition condition) {
        return dsl.selectFrom(USERS)
                .where(condition)
                .and(USERS.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    private static @Nullable String normalize(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private static @Nullable String normalizeLower(@Nullable String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}