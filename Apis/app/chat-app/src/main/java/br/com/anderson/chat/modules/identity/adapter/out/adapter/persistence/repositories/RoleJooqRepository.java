package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLES;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;

import br.com.anderson.chat.modules.identity.application.dto.role.filter.RoleFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.RoleRepository;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RolesRecord;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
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
public class RoleJooqRepository extends AbstractJooqRepository<RolesRecord, RoleEntity, RoleFilterDTO>
        implements RoleRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", ROLES.CREATED_AT,
            "updatedAt", ROLES.UPDATED_AT,
            "code", ROLES.CODE,
            "name", ROLES.NAME,
            "displayOrder", ROLES.DISPLAY_ORDER);

    public RoleJooqRepository(DSLContext dsl, Clock clock) {
        super(dsl, ROLES, new JooqFilterSupport.BaseFields(
                ROLES.ID, ROLES.VERSION, ROLES.CREATED_AT, ROLES.UPDATED_AT, ROLES.DELETED_AT), clock);
    }

    @Override
    public Optional<RoleEntity> findByCode(String code) {
        String normalized = normalizeCode(code);
        if (normalized == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(ROLES)
                .where(ROLES.CODE.eq(normalized))
                .and(ROLES.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<RoleEntity> findByCodeWithDeleted(String code) {
        String normalized = normalizeCode(code);
        if (normalized == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(ROLES)
                .where(ROLES.CODE.eq(normalized))
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Map<String, RoleEntity> findAllByCodes(Collection<String> codes) {
        Set<String> distinct = distinctCodes(codes);
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return dsl.selectFrom(ROLES)
                .where(ROLES.CODE.in(distinct))
                .and(ROLES.DELETED_AT.isNull())
                .fetch()
                .stream()
                .map(this::toEntity)
                .collect(Collectors.toUnmodifiableMap(RoleEntity::getCode, Function.identity()));
    }

    @Override
    public boolean existsByCode(String code) {
        String normalized = normalizeCode(code);
        return normalized != null && dsl.fetchExists(ROLES, ROLES.CODE.eq(normalized));
    }

    @Override
    public List<RoleEntity> findAllEffective() {
        return dsl.selectFrom(ROLES)
                .where(ROLES.DELETED_AT.isNull())
                .and(ROLES.IS_ACTIVE.isTrue())
                .orderBy(ROLES.DISPLAY_ORDER.asc(), ROLES.CODE.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public List<RoleEntity> findEffectiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.select(ROLES.fields())
                .from(ROLES)
                .join(USER_ROLES).on(USER_ROLES.ROLE_CODE.eq(ROLES.CODE))
                .where(USER_ROLES.USER_ID.eq(userId))
                .and(USER_ROLES.DELETED_AT.isNull())
                .and(ROLES.DELETED_AT.isNull())
                .and(ROLES.IS_ACTIVE.isTrue())
                .orderBy(ROLES.DISPLAY_ORDER.asc(), ROLES.CODE.asc())
                .fetchInto(ROLES)
                .map(this::toEntity);
    }

    @Override
    public boolean softDeleteById(UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        OffsetDateTime now = now();
        return dsl.update(ROLES)
                .set(ROLES.DELETED_AT, now)
                .set(ROLES.UPDATED_AT, now)
                .set(ROLES.VERSION, ROLES.VERSION.plus(1L))
                .where(ROLES.ID.eq(id))
                .and(ROLES.VERSION.eq(expectedVersion))
                .and(ROLES.DELETED_AT.isNull())
                .and(ROLES.IS_SYSTEM.isFalse())
                .execute() == 1;
    }

    @Override
    public int softDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        OffsetDateTime now = now();
        return dsl.update(ROLES)
                .set(ROLES.DELETED_AT, now)
                .set(ROLES.UPDATED_AT, now)
                .set(ROLES.VERSION, ROLES.VERSION.plus(1L))
                .where(ROLES.ID.in(distinct))
                .and(ROLES.DELETED_AT.isNull())
                .and(ROLES.IS_SYSTEM.isFalse())
                .execute();
    }

    @Override
    public boolean forceDeleteById(UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.deleteFrom(ROLES)
                .where(ROLES.ID.eq(id))
                .and(ROLES.IS_SYSTEM.isFalse())
                .execute() == 1;
    }

    @Override
    public int forceDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        return dsl.deleteFrom(ROLES)
                .where(ROLES.ID.in(distinct))
                .and(ROLES.IS_SYSTEM.isFalse())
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
    protected Condition filterConditions(RoleFilterDTO filter) {
        return JooqMatchSupport.match(ROLES.CODE, filter.getCode(), filter.getCodeMatch())
                .and(filter.getCodes().isEmpty() ? DSL.noCondition()
                        : ROLES.CODE.in(filter.getCodes().stream().map(c -> c.toUpperCase(Locale.ROOT)).toList()))
                .and(JooqMatchSupport.match(ROLES.NAME, filter.getName(), filter.getNameMatch()))
                .and(JooqMatchSupport.match(ROLES.DESCRIPTION, filter.getDescription(), filter.getDescriptionMatch()))
                .and(filter.getIconKey() == null ? DSL.noCondition() : ROLES.ICON_KEY.equalIgnoreCase(filter.getIconKey()))
                .and(filter.getColorKey() == null ? DSL.noCondition() : ROLES.COLOR_KEY.equalIgnoreCase(filter.getColorKey()))
                .and(filter.getActive() == null ? DSL.noCondition() : ROLES.IS_ACTIVE.eq(filter.getActive()))
                .and(filter.getSystem() == null ? DSL.noCondition() : ROLES.IS_SYSTEM.eq(filter.getSystem()))
                .and(filter.getCreatedBy() == null ? DSL.noCondition() : ROLES.CREATED_BY.eq(filter.getCreatedBy()))
                .and(JooqMatchSupport.presence(ROLES.CREATED_BY,
                        filter.getCreatedBySystem() == null ? null : !filter.getCreatedBySystem()))
                .and(JooqFilterSupport.range(ROLES.DISPLAY_ORDER, filter.getDisplayOrderMin(), filter.getDisplayOrderMax()))
                .and(filter.getPermissionCode() == null ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(ROLE_PERMISSIONS)
                        .where(ROLE_PERMISSIONS.ROLE_CODE.eq(ROLES.CODE))
                        .and(ROLE_PERMISSIONS.PERMISSION_CODE.eq(filter.getPermissionCode().toLowerCase(Locale.ROOT)))
                        .and(ROLE_PERMISSIONS.DELETED_AT.isNull())));
    }

    @Override
    protected RoleEntity toEntity(RolesRecord record) {
        return RoleEntity.builder()
                .id(record.getId())
                .version(record.getVersion())
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .deletedAt(record.getDeletedAt())
                .code(record.getCode())
                .name(record.getName())
                .description(record.getDescription())
                .displayOrder(record.getDisplayOrder())
                .active(record.getIsActive())
                .system(record.getIsSystem())
                .iconKey(record.getIconKey())
                .colorKey(record.getColorKey())
                .createdBy(record.getCreatedBy())
                .build();
    }

    @Override
    protected void fillRecord(RoleEntity entity, RolesRecord record) {
        record.setId(entity.getId());
        record.setVersion(entity.getVersion());
        record.setCreatedAt(entity.getCreatedAt());
        record.setUpdatedAt(entity.getUpdatedAt());
        record.setDeletedAt(entity.getDeletedAt());
        record.setCode(entity.getCode());
        record.setName(entity.getName());
        record.setDescription(entity.getDescription());
        record.setDisplayOrder(entity.getDisplayOrder());
        record.setIsActive(entity.isActive());
        record.setIsSystem(entity.isSystem());
        record.setIconKey(entity.getIconKey());
        record.setColorKey(entity.getColorKey());
        record.setCreatedBy(entity.getCreatedBy());
    }

    private static @Nullable String normalizeCode(@Nullable String code) {
        if (code == null) {
            return null;
        }
        String stripped = code.strip();
        return stripped.isEmpty() ? null : stripped.toUpperCase(Locale.ROOT);
    }

    private static Set<String> distinctCodes(Collection<String> codes) {
        Objects.requireNonNull(codes, "codes");
        Set<String> distinct = new LinkedHashSet<>(codes.size());
        for (String code : codes) {
            String normalized = normalizeCode(code);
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