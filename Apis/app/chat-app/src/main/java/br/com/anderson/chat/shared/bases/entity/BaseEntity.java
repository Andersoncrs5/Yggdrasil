package br.com.anderson.chat.shared.bases.entity;

import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@SuperBuilder
public abstract class BaseEntity {

    protected UUID id;

    protected long version;

    protected OffsetDateTime createdAt;

    protected OffsetDateTime updatedAt;

    protected @Nullable OffsetDateTime deletedAt;

    protected void touch(OffsetDateTime now) {
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    protected void softDelete(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        this.deletedAt = now;
        this.updatedAt = now;
    }

    protected void restoreDeleted(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        this.deletedAt = null;
        this.updatedAt = now;
    }

    public void incrementVersion() {
        this.version++;
    }

    public boolean isDeleted() {
        return this.deletedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public @Nullable OffsetDateTime getDeletedAt() {
        return deletedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BaseEntity that = (BaseEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}