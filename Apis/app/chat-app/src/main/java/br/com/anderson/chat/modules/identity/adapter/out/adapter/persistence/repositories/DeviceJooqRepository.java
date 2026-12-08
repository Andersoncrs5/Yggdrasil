package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.DEVICES;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USERS;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.DevicePersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.device.filter.DeviceFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.DevicesRecord;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DeviceJooqRepository extends AbstractJooqRepository<DevicesRecord, DeviceEntity, DeviceFilterDTO>
        implements DeviceRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", DEVICES.CREATED_AT,
            "updatedAt", DEVICES.UPDATED_AT,
            "lastSeenAt", DEVICES.LAST_SEEN_AT,
            "revokedAt", DEVICES.REVOKED_AT,
            "name", DEVICES.NAME,
            "platform", DEVICES.PLATFORM);

    private final DevicePersistenceMapper mapper;

    public DeviceJooqRepository(DSLContext dsl, Clock clock, DevicePersistenceMapper mapper) {
        super(dsl, DEVICES, new JooqFilterSupport.BaseFields(
                DEVICES.ID, DEVICES.VERSION, DEVICES.CREATED_AT, DEVICES.UPDATED_AT, DEVICES.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<DeviceEntity> findActiveByIdAndUserId(UUID deviceId, UUID userId) {
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(userId, "userId");
        return dsl.selectFrom(DEVICES)
                .where(DEVICES.ID.eq(deviceId))
                .and(DEVICES.USER_ID.eq(userId))
                .and(isActive())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public List<DeviceEntity> findAllActiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.selectFrom(DEVICES)
                .where(DEVICES.USER_ID.eq(userId))
                .and(isActive())
                .orderBy(DEVICES.LAST_SEEN_AT.desc().nullsLast(), DEVICES.CREATED_AT.desc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public long countActiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.fetchCount(DEVICES, DEVICES.USER_ID.eq(userId).and(isActive()));
    }

    @Override
    public List<DeviceEntity> findAllActiveWithPushByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.selectFrom(DEVICES)
                .where(DEVICES.USER_ID.eq(userId))
                .and(isActive())
                .and(DEVICES.PUSH_TOKEN.isNotNull())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public Optional<DeviceEntity> findActiveByPushToken(String pushToken) {
        String normalized = normalize(pushToken);
        if (normalized == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(DEVICES)
                .where(DEVICES.PUSH_TOKEN.eq(normalized))
                .and(isActive())
                .orderBy(DEVICES.UPDATED_AT.desc())
                .limit(1)
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public int clearPushToken(String pushToken, @Nullable UUID exceptDeviceId) {
        String normalized = normalize(pushToken);
        if (normalized == null) {
            return 0;
        }
        return dsl.update(DEVICES)
                .setNull(DEVICES.PUSH_PROVIDER)
                .setNull(DEVICES.PUSH_TOKEN)
                .set(DEVICES.UPDATED_AT, now())
                .set(DEVICES.VERSION, DEVICES.VERSION.plus(1L))
                .where(DEVICES.PUSH_TOKEN.eq(normalized))
                .and(exceptDeviceId == null ? DSL.noCondition() : DEVICES.ID.ne(exceptDeviceId))
                .execute();
    }

    @Override
    public int revokeAllByUserId(UUID userId, @Nullable UUID exceptDeviceId) {
        Objects.requireNonNull(userId, "userId");
        OffsetDateTime now = now();
        return dsl.update(DEVICES)
                .set(DEVICES.REVOKED_AT, now)
                .setNull(DEVICES.PUSH_PROVIDER)
                .setNull(DEVICES.PUSH_TOKEN)
                .set(DEVICES.UPDATED_AT, now)
                .set(DEVICES.VERSION, DEVICES.VERSION.plus(1L))
                .where(DEVICES.USER_ID.eq(userId))
                .and(isActive())
                .and(exceptDeviceId == null ? DSL.noCondition() : DEVICES.ID.ne(exceptDeviceId))
                .execute();
    }

    @Override
    public boolean updateLastSeen(UUID deviceId, OffsetDateTime lastSeenAt) {
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
        return dsl.update(DEVICES)
                .set(DEVICES.LAST_SEEN_AT, lastSeenAt)
                .where(DEVICES.ID.eq(deviceId))
                .and(isActive())
                .execute() == 1;
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected Condition filterConditions(DeviceFilterDTO filter) {
        return (filter.getUserId() == null ? DSL.noCondition() : DEVICES.USER_ID.eq(filter.getUserId()))
                .and(filter.getPlatforms().isEmpty() ? DSL.noCondition()
                        : DEVICES.PLATFORM.in(filter.getPlatforms().stream().map(DevicePlatformEnum::dbValue).toList()))
                .and(filter.getPushProviders().isEmpty() ? DSL.noCondition()
                        : DEVICES.PUSH_PROVIDER.in(filter.getPushProviders().stream().map(PushProviderEnum::dbValue).toList()))
                .and(JooqMatchSupport.presence(DEVICES.PUSH_TOKEN, filter.getHasPushToken()))
                .and(JooqMatchSupport.presence(DEVICES.REVOKED_AT, filter.getRevoked()))
                .and(JooqMatchSupport.match(DEVICES.NAME, filter.getName(), filter.getNameMatch()))
                .and(JooqMatchSupport.match(DEVICES.APP_VERSION, filter.getAppVersion(), filter.getAppVersionMatch()))
                .and(JooqFilterSupport.range(DEVICES.LAST_SEEN_AT, filter.getLastSeenAtMin(), filter.getLastSeenAtMax()))
                .and(JooqFilterSupport.range(DEVICES.REVOKED_AT, filter.getRevokedAtMin(), filter.getRevokedAtMax()))
                .and(filter.getUser().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(USERS)
                        .where(USERS.ID.eq(DEVICES.USER_ID))
                        .and(userCriteria(filter.getUser()))));
    }

    @Override
    protected DeviceEntity toEntity(DevicesRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(DeviceEntity entity, DevicesRecord record) {
        mapper.fillRecord(entity, record);
    }

    private static Condition isActive() {
        return DEVICES.DELETED_AT.isNull().and(DEVICES.REVOKED_AT.isNull());
    }

    private static Condition userCriteria(UserCriteriaDTO c) {
        return JooqMatchSupport.match(USERS.USERNAME, c.getUsername(), c.getUsernameMatch())
                .and(JooqMatchSupport.match(USERS.PHONE, c.getPhone(), c.getPhoneMatch()))
                .and(JooqMatchSupport.match(USERS.EMAIL, c.getEmail(), c.getEmailMatch()))
                .and(JooqMatchSupport.match(USERS.DISPLAY_NAME, c.getDisplayName(), c.getDisplayNameMatch()))
                .and(c.getStatuses().isEmpty() ? DSL.noCondition()
                        : USERS.STATUS.in(c.getStatuses().stream().map(UserStatusEnum::dbValue).toList()));
    }

    private static @Nullable String normalize(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}