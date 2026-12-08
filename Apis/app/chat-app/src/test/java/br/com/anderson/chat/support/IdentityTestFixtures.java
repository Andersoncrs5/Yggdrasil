package br.com.anderson.chat.support;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Locale;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class IdentityTestFixtures {

    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);
    public static final Duration REFRESH_TOKEN_FAMILY_LIFETIME = Duration.ofDays(90);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final DeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final WebauthnCredentialRepository webauthnCredentialRepository;
    private final Clock clock;

    public OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    public UserEntity newUser() {
        return newUser(RandomData.phone(), RandomData.email(), RandomData.displayName());
    }

    public UserEntity newUser(@Nullable String phone, @Nullable String email, String displayName) {
        return UserEntity.register(UUID.randomUUID(), phone, email, displayName, now()).requireData();
    }

    public UserEntity createUser() {
        return persistUser(newUser());
    }

    public UserEntity createUser(@Nullable String phone, @Nullable String email, String displayName) {
        return persistUser(newUser(phone, email, displayName));
    }

    public UserEntity createUserWithUsername() {
        UserEntity user = newUser();
        Result<Void> changed = user.changeUsername(RandomData.username(), now());
        assertThat(changed.isSuccess()).isTrue();
        return persistUser(user);
    }

    public UserEntity createUserWithPasskey() {
        UserEntity user = newUser();
        user.assignWebauthnUserHandle(RandomData.bytes(64), now());
        return persistUser(user);
    }

    public UserEntity createDeletedUser() {
        UserEntity user = createUser();
        user.delete(now());
        return userRepository.update(user);
    }

    public UserEntity updateUser(UserEntity user) {
        return userRepository.update(user);
    }

    public String randomRoleCode() {
        return "ROLE_" + RandomData.letters(10).toUpperCase(Locale.ROOT);
    }

    public RoleEntity newRole(UUID createdBy, String name, int displayOrder) {
        return RoleEntity.create(
                UUID.randomUUID(),
                randomRoleCode(),
                new RoleEntity.Details(name, "Test role", displayOrder, null, null),
                createdBy,
                now()).requireData();
    }

    public RoleEntity createRole() {
        return createRole(createUser().getId());
    }

    public RoleEntity createRole(UUID createdBy) {
        return createRole(createdBy, "Role " + RandomData.letters(8), 0);
    }

    public RoleEntity createRole(UUID createdBy, String name, int displayOrder) {
        return persistRole(newRole(createdBy, name, displayOrder));
    }

    public RoleEntity createInactiveRole(UUID createdBy) {
        RoleEntity role = createRole(createdBy);
        assertThat(role.deactivate(now()).isSuccess()).isTrue();
        return roleRepository.update(role);
    }

    public RoleEntity createDeletedRole(UUID createdBy) {
        RoleEntity role = createRole(createdBy);
        assertThat(role.delete(now()).isSuccess()).isTrue();
        return roleRepository.update(role);
    }

    public String randomResource() {
        return "test" + RandomData.letters(10).toLowerCase(Locale.ROOT);
    }

    public String randomPermissionCode() {
        return randomResource() + ":read";
    }

    public PermissionEntity newPermission(UUID createdBy, String code, String name, int displayOrder) {
        return PermissionEntity.create(
                UUID.randomUUID(),
                code,
                new PermissionEntity.Details(name, "Test permission", displayOrder, null),
                createdBy,
                now()).requireData();
    }

    public PermissionEntity createPermission() {
        return createPermission(createUser().getId());
    }

    public PermissionEntity createPermission(UUID createdBy) {
        return createPermission(createdBy, randomPermissionCode(), "Permission " + RandomData.letters(8), 0);
    }

    public PermissionEntity createPermission(UUID createdBy, String code, String name, int displayOrder) {
        return persistPermission(newPermission(createdBy, code, name, displayOrder));
    }

    public PermissionEntity createInactivePermission(UUID createdBy) {
        PermissionEntity permission = createPermission(createdBy);
        assertThat(permission.deactivate(now()).isSuccess()).isTrue();
        return permissionRepository.update(permission);
    }

    public PermissionEntity createDeletedPermission(UUID createdBy) {
        PermissionEntity permission = createPermission(createdBy);
        assertThat(permission.delete(now()).isSuccess()).isTrue();
        return permissionRepository.update(permission);
    }

    public RolePermissionEntity newRolePermission(RoleEntity role, PermissionEntity permission) {
        return RolePermissionEntity.grant(UUID.randomUUID(), role, permission, now()).requireData();
    }

    public RolePermissionEntity createRolePermission(RoleEntity role, PermissionEntity permission) {
        return persistRolePermission(newRolePermission(role, permission));
    }

    public RolePermissionEntity createRevokedRolePermission(RoleEntity role, PermissionEntity permission) {
        RolePermissionEntity link = createRolePermission(role, permission);
        link.revoke(now());
        return rolePermissionRepository.update(link);
    }

    public UserRoleEntity newUserRole(UserEntity user, RoleEntity role, @Nullable UUID grantedBy) {
        return UserRoleEntity.grant(UUID.randomUUID(), user, role, grantedBy, now()).requireData();
    }

    public UserRoleEntity createUserRole(UserEntity user, RoleEntity role, @Nullable UUID grantedBy) {
        return persistUserRole(newUserRole(user, role, grantedBy));
    }

    public UserRoleEntity createRevokedUserRole(UserEntity user, RoleEntity role, @Nullable UUID grantedBy) {
        UserRoleEntity userRole = createUserRole(user, role, grantedBy);
        userRole.revoke(now());
        return userRoleRepository.update(userRole);
    }

    public String randomPushToken() {
        return "push-" + RandomData.lowerAlnum(40);
    }

    public DeviceEntity newDevice(UUID userId, DevicePlatformEnum platform) {
        return DeviceEntity.register(
                UUID.randomUUID(),
                userId,
                platform,
                "Device " + RandomData.letters(6),
                "1.0.0",
                now()).requireData();
    }

    public DeviceEntity createDevice(UUID userId) {
        return createDevice(userId, DevicePlatformEnum.ANDROID);
    }

    public DeviceEntity createDevice(UUID userId, DevicePlatformEnum platform) {
        return persistDevice(newDevice(userId, platform));
    }

    public DeviceEntity createDeviceWithPush(UUID userId, String pushToken) {
        DeviceEntity device = newDevice(userId, DevicePlatformEnum.ANDROID);
        Result<Void> registered = device.registerPushToken(PushProviderEnum.FCM, pushToken, now());
        assertThat(registered.isSuccess()).isTrue();
        return persistDevice(device);
    }

    public DeviceEntity createRevokedDevice(UUID userId) {
        DeviceEntity device = createDevice(userId);
        device.revoke(now());
        return deviceRepository.update(device);
    }

    public RefreshTokenEntity newRefreshToken(UUID userId, UUID deviceId, OffsetDateTime issuedAt) {
        return newRefreshToken(userId, deviceId, issuedAt, REFRESH_TOKEN_TTL, REFRESH_TOKEN_FAMILY_LIFETIME);
    }

    public RefreshTokenEntity newRefreshToken(UUID userId,
                                              UUID deviceId,
                                              OffsetDateTime issuedAt,
                                              Duration ttl,
                                              Duration familyLifetime) {
        return RefreshTokenEntity.issueNewFamily(
                UUID.randomUUID(), userId, deviceId, RandomData.bytes(32), ttl, familyLifetime, issuedAt);
    }

    public RefreshTokenEntity createRefreshToken() {
        UserEntity user = createUser();
        DeviceEntity device = createDevice(user.getId());
        return createRefreshToken(user.getId(), device.getId());
    }

    public RefreshTokenEntity createRefreshToken(UUID userId, UUID deviceId) {
        return persistRefreshToken(newRefreshToken(userId, deviceId, now()));
    }

    public RefreshTokenEntity createRefreshToken(UUID userId, UUID deviceId, Duration ttl, Duration familyLifetime) {
        return persistRefreshToken(newRefreshToken(userId, deviceId, now(), ttl, familyLifetime));
    }

    public RefreshTokenEntity createExpiredRefreshToken(UUID userId, UUID deviceId) {
        return persistRefreshToken(newRefreshToken(userId, deviceId, now().minusDays(40)));
    }

    public RefreshTokenEntity createRevokedRefreshToken(UUID userId, UUID deviceId, RefreshTokenRevokedReasonEnum reason) {
        RefreshTokenEntity token = createRefreshToken(userId, deviceId);
        token.revoke(reason, now());
        return refreshTokenRepository.update(token);
    }

    public WebauthnCredentialEntity newCredential(UUID userId) {
        return newCredential(userId, "Passkey " + RandomData.letters(6));
    }

    public WebauthnCredentialEntity newCredential(UUID userId, @Nullable String label) {
        OffsetDateTime now = now();
        return WebauthnCredentialEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .credentialId(RandomData.bytes(32))
                .publicKeyCose(RandomData.bytes(77))
                .signCount(0L)
                .aaguid(UUID.randomUUID())
                .attestationFormat("none")
                .transports(EnumSet.of(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.HYBRID))
                .uvInitialized(true)
                .backupEligible(true)
                .backupState(true)
                .label(label)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public WebauthnCredentialEntity createCredential(UUID userId) {
        return persistCredential(newCredential(userId));
    }

    public WebauthnCredentialEntity createCredential(UUID userId, @Nullable String label) {
        return persistCredential(newCredential(userId, label));
    }

    public WebauthnCredentialEntity createDeletedCredential(UUID userId) {
        WebauthnCredentialEntity credential = createCredential(userId);
        webauthnCredentialRepository.softDeleteById(credential.getId(), credential.getVersion());
        return webauthnCredentialRepository.findByIdWithDeleted(credential.getId()).orElseThrow();
    }

    private UserEntity persistUser(UserEntity user) {
        UserEntity saved = userRepository.insert(user);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(user.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        return saved;
    }

    private RoleEntity persistRole(RoleEntity role) {
        RoleEntity saved = roleRepository.insert(role);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(role.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.isSystem()).isFalse();

        return saved;
    }

    private PermissionEntity persistPermission(PermissionEntity permission) {
        PermissionEntity saved = permissionRepository.insert(permission);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(permission.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.isSystem()).isFalse();

        return saved;
    }

    private RolePermissionEntity persistRolePermission(RolePermissionEntity link) {
        RolePermissionEntity saved = rolePermissionRepository.insert(link);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(link.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.isActive()).isTrue();

        return saved;
    }

    private UserRoleEntity persistUserRole(UserRoleEntity userRole) {
        UserRoleEntity saved = userRoleRepository.insert(userRole);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(userRole.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.isActive()).isTrue();

        return saved;
    }

    private DeviceEntity persistDevice(DeviceEntity device) {
        DeviceEntity saved = deviceRepository.insert(device);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(device.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();

        return saved;
    }

    private RefreshTokenEntity persistRefreshToken(RefreshTokenEntity token) {
        RefreshTokenEntity saved = refreshTokenRepository.insert(token);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(token.getId());
        assertThat(saved.getFamilyId()).isEqualTo(token.getId());
        assertThat(saved.getVersion()).isZero();

        return saved;
    }

    private WebauthnCredentialEntity persistCredential(WebauthnCredentialEntity credential) {
        WebauthnCredentialEntity saved = webauthnCredentialRepository.insert(credential);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(credential.getId());
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();

        return saved;
    }
}