package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USERS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.WEBAUTHN_CREDENTIALS;

import br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper.WebauthnCredentialPersistenceMapper;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.filter.WebauthnCredentialFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.persistence.AbstractJooqRepository;
import br.com.anderson.chat.shared.persistence.JooqFilterSupport;
import br.com.anderson.chat.shared.persistence.JooqMatchSupport;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.WebauthnCredentialsRecord;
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
public class WebauthnCredentialJooqRepository
        extends AbstractJooqRepository<WebauthnCredentialsRecord, WebauthnCredentialEntity, WebauthnCredentialFilterDTO>
        implements WebauthnCredentialRepository {

    private static final Map<String, Field<?>> SORTABLE = Map.of(
            "createdAt", WEBAUTHN_CREDENTIALS.CREATED_AT,
            "updatedAt", WEBAUTHN_CREDENTIALS.UPDATED_AT,
            "lastUsedAt", WEBAUTHN_CREDENTIALS.LAST_USED_AT,
            "label", WEBAUTHN_CREDENTIALS.LABEL,
            "signCount", WEBAUTHN_CREDENTIALS.SIGN_COUNT);

    private final WebauthnCredentialPersistenceMapper mapper;

    public WebauthnCredentialJooqRepository(DSLContext dsl,
                                            Clock clock,
                                            WebauthnCredentialPersistenceMapper mapper) {
        super(dsl, WEBAUTHN_CREDENTIALS, new JooqFilterSupport.BaseFields(
                WEBAUTHN_CREDENTIALS.ID, WEBAUTHN_CREDENTIALS.VERSION, WEBAUTHN_CREDENTIALS.CREATED_AT,
                WEBAUTHN_CREDENTIALS.UPDATED_AT, WEBAUTHN_CREDENTIALS.DELETED_AT), clock);
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<WebauthnCredentialEntity> findByCredentialId(byte[] credentialId) {
        if (credentialId == null || credentialId.length == 0) {
            return Optional.empty();
        }
        return dsl.selectFrom(WEBAUTHN_CREDENTIALS)
                .where(WEBAUTHN_CREDENTIALS.CREDENTIAL_ID.eq(credentialId))
                .and(WEBAUTHN_CREDENTIALS.DELETED_AT.isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public boolean existsByCredentialId(byte[] credentialId) {
        if (credentialId == null || credentialId.length == 0) {
            return false;
        }
        return dsl.fetchExists(WEBAUTHN_CREDENTIALS, WEBAUTHN_CREDENTIALS.CREDENTIAL_ID.eq(credentialId));
    }

    @Override
    public List<WebauthnCredentialEntity> findAllActiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.selectFrom(WEBAUTHN_CREDENTIALS)
                .where(WEBAUTHN_CREDENTIALS.USER_ID.eq(userId))
                .and(WEBAUTHN_CREDENTIALS.DELETED_AT.isNull())
                .orderBy(WEBAUTHN_CREDENTIALS.CREATED_AT.asc(), WEBAUTHN_CREDENTIALS.ID.asc())
                .fetch()
                .map(this::toEntity);
    }

    @Override
    public long countActiveByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return dsl.fetchCount(WEBAUTHN_CREDENTIALS,
                WEBAUTHN_CREDENTIALS.USER_ID.eq(userId).and(WEBAUTHN_CREDENTIALS.DELETED_AT.isNull()));
    }

    @Override
    public boolean recordAssertion(UUID id, long newSignCount, boolean backupState, boolean userVerified) {
        Objects.requireNonNull(id, "id");
        if (newSignCount < 0) {
            throw new IllegalArgumentException("newSignCount must be >= 0");
        }
        OffsetDateTime now = now();
        Field<Boolean> uvInitialized = userVerified ? DSL.inline(true) : WEBAUTHN_CREDENTIALS.UV_INITIALIZED;
        Condition counterAdvanced = newSignCount == 0
                ? WEBAUTHN_CREDENTIALS.SIGN_COUNT.eq(0L)
                : WEBAUTHN_CREDENTIALS.SIGN_COUNT.lt(newSignCount);
        return dsl.update(WEBAUTHN_CREDENTIALS)
                .set(WEBAUTHN_CREDENTIALS.SIGN_COUNT, newSignCount)
                .set(WEBAUTHN_CREDENTIALS.BACKUP_STATE, backupState)
                .set(WEBAUTHN_CREDENTIALS.UV_INITIALIZED, uvInitialized)
                .set(WEBAUTHN_CREDENTIALS.LAST_USED_AT, now)
                .set(WEBAUTHN_CREDENTIALS.UPDATED_AT, now)
                .set(WEBAUTHN_CREDENTIALS.VERSION, WEBAUTHN_CREDENTIALS.VERSION.plus(1L))
                .where(WEBAUTHN_CREDENTIALS.ID.eq(id))
                .and(WEBAUTHN_CREDENTIALS.DELETED_AT.isNull())
                .and(counterAdvanced)
                .execute() == 1;
    }

    @Override
    public boolean softDeleteByIdAndUserId(UUID id, UUID userId) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        return softDeleteWhere(WEBAUTHN_CREDENTIALS.ID.eq(id).and(WEBAUTHN_CREDENTIALS.USER_ID.eq(userId))) == 1;
    }

    @Override
    public int softDeleteAllByUserId(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        return softDeleteWhere(WEBAUTHN_CREDENTIALS.USER_ID.eq(userId));
    }

    @Override
    protected Map<String, Field<?>> sortableFields() {
        return SORTABLE;
    }

    @Override
    protected SortOrder defaultSort() {
        return SortOrder.desc("createdAt");
    }

    @Override
    protected Condition filterConditions(WebauthnCredentialFilterDTO filter) {
        return (filter.getUserId() == null ? DSL.noCondition() : WEBAUTHN_CREDENTIALS.USER_ID.eq(filter.getUserId()))
                .and(JooqMatchSupport.match(WEBAUTHN_CREDENTIALS.LABEL, filter.getLabel(), filter.getLabelMatch()))
                .and(filter.getAaguid() == null ? DSL.noCondition() : WEBAUTHN_CREDENTIALS.AAGUID.eq(filter.getAaguid()))
                .and(filter.getBackupEligible() == null ? DSL.noCondition()
                        : WEBAUTHN_CREDENTIALS.BACKUP_ELIGIBLE.eq(filter.getBackupEligible()))
                .and(filter.getBackupState() == null ? DSL.noCondition()
                        : WEBAUTHN_CREDENTIALS.BACKUP_STATE.eq(filter.getBackupState()))
                .and(filter.getUvInitialized() == null ? DSL.noCondition()
                        : WEBAUTHN_CREDENTIALS.UV_INITIALIZED.eq(filter.getUvInitialized()))
                .and(JooqMatchSupport.presence(WEBAUTHN_CREDENTIALS.LAST_USED_AT, filter.getUsed()))
                .and(JooqFilterSupport.range(WEBAUTHN_CREDENTIALS.LAST_USED_AT, filter.getLastUsedAtMin(), filter.getLastUsedAtMax()))
                .and(filter.getUser().isEmpty() ? DSL.noCondition()
                        : DSL.exists(DSL.selectOne()
                        .from(USERS)
                        .where(USERS.ID.eq(WEBAUTHN_CREDENTIALS.USER_ID))
                        .and(userCriteria(filter.getUser()))));
    }

    @Override
    protected WebauthnCredentialEntity toEntity(WebauthnCredentialsRecord record) {
        return mapper.toEntity(record);
    }

    @Override
    protected void fillRecord(WebauthnCredentialEntity entity, WebauthnCredentialsRecord record) {
        mapper.fillRecord(entity, record);
    }

    private int softDeleteWhere(Condition condition) {
        OffsetDateTime now = now();
        return dsl.update(WEBAUTHN_CREDENTIALS)
                .set(WEBAUTHN_CREDENTIALS.DELETED_AT, now)
                .set(WEBAUTHN_CREDENTIALS.UPDATED_AT, now)
                .set(WEBAUTHN_CREDENTIALS.VERSION, WEBAUTHN_CREDENTIALS.VERSION.plus(1L))
                .where(condition)
                .and(WEBAUTHN_CREDENTIALS.DELETED_AT.isNull())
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