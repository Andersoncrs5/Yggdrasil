package br.com.anderson.chat.shared.persistence;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;
import br.com.anderson.chat.shared.bases.repository.enums.RestoreOutcomeEnum;
import br.com.anderson.chat.shared.bases.repository.enums.SoftDeleteOutcomeEnum;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.page.SortOrder;
import br.com.anderson.chat.shared.result.Result;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Query;
import org.jooq.Record2;
import org.jooq.SortField;
import org.jooq.Table;
import org.jooq.UpdatableRecord;
import org.jooq.impl.DSL;
import org.jspecify.annotations.NonNull;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public abstract class AbstractJooqRepository<R extends UpdatableRecord<R>, T extends BaseEntity, F extends FilterBaseDTO>
        implements GenericRepository<T, F> {

    public static final int MAX_IDS_PER_CALL = 1000;

    protected final DSLContext dsl;
    protected final Table<R> table;
    protected final JooqFilterSupport.BaseFields fields;
    protected final Clock clock;

    protected AbstractJooqRepository(DSLContext dsl, Table<R> table, JooqFilterSupport.BaseFields fields, Clock clock) {
        this.dsl = Objects.requireNonNull(dsl, "dsl");
        this.table = Objects.requireNonNull(table, "table");
        this.fields = Objects.requireNonNull(fields, "fields");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    protected abstract T toEntity(R record);

    protected abstract void fillRecord(T entity, R record);

    protected abstract Map<String, Field<?>> sortableFields();

    protected SortOrder defaultSort() {
        return SortOrder.desc("createdAt");
    }

    protected Condition filterConditions(F filter) {
        return DSL.noCondition();
    }

    @Override
    public T insert(T entity) {
        Objects.requireNonNull(entity, "entity");
        dsl.insertInto(table).set(toRecord(entity)).execute();
        return entity;
    }

    @Override
    public boolean insertIfAbsent(T entity) {
        Objects.requireNonNull(entity, "entity");
        return dsl.insertInto(table)
                .set(toRecord(entity))
                .onConflictDoNothing()
                .execute() == 1;
    }

    @Override
    public List<T> insertAll(Collection<T> entities) {
        Objects.requireNonNull(entities, "entities");
        if (entities.isEmpty()) {
            return List.of();
        }
        List<R> records = entities.stream().map(this::toRecord).toList();
        dsl.batchInsert(records).execute();
        return List.copyOf(entities);
    }

    @Override
    public T update(T entity) {
        Objects.requireNonNull(entity, "entity");

        if (updateQuery(entity).execute() == 0) {
            throw new OptimisticLockingFailureException(
                    table.getName() + " " + entity.getId() + " was modified or removed by another operation");
        }

        entity.incrementVersion();
        return entity;
    }

    @Override
    public List<T> updateAll(Collection<T> entities) {
        Objects.requireNonNull(entities, "entities");
        if (entities.isEmpty()) {
            return List.of();
        }
        requireActiveTransaction("updateAll");

        List<T> items = List.copyOf(entities);
        distinctIds(items.stream().map(BaseEntity::getId).toList());
        if (items.stream().map(BaseEntity::getId).distinct().count() != items.size()) {
            throw new IllegalArgumentException("updateAll cannot receive the same entity twice");
        }

        List<Query> queries = items.stream().map(this::updateQuery).toList();
        int[] rows = dsl.batch(queries).execute();

        List<UUID> stale = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (rows[i] == 0) {
                stale.add(items.get(i).getId());
            }
        }
        if (!stale.isEmpty()) {
            throw new OptimisticLockingFailureException(
                    table.getName() + " " + stale + " were modified or removed by another operation");
        }

        items.forEach(BaseEntity::incrementVersion);
        return items;
    }

    @Override
    public Optional<T> findById(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.selectFrom(table)
                .where(fields.id().eq(id))
                .and(fields.deletedAt().isNull())
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<T> findByIdWithDeleted(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.selectFrom(table)
                .where(fields.id().eq(id))
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<T> findByIdAndVersionForUpdate(@NonNull UUID id, long version) {
        Objects.requireNonNull(id, "id");
        requireActiveTransaction("findByIdAndVersionForUpdate");
        return dsl.selectFrom(table)
                .where(fields.id().eq(id))
                .and(fields.version().eq(version))
                .and(fields.deletedAt().isNull())
                .forUpdate()
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<T> findByIdForUpdate(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        requireActiveTransaction("findByIdForUpdate");
        return dsl.selectFrom(table)
                .where(fields.id().eq(id))
                .and(fields.deletedAt().isNull())
                .forUpdate()
                .fetchOptional()
                .map(this::toEntity);
    }

    @Override
    public Optional<Long> findVersionById(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.select(fields.version())
                .from(table)
                .where(fields.id().eq(id))
                .and(fields.deletedAt().isNull())
                .fetchOptional(fields.version());
    }

    @Override
    public Map<UUID, T> findAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return dsl.selectFrom(table)
                .where(fields.id().in(distinct))
                .and(fields.deletedAt().isNull())
                .fetch()
                .stream()
                .map(this::toEntity)
                .collect(Collectors.toUnmodifiableMap(BaseEntity::getId, Function.identity()));
    }

    @Override
    public Set<UUID> findMissingIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return Set.of();
        }
        Set<UUID> found = dsl.select(fields.id())
                .from(table)
                .where(fields.id().in(distinct))
                .and(fields.deletedAt().isNull())
                .fetchSet(fields.id());

        Set<UUID> missing = new LinkedHashSet<>(distinct);
        missing.removeAll(found);
        return java.util.Collections.unmodifiableSet(missing);
    }

    @Override
    public Result<Page<T>> search(F filter) {
        Objects.requireNonNull(filter, "filter");

        Result<List<SortField<?>>> orderBy =
                JooqFilterSupport.sortFields(filter, sortableFields(), defaultSort(), fields.id());
        if (orderBy.isFailure()) {
            return orderBy.propagate();
        }

        Condition where = searchCondition(filter);

        long total = dsl.fetchCount(table, where);
        if (total == 0) {
            return Result.ok(Page.empty(filter));
        }

        List<T> content = dsl.selectFrom(table)
                .where(where)
                .orderBy(orderBy.requireData())
                .limit(filter.getSize())
                .offset(filter.getOffset())
                .fetch()
                .map(this::toEntity);

        return Result.ok(Page.of(content, total, filter));
    }

    @Override
    public long count(F filter) {
        Objects.requireNonNull(filter, "filter");
        return dsl.fetchCount(table, searchCondition(filter));
    }

    @Override
    public long countDeleted() {
        return dsl.fetchCount(table, fields.deletedAt().isNotNull());
    }

    @Override
    public boolean existsById(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.fetchExists(table, fields.id().eq(id).and(fields.deletedAt().isNull()));
    }

    @Override
    public boolean existsByIdWithDeleted(@NonNull UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.fetchExists(table, fields.id().eq(id));
    }

    @Override
    public boolean existsAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return true;
        }
        int found = dsl.fetchCount(table, fields.id().in(distinct).and(fields.deletedAt().isNull()));
        return found == distinct.size();
    }

    @Override
    public boolean softDeleteById(@NonNull UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        return softDeleteQuery(id, expectedVersion).execute() == 1;
    }

    @Override
    public SoftDeleteOutcomeEnum softDeleteByIdWithOutcome(@NonNull UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        if (softDeleteQuery(id, expectedVersion).execute() == 1) {
            return SoftDeleteOutcomeEnum.DELETED;
        }

        Optional<Record2<Long, OffsetDateTime>> state = versionAndDeletedAt(id);
        if (state.isEmpty()) {
            return SoftDeleteOutcomeEnum.NOT_FOUND;
        }
        if (state.get().value2() != null) {
            return SoftDeleteOutcomeEnum.ALREADY_DELETED;
        }
        return SoftDeleteOutcomeEnum.VERSION_CONFLICT;
    }

    @Override
    public int softDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        OffsetDateTime now = now();
        return dsl.update(table)
                .set(fields.deletedAt(), now)
                .set(fields.updatedAt(), now)
                .set(fields.version(), fields.version().plus(1L))
                .where(fields.id().in(distinct))
                .and(fields.deletedAt().isNull())
                .execute();
    }

    @Override
    public boolean restoreById(@NonNull UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        return restoreQuery(id, expectedVersion).execute() == 1;
    }

    @Override
    public RestoreOutcomeEnum restoreByIdWithOutcome(@NonNull UUID id, long expectedVersion) {
        Objects.requireNonNull(id, "id");
        if (restoreQuery(id, expectedVersion).execute() == 1) {
            return RestoreOutcomeEnum.RESTORED;
        }

        Optional<Record2<Long, OffsetDateTime>> state = versionAndDeletedAt(id);
        if (state.isEmpty()) {
            return RestoreOutcomeEnum.NOT_FOUND;
        }
        if (state.get().value2() == null) {
            return RestoreOutcomeEnum.NOT_DELETED;
        }
        return RestoreOutcomeEnum.VERSION_CONFLICT;
    }

    @Override
    public int restoreAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        return dsl.update(table)
                .setNull(fields.deletedAt())
                .set(fields.updatedAt(), now())
                .set(fields.version(), fields.version().plus(1L))
                .where(fields.id().in(distinct))
                .and(fields.deletedAt().isNotNull())
                .execute();
    }

    @Override
    public boolean forceDeleteById(UUID id) {
        Objects.requireNonNull(id, "id");
        return dsl.deleteFrom(table).where(fields.id().eq(id)).execute() == 1;
    }

    @Override
    public int forceDeleteAllByIds(Collection<UUID> ids) {
        Set<UUID> distinct = distinctIds(ids);
        if (distinct.isEmpty()) {
            return 0;
        }
        return dsl.deleteFrom(table).where(fields.id().in(distinct)).execute();
    }

    protected List<T> lockNextBatch(Condition condition, int size, SortField<?>... orderBy) {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(orderBy, "orderBy");
        if (size < 1 || size > MAX_IDS_PER_CALL) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_IDS_PER_CALL + ", got " + size);
        }
        requireActiveTransaction("lockNextBatch");

        SortField<?>[] order = orderBy.length == 0 ? new SortField<?>[]{fields.id().asc()} : orderBy;

        return dsl.selectFrom(table)
                .where(condition)
                .and(fields.deletedAt().isNull())
                .orderBy(order)
                .limit(size)
                .forUpdate()
                .skipLocked()
                .fetch()
                .map(this::toEntity);
    }

    protected R toRecord(T entity) {
        R record = dsl.newRecord(table);
        fillRecord(entity, record);
        return record;
    }

    protected OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    protected static Set<UUID> distinctIds(Collection<UUID> ids) {
        Objects.requireNonNull(ids, "ids");
        Set<UUID> distinct = new LinkedHashSet<>(ids.size());
        for (UUID id : ids) {
            distinct.add(Objects.requireNonNull(id, "ids cannot contain null"));
        }
        if (distinct.size() > MAX_IDS_PER_CALL) {
            throw new IllegalArgumentException("At most " + MAX_IDS_PER_CALL + " ids per call, got " + distinct.size());
        }
        return distinct;
    }

    protected static <E> List<E> copy(Collection<E> items) {
        return new ArrayList<>(items);
    }

    private Condition searchCondition(F filter) {
        return JooqFilterSupport.baseConditions(filter, fields).and(filterConditions(filter));
    }

    private Query updateQuery(T entity) {
        R record = toRecord(entity);
        record.touched(fields.id(), false);
        record.touched(fields.version(), false);
        record.touched(fields.createdAt(), false);

        return dsl.update(table)
                .set(record)
                .set(fields.version(), fields.version().plus(1L))
                .where(fields.id().eq(entity.getId()))
                .and(fields.version().eq(entity.getVersion()));
    }

    private Query softDeleteQuery(UUID id, long expectedVersion) {
        OffsetDateTime now = now();
        return dsl.update(table)
                .set(fields.deletedAt(), now)
                .set(fields.updatedAt(), now)
                .set(fields.version(), fields.version().plus(1L))
                .where(fields.id().eq(id))
                .and(fields.version().eq(expectedVersion))
                .and(fields.deletedAt().isNull());
    }

    private Query restoreQuery(UUID id, long expectedVersion) {
        return dsl.update(table)
                .setNull(fields.deletedAt())
                .set(fields.updatedAt(), now())
                .set(fields.version(), fields.version().plus(1L))
                .where(fields.id().eq(id))
                .and(fields.version().eq(expectedVersion))
                .and(fields.deletedAt().isNotNull());
    }

    private Optional<Record2<Long, OffsetDateTime>> versionAndDeletedAt(UUID id) {
        return dsl.select(fields.version(), fields.deletedAt())
                .from(table)
                .where(fields.id().eq(id))
                .fetchOptional();
    }

    private static void requireActiveTransaction(String operation) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(operation + " requires an active transaction");
        }
    }
}