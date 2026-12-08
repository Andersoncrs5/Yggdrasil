package br.com.anderson.chat.shared.bases.repository;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.repository.enums.RestoreOutcomeEnum;
import br.com.anderson.chat.shared.bases.repository.enums.SoftDeleteOutcomeEnum;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.result.Result;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface GenericRepository<T extends BaseEntity, F extends FilterBaseDTO> {

    T insert(T entity);

    boolean insertIfAbsent(T entity);

    List<T> insertAll(Collection<T> entities);

    T update(T entity);

    List<T> updateAll(Collection<T> entities);

    Optional<T> findById(@NonNull UUID id);

    Optional<T> findByIdWithDeleted(@NonNull UUID id);

    Optional<T> findByIdForUpdate(@NonNull UUID id);

    Optional<T> findByIdAndVersionForUpdate(@NonNull UUID id, long version);

    Optional<Long> findVersionById(@NonNull UUID id);

    Map<UUID, T> findAllByIds(Collection<UUID> ids);

    Set<UUID> findMissingIds(Collection<UUID> ids);

    Result<Page<T>> search(F filter);

    long count(F filter);

    long countDeleted();

    boolean existsById(@NonNull UUID id);

    boolean existsByIdWithDeleted(@NonNull UUID id);

    boolean existsAllByIds(Collection<UUID> ids);

    boolean softDeleteById(@NonNull UUID id, long expectedVersion);

    SoftDeleteOutcomeEnum softDeleteByIdWithOutcome(@NonNull UUID id, long expectedVersion);

    int softDeleteAllByIds(Collection<UUID> ids);

    boolean restoreById(@NonNull UUID id, long expectedVersion);

    RestoreOutcomeEnum restoreByIdWithOutcome(@NonNull UUID id, long expectedVersion);

    int restoreAllByIds(Collection<UUID> ids);

    boolean forceDeleteById(UUID id);

    int forceDeleteAllByIds(Collection<UUID> ids);
}