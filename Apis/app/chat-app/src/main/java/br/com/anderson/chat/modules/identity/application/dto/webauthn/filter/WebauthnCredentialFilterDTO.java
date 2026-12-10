package br.com.anderson.chat.modules.identity.application.dto.webauthn.filter;

import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class WebauthnCredentialFilterDTO extends FilterBaseDTO {

    private @Nullable UUID userId;
    private @Nullable UUID registeredDeviceId;

    @Builder.Default
    private Set<AuthenticatorAttachmentEnum> attachments = Set.of();

    private @Nullable Boolean discoverable;
    private @Nullable Boolean synced;
    private @Nullable Boolean uvInitialized;
    private @Nullable Boolean backupEligible;
    private @Nullable Boolean backupState;
    private @Nullable Boolean used;

    @Builder.Default
    private Set<WebauthnRevokedReasonEnum> revokedReasons = Set.of();

    private @Nullable String label;
    @Builder.Default
    private StringMatchModeEnum labelMatch = StringMatchModeEnum.CONTAINS;

    private @Nullable UUID aaguid;

    private @Nullable OffsetDateTime createdAtMin;
    private @Nullable OffsetDateTime createdAtMax;
    private @Nullable OffsetDateTime lastUsedAtMin;
    private @Nullable OffsetDateTime lastUsedAtMax;

    @Builder.Default
    private UserCriteriaDTO user = UserCriteriaDTO.builder().build();
}