package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLES;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USERS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.UserRolePersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.UserRoleFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.enums.UserRoleIncludeEnum;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.UserRolesRecord;
import br.com.anderson.chat.shared.result.Result;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class UserRoleJooqRepository
        extends AbstractJooqRepository<UserRolesRecord, UserRoleEntity, UserRoleFilterDTO>
        implements UserRoleRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", USER_ROLES.CREATED_AT,
            "updatedAt", USER_ROLES.UPDATED_AT,
            "grantedAt", USER_ROLES.GRANTED_AT,
            "roleCode", USER_ROLES.ROLE_CODE);

    private final UserRolePersistenceMapper mapper;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserRoleJooqRepository(DSLContext dsl,
                                  Clock clock,
                                  UserRolePersistenceMapper mapper,
                                  UserRepository userRepository,
                                  RoleRepository roleRepository) {
        super(dsl, USER_ROLES, new JooqFilterSupport.BaseFields(
                USER_ROLES.ID, USER_ROLES.VERSION, USER_ROLES.CREATED_AT,
                USER_ROLES.UPDATED_AT, USER_ROLES.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.roleRepository = Objects.requireNonNull(roleRepository, "roleRepository");
    }

    @Override
    public Optional<UserRoleEntity> findActive(UUID userId, String roleCode) {
        Condition pair = pair(userId, roleCode);
        if (pair == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(USER_ROLES)
                .where(pair)
                .and(USER_ROLES.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public boolean existsActive(UUID userId, String roleCode) {
        Condition pair = pair(userId, roleCode);
        return pair != null && dsl.fetchExists(USER_ROLES, pair.and(USER_ROLES.DELETED_AT.isNull()));
    }

    @Override
    public List<UserRoleEntity> findAllActiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.selectFrom(USER_ROLES)
                .where(USER_ROLES.USER_ID.eq(userId))
                .and(USER_ROLES.DELETED_AT.isNull())
                .orderBy(USER_ROLES.GRANTED_AT.asc(), USER_ROLES.ROLE_CODE.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public List<String> findActiveRoleCodesByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.select(USER_ROLES.ROLE_CODE)
                .from(USER_ROLES)
                .where(USER_ROLES.USER_ID.eq(userId))
                .and(USER_ROLES.DELETED_AT.isNull())
                .orderBy(USER_ROLES.ROLE_CODE.asc())
                .fetch(USER_ROLES.ROLE_CODE);
    }

    @Override
    public List<UserRoleEntity> findAllActiveByRoleCode(String roleCode) {
        String normalized = upper(roleCode);
        if (normalized == null) {
            return List.of();
        }
        return dsl.selectFrom(USER_ROLES)
                .where(USER_ROLES.ROLE_CODE.eq(normalized))
                .and(USER_ROLES.DELETED_AT.isNull())
                .orderBy(USER_ROLES.GRANTED_AT.asc(), USER_ROLES.ID.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public long countActiveByRoleCode(String roleCode) {
        String normalized = upper(roleCode);
        if (normalized == null) {
            return 0;
        }
        return dsl.selectCount()
                .from(USER_ROLES)
                .join(USERS).on(USERS.ID.eq(USER_ROLES.USER_ID))
                .where(USER_ROLES.ROLE_CODE.eq(normalized))
                .and(USER_ROLES.DELETED_AT.isNull())
                .and(USERS.DELETED_AT.isNull())
                .fetchOne(0, Long.class);
    }

    @Override
    public boolean revoke(UUID userId, String roleCode) {
        Condition pair = pair(userId, roleCode);
        return pair != null && revokeWhere(pair) == 1;
    }

    @Override
    public int revokeAllByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return revokeWhere(USER_ROLES.USER_ID.eq(userId));
    }

    @Override
    public int revokeAllByRoleCode(String roleCode) {
        String normalized = upper(roleCode);
        return normalized == null ? 0 : revokeWhere(USER_ROLES.ROLE_CODE.eq(normalized));
    }

    @Override
    public Result<Page<UserRoleEntity>> search(UserRoleFilterDTO filter) {
        Result<Page<UserRoleEntity>> result = super.search(filter);
        if (result.isFailure()) {
            return result;
        }

        List<UserRoleEntity> content = result.requireData().content();
        if (content.isEmpty()) {
            return result;
        }

        boolean includeUser = filter.includes(UserRoleIncludeEnum.USER);
        boolean includeGrantedBy = filter.includes(UserRoleIncludeEnum.GRANTED_BY);

        if (includeUser || includeGrantedBy) {
            Set<UUID> ids = new HashSet<>();
            for (UserRoleEntity userRole : content) {
                if (includeUser) {
                    ids.add(userRole.getUserId());
                }
                if (includeGrantedBy && userRole.getGrantedBy() != null) {
                    ids.add(userRole.getGrantedBy());
                }
            }
            Map<UUID, UserEntity> users = userRepository.findAllByIds(ids);
            for (UserRoleEntity userRole : content) {
                if (includeUser) {
                    Optional.ofNullable(users.get(userRole.getUserId())).ifPresent(userRole::attachUser);
                }
                UUID grantedBy = userRole.getGrantedBy();
                if (includeGrantedBy && grantedBy != null) {
                    Optional.ofNullable(users.get(grantedBy)).ifPresent(userRole::attachGrantedByUser);
                }
            }
        }

        if (filter.includes(UserRoleIncludeEnum.ROLE)) {
            Set<String> codes = content.stream().map(UserRoleEntity::getRoleCode).collect(Collectors.toSet());
            Map<String, RoleEntity> roles = roleRepository.findAllByCodes(codes);
            content.forEach(userRole -> Optional.ofNullable(roles.get(userRole.getRoleCode())).ifPresent(userRole::attachRole));
        }

        return result;
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected SortOrder defaultSort() {
        return SortOrder.desc("grantedAt");
    }

    @Override
    protected Condition filterConditions(UserRoleFilterDTO filter) {
        String roleCode = upper(filter.getRoleCode());
        return (filter.getUserId() == null ? DSL.noCondition() : USER_ROLES.USER_ID.eq(filter.getUserId()))
                .and(roleCode == null ? DSL.noCondition() : USER_ROLES.ROLE_CODE.eq(roleCode))
                .and(filter.getGrantedBy() == null ? DSL.noCondition() : USER_ROLES.GRANTED_BY.eq(filter.getGrantedBy()))
                .and(JooqMatchSupport.presence(USER_ROLES.GRANTED_BY,
                        filter.getGrantedBySystem() == null ? null : !filter.getGrantedBySystem()))
                .and(JooqFilterSupport.range(USER_ROLES.GRANTED_AT, filter.getGrantedAtMin(), filter.getGrantedAtMax()))
                .and(filter.getUser().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(USERS)
                        .where(USERS.ID.eq(USER_ROLES.USER_ID))
                        .and(userCriteria(filter.getUser()))))
                .and(filter.getRole().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(ROLES)
                        .where(ROLES.CODE.eq(USER_ROLES.ROLE_CODE))
                        .and(roleCriteria(filter.getRole()))));
    }

    @Override
    protected UserRoleEntity toEntity(UserRolesRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(UserRoleEntity entity, UserRolesRecord record) {
        mapper.fillRecord(entity, record);
    }

    private int revokeWhere(Condition condition) {
        OffsetDateTime now = now();
        return dsl.update(USER_ROLES)
                .set(USER_ROLES.DELETED_AT, now)
                .set(USER_ROLES.UPDATED_AT, now)
                .set(USER_ROLES.VERSION, USER_ROLES.VERSION.plus(1L))
                .where(condition)
                .and(USER_ROLES.DELETED_AT.isNull())
                .execute();
    }

    private static @Nullable Condition pair(@Nullable UUID userId, @Nullable String roleCode) {
        String role = upper(roleCode);
        if (userId == null || role == null) {
            return null;
        }
        return USER_ROLES.USER_ID.eq(userId).and(USER_ROLES.ROLE_CODE.eq(role));
    }

    private static Condition userCriteria(UserCriteriaDTO c) {
        return JooqMatchSupport.match(USERS.USERNAME, c.getUsername(), c.getUsernameMatch())
                .and(JooqMatchSupport.match(USERS.PHONE, c.getPhone(), c.getPhoneMatch()))
                .and(JooqMatchSupport.match(USERS.EMAIL, c.getEmail(), c.getEmailMatch()))
                .and(JooqMatchSupport.match(USERS.DISPLAY_NAME, c.getDisplayName(), c.getDisplayNameMatch()))
                .and(c.getStatuses().isEmpty() ? DSL.noCondition()
                        : USERS.STATUS.in(c.getStatuses().stream().map(UserStatusEnum::dbValue).toList()));
    }

    private static Condition roleCriteria(RoleCriteriaDTO c) {
        return (c.getCodes().isEmpty() ? DSL.noCondition()
                : ROLES.CODE.in(c.getCodes().stream().map(s -> s.toUpperCase(Locale.ROOT)).toList()))
                .and(JooqMatchSupport.match(ROLES.NAME, c.getName(), c.getNameMatch()))
                .and(c.getActive() == null ? DSL.noCondition() : ROLES.IS_ACTIVE.eq(c.getActive()))
                .and(c.getSystem() == null ? DSL.noCondition() : ROLES.IS_SYSTEM.eq(c.getSystem()));
    }

    private static @Nullable String upper(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped.toUpperCase(Locale.ROOT);
    }
}