package br.com.anderson.chat.modules.identity.application.dto.user.response;

import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;

@Getter
@SuperBuilder
public class UserDTO extends BaseDTO {

    private final @Nullable String username;

    private final @Nullable String phone;

    private final @Nullable String email;

    private final String displayName;

    private final @Nullable String avatarUrl;

    private final @Nullable String bio;

    private final UserStatusEnum status;

    private final @Nullable OffsetDateTime lastSeenAt;

    public static UserDTO from(UserEntity user, @Nullable String avatarUrl) {
        Objects.requireNonNull(user, "user");
        return UserDTO.builder()
                .id(user.getId())
                .version(user.getVersion())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .deletedAt(user.getDeletedAt())
                .username(user.getUsername())
                .phone(user.getPhone())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .avatarUrl(avatarUrl)
                .bio(user.getBio())
                .status(user.getStatus())
                .lastSeenAt(user.getLastSeenAt())
                .build();
    }
}