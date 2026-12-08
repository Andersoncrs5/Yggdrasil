package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.device.filter.DeviceFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

class DeviceJooqRepositoryTest extends BaseRepositoryTest {

    @Autowired
    private DeviceJooqRepository repository;

    @Nested
    class InsertEBuscas {

        @Test
        void insereEEncontraPeloId() {
            UserEntity user = fixtures.createUser();
            DeviceEntity device = fixtures.createDevice(user.getId(), DevicePlatformEnum.IOS);

            DeviceEntity found = repository.findById(device.getId()).orElseThrow();

            assertThat(found.getUserId()).isEqualTo(user.getId());
            assertThat(found.getPlatform()).isEqualTo(DevicePlatformEnum.IOS);
            assertThat(found.getName()).isEqualTo(device.getName());
            assertThat(found.getAppVersion()).isEqualTo("1.0.0");
            assertThat(found.getPushProvider()).isNull();
            assertThat(found.getPushToken()).isNull();
            assertThat(found.getRevokedAt()).isNull();
            assertThat(found.getLastSeenAt()).isAtSameInstantAs(device.getLastSeenAt());
            assertThat(found.isActive()).isTrue();
        }

        @Test
        void findActiveByIdAndUserIdConfereDonoERevogacao() {
            UserEntity owner = fixtures.createUser();
            UserEntity other = fixtures.createUser();
            DeviceEntity active = fixtures.createDevice(owner.getId());
            DeviceEntity revoked = fixtures.createRevokedDevice(owner.getId());

            assertThat(repository.findActiveByIdAndUserId(active.getId(), owner.getId())).isPresent();
            assertThat(repository.findActiveByIdAndUserId(active.getId(), other.getId())).isEmpty();
            assertThat(repository.findActiveByIdAndUserId(revoked.getId(), owner.getId())).isEmpty();
        }

        @Test
        void listaEContaSoOsAtivosDoUsuarioDoMaisRecente() {
            UserEntity user = fixtures.createUser();
            DeviceEntity antigo = fixtures.createDevice(user.getId());
            DeviceEntity recente = fixtures.createDevice(user.getId());
            fixtures.createRevokedDevice(user.getId());
            repository.updateLastSeen(antigo.getId(), fixtures.now().minusDays(1));
            repository.updateLastSeen(recente.getId(), fixtures.now().plusMinutes(1));

            assertThat(repository.findAllActiveByUserId(user.getId()))
                    .extracting(DeviceEntity::getId)
                    .containsExactly(recente.getId(), antigo.getId());
            assertThat(repository.countActiveByUserId(user.getId())).isEqualTo(2);
        }

        @Test
        void listaSoOsAtivosComPush() {
            UserEntity user = fixtures.createUser();
            DeviceEntity comPush = fixtures.createDeviceWithPush(user.getId(), fixtures.randomPushToken());
            fixtures.createDevice(user.getId());

            assertThat(repository.findAllActiveWithPushByUserId(user.getId()))
                    .extracting(DeviceEntity::getId)
                    .containsExactly(comPush.getId());
        }
    }

    @Nested
    class Push {

        @Test
        void encontraPeloTokenDePush() {
            String token = fixtures.randomPushToken();
            DeviceEntity device = fixtures.createDeviceWithPush(fixtures.createUser().getId(), token);

            DeviceEntity found = repository.findActiveByPushToken("  " + token + "  ").orElseThrow();

            assertThat(found.getId()).isEqualTo(device.getId());
            assertThat(found.getPushProvider()).isEqualTo(PushProviderEnum.FCM);
            assertThat(repository.findActiveByPushToken(fixtures.randomPushToken())).isEmpty();
            assertThat(repository.findActiveByPushToken(" ")).isEmpty();
        }

        @Test
        void clearPushTokenTiraDosOutrosDevicesEMantemNoAtual() {
            String token = fixtures.randomPushToken();
            DeviceEntity antigo = fixtures.createDeviceWithPush(fixtures.createUser().getId(), token);
            DeviceEntity novo = fixtures.createDeviceWithPush(fixtures.createUser().getId(), token);

            int cleared = repository.clearPushToken(token, novo.getId());

            DeviceEntity antigoDepois = repository.findById(antigo.getId()).orElseThrow();
            DeviceEntity novoDepois = repository.findById(novo.getId()).orElseThrow();
            assertThat(cleared).isEqualTo(1);
            assertThat(antigoDepois.getPushToken()).isNull();
            assertThat(antigoDepois.getPushProvider()).isNull();
            assertThat(antigoDepois.getVersion()).isEqualTo(1);
            assertThat(novoDepois.getPushToken()).isEqualTo(token);
        }

        @Test
        void pushRegistradoPeloDominioEPersistidoNoUpdate() {
            DeviceEntity device = fixtures.createDevice(fixtures.createUser().getId(), DevicePlatformEnum.WEB);
            String token = fixtures.randomPushToken();
            device.registerPushToken(PushProviderEnum.WEB_PUSH, token, fixtures.now());

            repository.update(device);

            DeviceEntity found = repository.findById(device.getId()).orElseThrow();
            assertThat(found.getPushProvider()).isEqualTo(PushProviderEnum.WEB_PUSH);
            assertThat(found.getPushToken()).isEqualTo(token);
            assertThat(found.getVersion()).isEqualTo(1);
        }
    }

    @Nested
    class Revogacao {

