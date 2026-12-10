package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLES;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.RolePermissionPersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.permission.criteria.PermissionCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.RolePermissionFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.enums.RolePermissionIncludeEnum;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RolePermissionsRecord;
import br.com.anderson.chat.shared.result.Result;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class RolePermissionJooqRepository
        extends AbstractJooqRepository<RolePermissionsRecord, RolePermissionEntity, RolePermissionFilterDTO>
        implements RolePermissionRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", ROLE_PERMISSIONS.CREATED_AT,
            "updatedAt", ROLE_PERMISSIONS.UPDATED_AT,
            "roleCode", ROLE_PERMISSIONS.ROLE_CODE,
            "permissionCode", ROLE_PERMISSIONS.PERMISSION_CODE);

    private final RolePermissionPersistenceMapper mapper;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public RolePermissionJooqRepository(DSLContext dsl,
                                        Clock clock,
                                        RolePermissionPersistenceMapper mapper,
                                        RoleRepository roleRepository,
                                        PermissionRepository permissionRepository) {
        super(dsl, ROLE_PERMISSIONS, new JooqFilterSupport.BaseFields(
                ROLE_PERMISSIONS.ID, ROLE_PERMISSIONS.VERSION, ROLE_PERMISSIONS.CREATED_AT,
                ROLE_PERMISSIONS.UPDATED_AT, ROLE_PERMISSIONS.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.roleRepository = Objects.requireNonNull(roleRepository, "roleRepository");
        this.permissionRepository = Objects.requireNonNull(permissionRepository, "permissionRepository");
    }

    @Override
    public List<String> findEffectivePermissionCodesByRoleCode(String roleCode) {
        Objects.requireNonNull(roleCode, "roleCode");
        String role = roleCode.strip().toUpperCase(Locale.ROOT);
        return dsl.select(ROLE_PERMISSIONS.PERMISSION_CODE)
                .from(ROLE_PERMISSIONS)
                .join(ROLES).on(ROLES.CODE.eq(ROLE_PERMISSIONS.ROLE_CODE))
                .join(PERMISSIONS).on(PERMISSIONS.CODE.eq(ROLE_PERMISSIONS.PERMISSION_CODE))
                .where(ROLE_PERMISSIONS.ROLE_CODE.eq(role))
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .and(ROLES.IS_ACTIVE.isTrue())
                .and(ROLES.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_ACTIVE.isTrue())
                .and(PERMISSIONS.DELETED_AT.isNull())
                .orderBy(ROLE_PERMISSIONS.PERMISSION_CODE.asc())
                .fetch(ROLE_PERMISSIONS.PERMISSION_CODE);
    }

    @Override
    public Optional<RolePermissionEntity> findActive(String roleCode, String permissionCode) {
        Condition pair = pair(roleCode, permissionCode);
        if (pair == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(ROLE_PERMISSIONS)
                .where(pair)
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public boolean existsActive(String roleCode, String permissionCode) {
        Condition pair = pair(roleCode, permissionCode);
        return pair != null && dsl.fetchExists(ROLE_PERMISSIONS, pair.and(ROLE_PERMISSIONS.DELETED_AT.isNull()));
    }

    @Override
    public List<RolePermissionEntity> findAllActiveByRoleCode(String roleCode) {
        String normalized = upper(roleCode);
        if (normalized == null) {
            return List.of();
        }
        return dsl.selectFrom(ROLE_PERMISSIONS)
                .where(ROLE_PERMISSIONS.ROLE_CODE.eq(normalized))
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .orderBy(ROLE_PERMISSIONS.PERMISSION_CODE.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public List<RolePermissionEntity> findAllActiveByPermissionCode(String permissionCode) {
        String normalized = lower(permissionCode);
        if (normalized == null) {
            return List.of();
        }
        return dsl.selectFrom(ROLE_PERMISSIONS)
                .where(ROLE_PERMISSIONS.PERMISSION_CODE.eq(normalized))
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .orderBy(ROLE_PERMISSIONS.ROLE_CODE.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public boolean revoke(String roleCode, String permissionCode) {
        Condition pair = pair(roleCode, permissionCode);
        return pair != null && revokeWhere(pair) == 1;
    }

    @Override
    public int revokeAllByRoleCode(String roleCode) {
        String normalized = upper(roleCode);
        return normalized == null ? 0 : revokeWhere(ROLE_PERMISSIONS.ROLE_CODE.eq(normalized));
    }

    @Override
    public int revokeAllByPermissionCode(String permissionCode) {
        String normalized = lower(permissionCode);
        return normalized == null ? 0 : revokeWhere(ROLE_PERMISSIONS.PERMISSION_CODE.eq(normalized));
    }

    @Override
    public Result<Page<RolePermissionEntity>> search(RolePermissionFilterDTO filter) {
        Result<Page<RolePermissionEntity>> result = super.search(filter);
        if (result.isFailure()) {
            return result;
        }

        List<RolePermissionEntity> content = result.requireData().content();
        if (content.isEmpty()) {
            return result;
        }

        if (filter.includes(RolePermissionIncludeEnum.ROLE)) {
            Set<String> codes = content.stream().map(RolePermissionEntity::getRoleCode).collect(Collectors.toSet());
            Map<String, RoleEntity> roles = roleRepository.findAllByCodes(codes);
            content.forEach(link -> Optional.ofNullable(roles.get(link.getRoleCode())).ifPresent(link::attachRole));
        }

        if (filter.includes(RolePermissionIncludeEnum.PERMISSION)) {
            Set<String> codes = content.stream().map(RolePermissionEntity::getPermissionCode).collect(Collectors.toSet());
            Map<String, PermissionEntity> permissions = permissionRepository.findAllByCodes(codes);
            content.forEach(link -> Optional.ofNullable(permissions.get(link.getPermissionCode())).ifPresent(link::attachPermission));
        }

        return result;
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected Condition filterConditions(RolePermissionFilterDTO filter) {
        String roleCode = upper(filter.getRoleCode());
        String permissionCode = lower(filter.getPermissionCode());
        return (roleCode == null ? DSL.noCondition() : ROLE_PERMISSIONS.ROLE_CODE.eq(roleCode))
                .and(permissionCode == null ? DSL.noCondition() : ROLE_PERMISSIONS.PERMISSION_CODE.eq(permissionCode))
                .and(filter.getRole().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(ROLES)
                        .where(ROLES.CODE.eq(ROLE_PERMISSIONS.ROLE_CODE))
                        .and(roleCriteria(filter.getRole()))))
                .and(filter.getPermission().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(PERMISSIONS)
                        .where(PERMISSIONS.CODE.eq(ROLE_PERMISSIONS.PERMISSION_CODE))
                        .and(permissionCriteria(filter.getPermission()))));
    }

    @Override
    protected RolePermissionEntity toEntity(RolePermissionsRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(RolePermissionEntity entity, RolePermissionsRecord record) {
        mapper.fillRecord(entity, record);
    }

    private int revokeWhere(Condition condition) {
        OffsetDateTime now = now();
        return dsl.update(ROLE_PERMISSIONS)
                .set(ROLE_PERMISSIONS.DELETED_AT, now)
                .set(ROLE_PERMISSIONS.UPDATED_AT, now)
                .set(ROLE_PERMISSIONS.VERSION, ROLE_PERMISSIONS.VERSION.plus(1L))
                .where(condition)
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .execute();
    }

    private static @Nullable Condition pair(@Nullable String roleCode, @Nullable String permissionCode) {
        String role = upper(roleCode);
        String permission = lower(permissionCode);
        if (role == null || permission == null) {
            return null;
        }
        return ROLE_PERMISSIONS.ROLE_CODE.eq(role).and(ROLE_PERMISSIONS.PERMISSION_CODE.eq(permission));
    }

    private static Condition roleCriteria(RoleCriteriaDTO c) {
        return (c.getCodes().isEmpty() ? DSL.noCondition()
                : ROLES.CODE.in(c.getCodes().stream().map(s -> s.toUpperCase(Locale.ROOT)).toList()))
                .and(JooqMatchSupport.match(ROLES.NAME, c.getName(), c.getNameMatch()))
                .and(c.getActive() == null ? DSL.noCondition() : ROLES.IS_ACTIVE.eq(c.getActive()))
                .and(c.getSystem() == null ? DSL.noCondition() : ROLES.IS_SYSTEM.eq(c.getSystem()));
    }

    private static Condition permissionCriteria(PermissionCriteriaDTO c) {
        return (c.getCodes().isEmpty() ? DSL.noCondition()
                : PERMISSIONS.CODE.in(c.getCodes().stream().map(s -> s.toLowerCase(Locale.ROOT)).toList()))
                .and(JooqMatchSupport.match(PERMISSIONS.RESOURCE, c.getResource(), c.getResourceMatch()))
                .and(JooqMatchSupport.match(PERMISSIONS.ACTION, c.getAction(), c.getActionMatch()))
                .and(JooqMatchSupport.match(PERMISSIONS.NAME, c.getName(), c.getNameMatch()))
                .and(c.getActive() == null ? DSL.noCondition() : PERMISSIONS.IS_ACTIVE.eq(c.getActive()))
                .and(c.getSystem() == null ? DSL.noCondition() : PERMISSIONS.IS_SYSTEM.eq(c.getSystem()));
    }

    private static @Nullable String upper(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped.toUpperCase(Locale.ROOT);
    }

    private static @Nullable String lower(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped.toLowerCase(Locale.ROOT);
    }
}