package br.com.anderson.chat.shared.bases.dto;

import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@SuperBuilder
public abstract class BaseDTO {

    private final UUID id;

    private final long version;

    private final OffsetDateTime createdAt;

    private final OffsetDateTime updatedAt;

    private final @Nullable OffsetDateTime deletedAt;
}