        @Test
        void revokeAllRevogaTodosELimpaPush() {
            UserEntity user = fixtures.createUser();
            DeviceEntity a = fixtures.createDeviceWithPush(user.getId(), fixtures.randomPushToken());
            DeviceEntity b = fixtures.createDevice(user.getId());

            int revoked = repository.revokeAllByUserId(user.getId(), null);

            DeviceEntity aDepois = repository.findById(a.getId()).orElseThrow();
            assertThat(revoked).isEqualTo(2);
            assertThat(aDepois.isRevoked()).isTrue();
            assertThat(aDepois.getPushToken()).isNull();
            assertThat(repository.findById(b.getId()).orElseThrow().isRevoked()).isTrue();
            assertThat(repository.countActiveByUserId(user.getId())).isZero();
        }

        @Test
        void revokeAllPreservaODeviceAtual() {
            UserEntity user = fixtures.createUser();
            DeviceEntity atual = fixtures.createDevice(user.getId());
            DeviceEntity outro = fixtures.createDevice(user.getId());

            int revoked = repository.revokeAllByUserId(user.getId(), atual.getId());

            assertThat(revoked).isEqualTo(1);
            assertThat(repository.findById(atual.getId()).orElseThrow().isActive()).isTrue();
            assertThat(repository.findById(outro.getId()).orElseThrow().isRevoked()).isTrue();
        }

        @Test
        void revogacaoPeloDominioEPersistida() {
            DeviceEntity device = fixtures.createRevokedDevice(fixtures.createUser().getId());

            DeviceEntity found = repository.findById(device.getId()).orElseThrow();

            assertThat(found.isRevoked()).isTrue();
            assertThat(found.getRevokedAt()).isAtSameInstantAs(device.getRevokedAt());
        }
    }

    @Nested
    class UpdateEVersao {

        @Test
        void updateLastSeenNaoMexeEmVersaoNemEmDeviceRevogado() {
            UserEntity user = fixtures.createUser();
            DeviceEntity device = fixtures.createDevice(user.getId());
            DeviceEntity revoked = fixtures.createRevokedDevice(user.getId());
            OffsetDateTime seenAt = fixtures.now().plusMinutes(5);

            assertThat(repository.updateLastSeen(device.getId(), seenAt)).isTrue();
            assertThat(repository.updateLastSeen(revoked.getId(), seenAt)).isFalse();

            DeviceEntity found = repository.findById(device.getId()).orElseThrow();
            assertThat(found.getLastSeenAt()).isAtSameInstantAs(seenAt);
            assertThat(found.getVersion()).isZero();
        }

        @Test
        void updateComVersaoDesatualizadaFalha() {
            DeviceEntity device = fixtures.createDevice(fixtures.createUser().getId());
            DeviceEntity copiaA = repository.findById(device.getId()).orElseThrow();
            DeviceEntity copiaB = repository.findById(device.getId()).orElseThrow();

            copiaA.rename("Pixel 9", fixtures.now());
            repository.update(copiaA);

            copiaB.rename("Galaxy S25", fixtures.now());

            assertThatThrownBy(() -> repository.update(copiaB))
                    .isInstanceOf(OptimisticLockingFailureException.class);
            assertThat(repository.findById(device.getId()).orElseThrow().getName()).isEqualTo("Pixel 9");
        }
    }

    @Nested
    class Search {

        @Test
        void filtraPorUsuarioPlataformaEPush() {
            UserEntity user = fixtures.createUser();
            DeviceEntity android = fixtures.createDeviceWithPush(user.getId(), fixtures.randomPushToken());
            DeviceEntity web = fixtures.createDevice(user.getId(), DevicePlatformEnum.WEB);

            DeviceFilterDTO porPlataforma = DeviceFilterDTO.builder()
                    .userId(user.getId())
                    .platforms(Set.of(DevicePlatformEnum.WEB))
                    .build();
            DeviceFilterDTO comPush = DeviceFilterDTO.builder()
                    .userId(user.getId())
                    .hasPushToken(true)
                    .build();

            assertThat(repository.search(porPlataforma).requireData().content())
                    .extracting(DeviceEntity::getId).containsExactly(web.getId());
            assertThat(repository.search(comPush).requireData().content())
                    .extracting(DeviceEntity::getId).containsExactly(android.getId());
        }

        @Test
        void filtraPorRevogado() {
            UserEntity user = fixtures.createUser();
            fixtures.createDevice(user.getId());
            DeviceEntity revoked = fixtures.createRevokedDevice(user.getId());

            DeviceFilterDTO filter = DeviceFilterDTO.builder()
                    .userId(user.getId())
                    .revoked(true)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(DeviceEntity::getId).containsExactly(revoked.getId());
        }

        @Test
        void filtraPeloNomeDoDono() {
            String token = RandomData.lowerAlnum(10);
            UserEntity owner = fixtures.createUser(RandomData.phone(), null, "Dono " + token);
            DeviceEntity device = fixtures.createDevice(owner.getId());
            fixtures.createDevice(fixtures.createUser().getId());

            DeviceFilterDTO filter = DeviceFilterDTO.builder()
                    .user(UserCriteriaDTO.builder()
                            .displayName(token)
                            .displayNameMatch(StringMatchModeEnum.CONTAINS)
                            .build())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(DeviceEntity::getId).containsExactly(device.getId());
        }

        @Test
        void filtroSemUsuarioDevolveVazioParaUsuarioSemDevices() {
            DeviceFilterDTO filter = DeviceFilterDTO.builder().userId(UUID.randomUUID()).build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}