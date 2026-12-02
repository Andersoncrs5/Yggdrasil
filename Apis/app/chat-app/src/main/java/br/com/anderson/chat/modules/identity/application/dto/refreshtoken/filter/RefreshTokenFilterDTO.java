package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter;

import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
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
public class RefreshTokenFilterDTO extends FilterBaseDTO {

    private @Nullable UUID userId;

    private @Nullable UUID deviceId;

    private @Nullable UUID familyId;

    private @Nullable Boolean revoked;

    private @Nullable Boolean rotated;

    private @Nullable Boolean expired;

    @Builder.Default
    private Set<RefreshTokenRevokedReasonEnum> revokedReasons = Set.of();

    private @Nullable OffsetDateTime issuedAtMin;

    private @Nullable OffsetDateTime issuedAtMax;

    private @Nullable OffsetDateTime expiresAtMin;

    private @Nullable OffsetDateTime expiresAtMax;

    @Valid
    @NotNull
    @Builder.Default
    private UserCriteriaDTO user = new UserCriteriaDTO();

    @AssertTrue(message = "issuedAtMin must be before or equal to issuedAtMax")
    public boolean isIssuedAtRangeValid() {
        return issuedAtMin == null || issuedAtMax == null || !issuedAtMin.isAfter(issuedAtMax);
    }

    @AssertTrue(message = "expiresAtMin must be before or equal to expiresAtMax")
    public boolean isExpiresAtRangeValid() {
        return expiresAtMin == null || expiresAtMax == null || !expiresAtMin.isAfter(expiresAtMax);
    }

    @AssertTrue(message = "revokedReasons cannot be combined with revoked=false")
    public boolean isRevokedConsistent() {
        return revokedReasons.isEmpty() || !Boolean.FALSE.equals(revoked);
    }
}