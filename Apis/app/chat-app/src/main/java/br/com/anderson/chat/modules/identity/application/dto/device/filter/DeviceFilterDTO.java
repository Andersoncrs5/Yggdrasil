package br.com.anderson.chat.modules.identity.application.dto.device.filter;

import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.shared.bases.filter.rules.StringMatchRules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class DeviceFilterDTO extends FilterBaseDTO {

    private @Nullable UUID userId;

    @Builder.Default
    private Set<DevicePlatformEnum> platforms = Set.of();

    @Builder.Default
    private Set<PushProviderEnum> pushProviders = Set.of();

    private @Nullable Boolean hasPushToken;

    private @Nullable Boolean revoked;

    @Size(max = DeviceEntity.NAME_MAX_LENGTH)
    private @Nullable String name;

    @Builder.Default
    private StringMatchModeEnum nameMatch = StringMatchModeEnum.CONTAINS;

    @Size(max = DeviceEntity.APP_VERSION_MAX_LENGTH)
    private @Nullable String appVersion;

    @Builder.Default
    private StringMatchModeEnum appVersionMatch = StringMatchModeEnum.EXACT;

    private @Nullable OffsetDateTime lastSeenAtMin;

    private @Nullable OffsetDateTime lastSeenAtMax;

    private @Nullable OffsetDateTime revokedAtMin;

    private @Nullable OffsetDateTime revokedAtMax;

    @Valid
    @NotNull
    @Builder.Default
    private UserCriteriaDTO user = new UserCriteriaDTO();

    @AssertTrue(message = "lastSeenAtMin must be before or equal to lastSeenAtMax")
    public boolean isLastSeenAtRangeValid() {
        return lastSeenAtMin == null || lastSeenAtMax == null || !lastSeenAtMin.isAfter(lastSeenAtMax);
    }

    @AssertTrue(message = "revokedAtMin must be before or equal to revokedAtMax")
    public boolean isRevokedAtRangeValid() {
        return revokedAtMin == null || revokedAtMax == null || !revokedAtMin.isAfter(revokedAtMax);
    }

    @AssertTrue(message = "revokedAtMin/revokedAtMax cannot be combined with revoked=false")
    public boolean isRevokedConsistent() {
        boolean hasRange = revokedAtMin != null || revokedAtMax != null;
        return !hasRange || !Boolean.FALSE.equals(revoked);
    }

    @AssertTrue(message = "pushProviders cannot be combined with hasPushToken=false")
    public boolean isPushConsistent() {
        return pushProviders.isEmpty() || !Boolean.FALSE.equals(hasPushToken);
    }

    @AssertTrue(message = StringMatchRules.TOO_SHORT_MESSAGE)
    public boolean isSearchTermsLongEnough() {
        return StringMatchRules.longEnough(name, nameMatch)
                && StringMatchRules.longEnough(appVersion, appVersionMatch);
    }
}