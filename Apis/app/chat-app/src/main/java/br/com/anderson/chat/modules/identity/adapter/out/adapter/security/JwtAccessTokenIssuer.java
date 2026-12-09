package br.com.anderson.chat.modules.identity.adapter.out.adapter.security;

import br.com.anderson.chat.modules.identity.application.properties.AccessTokenProperties;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAccessTokenIssuer implements AccessTokenIssuer {

    static final String DEVICE_CLAIM = "did";

    private final JwtEncoder encoder;
    private final UserRoleRepository userRoleRepository;
    private final AccessTokenProperties properties;

    @Override
    public IssuedAccessToken issue(UUID userId, UUID deviceId, OffsetDateTime now) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(now, "now");

        OffsetDateTime expiresAt = now.plus(properties.ttl());

        List<String> codes = userRoleRepository.findActiveRoleCodesByUserId(userId);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(userId.toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(now.toInstant())
                .expiresAt(expiresAt.toInstant())
                .claim(DEVICE_CLAIM, deviceId.toString())
                .claim("roles", codes)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        return new IssuedAccessToken(token, expiresAt);
    }
}