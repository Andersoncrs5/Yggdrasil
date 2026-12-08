package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.REFRESH_TOKENS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USERS;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.RefreshTokenPersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter.RefreshTokenFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RefreshTokensRecord;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RefreshTokenJooqRepository
        extends AbstractJooqRepository<RefreshTokensRecord, RefreshTokenEntity, RefreshTokenFilterDTO>
        implements RefreshTokenRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", REFRESH_TOKENS.CREATED_AT,
            "updatedAt", REFRESH_TOKENS.UPDATED_AT,
            "issuedAt", REFRESH_TOKENS.ISSUED_AT,
            "expiresAt", REFRESH_TOKENS.EXPIRES_AT,
            "rotatedAt", REFRESH_TOKENS.ROTATED_AT,
            "revokedAt", REFRESH_TOKENS.REVOKED_AT);

    private final RefreshTokenPersistenceMapper mapper;

    public RefreshTokenJooqRepository(DSLContext dsl, Clock clock, RefreshTokenPersistenceMapper mapper) {
        super(dsl, REFRESH_TOKENS, new JooqFilterSupport.BaseFields(
                REFRESH_TOKENS.ID, REFRESH_TOKENS.VERSION, REFRESH_TOKENS.CREATED_AT,
                REFRESH_TOKENS.UPDATED_AT, REFRESH_TOKENS.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public int revokeAllByUserIdExceptDevice(UUID userId, UUID exceptDeviceId, RefreshTokenRevokedReasonEnum reason) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(exceptDeviceId, "exceptDeviceId");
        Objects.requireNonNull(reason, "reason");
        OffsetDateTime now = now();
        return dsl.update(REFRESH_TOKENS)
                .set(REFRESH_TOKENS.REVOKED_AT, now)
                .set(REFRESH_TOKENS.REVOKED_REASON, reason.dbValue())
                .set(REFRESH_TOKENS.UPDATED_AT, now)
                .set(REFRESH_TOKENS.VERSION, REFRESH_TOKENS.VERSION.plus(1L))
                .where(REFRESH_TOKENS.USER_ID.eq(userId))
                .and(REFRESH_TOKENS.DEVICE_ID.ne(exceptDeviceId))
                .and(REFRESH_TOKENS.REVOKED_AT.isNull())
                .execute();
    }

    @Override
    public Optional<RefreshTokenEntity> findByTokenHash(byte[] tokenHash) {
        Objects.requireNonNull(tokenHash, "tokenHash");
        if (tokenHash.length != RefreshTokenEntity.TOKEN_HASH_LENGTH) {
            return Optional.empty();
        }
        return dsl.selectFrom(REFRESH_TOKENS)
                .where(REFRESH_TOKENS.TOKEN_HASH.eq(tokenHash))
                .and(REFRESH_TOKENS.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public List<RefreshTokenEntity> findAllByFamilyId(UUID familyId) {
        Objects.requireNonNull(familyId, "familyId");
        return dsl.selectFrom(REFRESH_TOKENS)
                .where(REFRESH_TOKENS.FAMILY_ID.eq(familyId))
                .and(REFRESH_TOKENS.DELETED_AT.isNull())
                .orderBy(REFRESH_TOKENS.ISSUED_AT.asc(), REFRESH_TOKENS.ID.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public boolean rotate(RefreshTokenEntity current, RefreshTokenEntity successor) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(successor, "successor");
        if (current.getRotatedAt() == null || !successor.getId().equals(current.getReplacedBy())) {
            throw new IllegalArgumentException("current must be rotated in the domain and point to the successor");
        }

        boolean rotated = dsl.transactionResult(configuration -> {
            DSLContext tx = DSL.using(configuration);

            int rows = tx.update(REFRESH_TOKENS)
                    .set(REFRESH_TOKENS.ROTATED_AT, current.getRotatedAt())
                    .set(REFRESH_TOKENS.REPLACED_BY, current.getReplacedBy())
                    .set(REFRESH_TOKENS.UPDATED_AT, current.getUpdatedAt())
                    .set(REFRESH_TOKENS.VERSION, REFRESH_TOKENS.VERSION.plus(1L))
                    .where(REFRESH_TOKENS.ID.eq(current.getId()))
                    .and(REFRESH_TOKENS.VERSION.eq(current.getVersion()))
                    .and(REFRESH_TOKENS.ROTATED_AT.isNull())
                    .and(REFRESH_TOKENS.REVOKED_AT.isNull())
                    .and(REFRESH_TOKENS.DELETED_AT.isNull())
                    .execute();

            if (rows != 1) {
                return false;
            }

            tx.insertInto(REFRESH_TOKENS).set(toRecord(successor)).execute();
            return true;
        });

        if (rotated) {
            current.incrementVersion();
        }
        return rotated;
    }

    @Override
    public int revokeFamily(UUID familyId, RefreshTokenRevokedReasonEnum reason) {
        Objects.requireNonNull(familyId, "familyId");
        return revokeWhere(REFRESH_TOKENS.FAMILY_ID.eq(familyId), reason);
    }

    @Override
    public int revokeAllByDeviceId(UUID deviceId, RefreshTokenRevokedReasonEnum reason) {
        Objects.requireNonNull(deviceId, "deviceId");
        return revokeWhere(REFRESH_TOKENS.DEVICE_ID.eq(deviceId), reason);
    }

    @Override
    public int revokeAllByUserId(UUID userId, RefreshTokenRevokedReasonEnum reason) {
        Objects.requireNonNull(userId, "userId");
        return revokeWhere(REFRESH_TOKENS.USER_ID.eq(userId), reason);
    }

    @Override
    public int deleteExpiredBefore(OffsetDateTime cutoff, int batchSize) {
        Objects.requireNonNull(cutoff, "cutoff");
        if (batchSize < 1) {
            throw new IllegalArgumentException("batchSize must be >= 1");
        }
        return dsl.deleteFrom(REFRESH_TOKENS)
                .where(REFRESH_TOKENS.ID.in(
                        DSL.select(REFRESH_TOKENS.ID)
                                .from(REFRESH_TOKENS)
                                .where(REFRESH_TOKENS.EXPIRES_AT.lt(cutoff))
                                .limit(batchSize)))
                .execute();
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected SortOrder defaultSort() {
        return SortOrder.desc("issuedAt");
    }

    @Override
    protected Condition filterConditions(RefreshTokenFilterDTO filter) {
        OffsetDateTime now = now();
        return (filter.getUserId() == null ? DSL.noCondition() : REFRESH_TOKENS.USER_ID.eq(filter.getUserId()))
                .and(filter.getDeviceId() == null ? DSL.noCondition() : REFRESH_TOKENS.DEVICE_ID.eq(filter.getDeviceId()))
                .and(filter.getFamilyId() == null ? DSL.noCondition() : REFRESH_TOKENS.FAMILY_ID.eq(filter.getFamilyId()))
                .and(JooqMatchSupport.presence(REFRESH_TOKENS.REVOKED_AT, filter.getRevoked()))
                .and(JooqMatchSupport.presence(REFRESH_TOKENS.ROTATED_AT, filter.getRotated()))
                .and(filter.getExpired() == null ? DSL.noCondition()
                        : filter.getExpired() ? REFRESH_TOKENS.EXPIRES_AT.le(now) : REFRESH_TOKENS.EXPIRES_AT.gt(now))
                .and(filter.getRevokedReasons().isEmpty() ? DSL.noCondition()
                        : REFRESH_TOKENS.REVOKED_REASON.in(filter.getRevokedReasons().stream()
                        .map(RefreshTokenRevokedReasonEnum::dbValue).toList()))
                .and(JooqFilterSupport.range(REFRESH_TOKENS.ISSUED_AT, filter.getIssuedAtMin(), filter.getIssuedAtMax()))
                .and(JooqFilterSupport.range(REFRESH_TOKENS.EXPIRES_AT, filter.getExpiresAtMin(), filter.getExpiresAtMax()))
                .and(filter.getUser().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(USERS)
                        .where(USERS.ID.eq(REFRESH_TOKENS.USER_ID))
                        .and(userCriteria(filter.getUser()))));
    }

    @Override
    protected RefreshTokenEntity toEntity(RefreshTokensRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(RefreshTokenEntity entity, RefreshTokensRecord record) {
        mapper.fillRecord(entity, record);
    }

    private int revokeWhere(Condition condition, RefreshTokenRevokedReasonEnum reason) {
        Objects.requireNonNull(reason, "reason");
        OffsetDateTime now = now();
        return dsl.update(REFRESH_TOKENS)
                .set(REFRESH_TOKENS.REVOKED_AT, now)
                .set(REFRESH_TOKENS.REVOKED_REASON, reason.dbValue())
                .set(REFRESH_TOKENS.UPDATED_AT, now)
                .set(REFRESH_TOKENS.VERSION, REFRESH_TOKENS.VERSION.plus(1L))
                .where(condition)
                .and(REFRESH_TOKENS.REVOKED_AT.isNull())
                .and(REFRESH_TOKENS.DELETED_AT.isNull())
                .execute();
    }

    private static Condition userCriteria(UserCriteriaDTO c) {
        return JooqMatchSupport.match(USERS.USERNAME, c.getUsername(), c.getUsernameMatch())
                .and(JooqMatchSupport.match(USERS.PHONE, c.getPhone(), c.getPhoneMatch()))
                .and(JooqMatchSupport.match(USERS.EMAIL, c.getEmail(), c.getEmailMatch()))
                .and(JooqMatchSupport.match(USERS.DISPLAY_NAME, c.getDisplayName(), c.getDisplayNameMatch()))
                .and(c.getStatuses().isEmpty() ? DSL.noCondition()
                        : USERS.STATUS.in(c.getStatuses().stream().map(UserStatusEnum::dbValue).toList()));
    }
}