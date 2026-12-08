package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLES;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.PermissionPersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.permission.filter.PermissionFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.PermissionsRecord;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class PermissionJooqRepository extends AbstractJooqRepository<PermissionsRecord, PermissionEntity, PermissionFilterDTO>
        implements PermissionRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", PERMISSIONS.CREATED_AT,
            "updatedAt", PERMISSIONS.UPDATED_AT,
            "code", PERMISSIONS.CODE,
            "name", PERMISSIONS.NAME,
            "resource", PERMISSIONS.RESOURCE,
            "action", PERMISSIONS.ACTION,
            "displayOrder", PERMISSIONS.DISPLAY_ORDER);

    private final PermissionPersistenceMapper mapper;

    public PermissionJooqRepository(DSLContext dsl, Clock clock, PermissionPersistenceMapper mapper) {
        super(dsl, PERMISSIONS, new JooqFilterSupport.BaseFields(
                PERMISSIONS.ID, PERMISSIONS.VERSION, PERMISSIONS.CREATED_AT, PERMISSIONS.UPDATED_AT, PERMISSIONS.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<PermissionEntity> findByCode(String code) {
        String normalized = normalizeLower(code);
        if (normalized == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(PERMISSIONS)
                .where(PERMISSIONS.CODE.eq(normalized))
                .and(PERMISSIONS.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<PermissionEntity> findByCodeWithDeleted(String code) {
        String normalized = normalizeLower(code);
        if (normalized == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(PERMISSIONS)
                .where(PERMISSIONS.CODE.eq(normalized))
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Map<String, PermissionEntity> findAllByCodes(Collection<String> codes) {
        Set<String> distinct = distinctLower(codes);
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return dsl.selectFrom(PERMISSIONS)
                .where(PERMISSIONS.CODE.in(distinct))
                .and(PERMISSIONS.DELETED_AT.isNull())
                .fetch()
                .stream()
                .map(this::toEntity)
                .collect(Collectors.toUnmodifiableMap(PermissionEntity::getCode, Function.identity()));
    }

    @Override
    public boolean existsByCode(String code) {
        String normalized = normalizeLower(code);
        return normalized != null && dsl.fetchExists(PERMISSIONS, PERMISSIONS.CODE.eq(normalized));
    }

    @Override
    public List<PermissionEntity> findAllEffective() {
        return dsl.selectFrom(PERMISSIONS)
                .where(PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_ACTIVE.isTrue())
                .orderBy(PERMISSIONS.DISPLAY_ORDER.asc(), PERMISSIONS.CODE.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public Set<String> findEffectiveCodesByRoleCode(String roleCode) {
        String normalized = normalizeUpper(roleCode);
        if (normalized == null) {
            return Set.of();
        }
        return Set.copyOf(dsl.selectDistinct(PERMISSIONS.CODE)
                .from(PERMISSIONS)
                .join(ROLE_PERMISSIONS).on(ROLE_PERMISSIONS.PERMISSION_CODE.eq(PERMISSIONS.CODE))
                .where(ROLE_PERMISSIONS.ROLE_CODE.eq(normalized))
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_ACTIVE.isTrue())
                .fetchSet(PERMISSIONS.CODE));
    }

    @Override
    public Set<String> findEffectiveCodesByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return Set.copyOf(dsl.selectDistinct(PERMISSIONS.CODE)
                .from(PERMISSIONS)
                .join(ROLE_PERMISSIONS).on(ROLE_PERMISSIONS.PERMISSION_CODE.eq(PERMISSIONS.CODE))
                .join(ROLES).on(ROLES.CODE.eq(ROLE_PERMISSIONS.ROLE_CODE))
                .join(USER_ROLES).on(USER_ROLES.ROLE_CODE.eq(ROLES.CODE))
                .where(USER_ROLES.USER_ID.eq(userId))
                .and(USER_ROLES.DELETED_AT.isNull())
                .and(ROLES.DELETED_AT.isNull())
                .and(ROLES.IS_ACTIVE.isTrue())
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_ACTIVE.isTrue())
                .fetchSet(PERMISSIONS.CODE));
    }

    @Override
    public boolean softDeleteById(@NonNull UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        OffsetDateTime now = now();
        return dsl.update(PERMISSIONS)
                .set(PERMISSIONS.DELETED_AT, now)
                .set(PERMISSIONS.UPDATED_AT, now)
                .set(PERMISSIONS.VERSION, PERMISSIONS.VERSION.plus(1L))
                .where(PERMISSIONS.ID.eq(id))
                .and(PERMISSIONS.VERSION.eq(expectedVersion))
                .and(PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_SYSTEM.isFalse())
                .execute() == 1;
    }

    @Override
    public int softDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        OffsetDateTime now = now();
        return dsl.update(PERMISSIONS)
                .set(PERMISSIONS.DELETED_AT, now)
                .set(PERMISSIONS.UPDATED_AT, now)
                .set(PERMISSIONS.VERSION, PERMISSIONS.VERSION.plus(1L))
                .where(PERMISSIONS.ID.in(distinct))
                .and(PERMISSIONS.DELETED_AT.isNull())
                .and(PERMISSIONS.IS_SYSTEM.isFalse())
                .execute();
    }

    @Override
    public boolean forceDeleteById(UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.deleteFrom(PERMISSIONS)
                .where(PERMISSIONS.ID.eq(id))
                .and(PERMISSIONS.IS_SYSTEM.isFalse())
                .execute() == 1;
    }

    @Override
    public int forceDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        return dsl.deleteFrom(PERMISSIONS)
                .where(PERMISSIONS.ID.in(distinct))
                .and(PERMISSIONS.IS_SYSTEM.isFalse())
                .execute();
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected SortOrder defaultSort() {
        return SortOrder.asc("displayOrder");
    }

    @Override
    protected Condition filterConditions(PermissionFilterDTO filter) {
        return JooqMatchSupport.match(PERMISSIONS.CODE, filter.getCode(), filter.getCodeMatch())
                .and(filter.getCodes().isEmpty() ? DSL.noCondition()
                        : PERMISSIONS.CODE.in(filter.getCodes().stream().map(c -> c.toLowerCase(Locale.ROOT)).toList()))
                .and(JooqMatchSupport.match(PERMISSIONS.RESOURCE, filter.getResource(), filter.getResourceMatch()))
                .and(JooqMatchSupport.match(PERMISSIONS.ACTION, filter.getAction(), filter.getActionMatch()))
                .and(JooqMatchSupport.match(PERMISSIONS.NAME, filter.getName(), filter.getNameMatch()))
                .and(JooqMatchSupport.match(PERMISSIONS.DESCRIPTION, filter.getDescription(), filter.getDescriptionMatch()))
                .and(filter.getColorKey() == null ? DSL.noCondition() : PERMISSIONS.COLOR_KEY.equalIgnoreCase(filter.getColorKey()))
                .and(filter.getActive() == null ? DSL.noCondition() : PERMISSIONS.IS_ACTIVE.eq(filter.getActive()))
                .and(filter.getSystem() == null ? DSL.noCondition() : PERMISSIONS.IS_SYSTEM.eq(filter.getSystem()))
                .and(filter.getCreatedBy() == null ? DSL.noCondition() : PERMISSIONS.CREATED_BY.eq(filter.getCreatedBy()))
                .and(JooqMatchSupport.presence(PERMISSIONS.CREATED_BY,
                        filter.getCreatedBySystem() == null ? null : !filter.getCreatedBySystem()))
                .and(JooqFilterSupport.range(PERMISSIONS.DISPLAY_ORDER, filter.getDisplayOrderMin(), filter.getDisplayOrderMax()))
                .and(filter.getRoleCode() == null ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(ROLE_PERMISSIONS)
                        .where(ROLE_PERMISSIONS.PERMISSION_CODE.eq(PERMISSIONS.CODE))
                        .and(ROLE_PERMISSIONS.ROLE_CODE.eq(filter.getRoleCode().toUpperCase(Locale.ROOT)))
                        .and(ROLE_PERMISSIONS.DELETED_AT.isNull())));
    }

    @Override
    protected PermissionEntity toEntity(PermissionsRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(PermissionEntity entity, PermissionsRecord record) {
        mapper.fillRecord(entity, record);
    }

    private static @Nullable String normalizeLower(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped.toLowerCase(Locale.ROOT);
    }

    private static @Nullable String normalizeUpper(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped.toUpperCase(Locale.ROOT);
    }

    private static Set<String> distinctLower(Collection<String> codes) {
        Objects.requireNonNull(codes, "codes");
        Set<String> distinct = new LinkedHashSet<>(codes.size());
        for (String code : codes) {
            String normalized = normalizeLower(code);
            if (normalized != null) {
                distinct.add(normalized);
            }
        }
        if (distinct.size() > MAX_IDS_PER_CALL) {
            throw new IllegalArgumentException("At most " + MAX_IDS_PER_CALL + " codes per call, got " + distinct.size());
        }
        return distinct;
    }
}