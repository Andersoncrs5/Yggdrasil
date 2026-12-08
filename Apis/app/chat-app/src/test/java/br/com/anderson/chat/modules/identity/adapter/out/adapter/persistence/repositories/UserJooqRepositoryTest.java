package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.user.filter.UserFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.result.Result;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

class UserJooqRepositoryTest extends BaseRepositoryTest {

    @Autowired
    private UserJooqRepository repository;

    @Nested
    class InsertEFindById {

        @Test
        void insereEEncontraPeloId() {
            UserEntity user = fixtures.createUser();

            UserEntity found = repository.findById(user.getId()).orElseThrow();

            assertThat(found.getId()).isEqualTo(user.getId());
            assertThat(found.getPhone()).isEqualTo(user.getPhone());
            assertThat(found.getEmail()).isEqualTo(user.getEmail());
            assertThat(found.getDisplayName()).isEqualTo(user.getDisplayName());
            assertThat(found.getStatus()).isEqualTo(UserStatusEnum.ACTIVE);
            assertThat(found.getVersion()).isZero();
            assertThat(found.getCreatedAt()).isAtSameInstantAs(user.getCreatedAt());
            assertThat(found.getDeletedAt()).isNull();
        }

        @Test
        void idInexistenteDevolveVazio() {
            assertThat(repository.findById(UUID.randomUUID())).isEmpty();
            assertThat(repository.existsById(UUID.randomUUID())).isFalse();
        }

        @Test
        void insertAllGravaTodos() {
            UserEntity a = fixtures.newUser();
            UserEntity b = fixtures.newUser();

            repository.insertAll(List.of(a, b));

            assertThat(repository.existsAllByIds(List.of(a.getId(), b.getId()))).isTrue();
            assertThat(repository.existsAllByIds(List.of(a.getId(), UUID.randomUUID()))).isFalse();
        }

        @Test
        void findAllByIdsIgnoraApagados() {
            UserEntity active = fixtures.createUser();
            UserEntity deleted = fixtures.createDeletedUser();

            var found = repository.findAllByIds(List.of(active.getId(), deleted.getId()));

            assertThat(found).containsOnlyKeys(active.getId());
        }
    }

    @Nested
    class BuscasPorContato {

        @Test
        void encontraPorEmailSemDiferenciarMaiusculas() {
            UserEntity user = fixtures.createUser();

            assertThat(repository.findByEmail(user.getEmail().toUpperCase(Locale.ROOT)))
                    .get().extracting(UserEntity::getId).isEqualTo(user.getId());
            assertThat(repository.existsByEmail("  " + user.getEmail() + "  ")).isTrue();
        }

        @Test
        void encontraPorTelefone() {
            UserEntity user = fixtures.createUser();

            assertThat(repository.findByPhone(user.getPhone()))
                    .get().extracting(UserEntity::getId).isEqualTo(user.getId());
            assertThat(repository.existsByPhone(user.getPhone())).isTrue();
        }

        @Test
        void contatoInexistenteOuEmBranco() {
            assertThat(repository.findByEmail(RandomData.email())).isEmpty();
            assertThat(repository.existsByPhone(RandomData.phone())).isFalse();
            assertThat(repository.findByEmail("   ")).isEmpty();
            assertThat(repository.existsByEmail("")).isFalse();
        }

        @Test
        void encontraPorUsernameEExcluiOProprioUsuario() {
            UserEntity user = fixtures.createUserWithUsername();

            assertThat(repository.findByUsername(user.getUsername().toUpperCase(Locale.ROOT))).isPresent();
            assertThat(repository.existsByUsername(user.getUsername())).isTrue();
            assertThat(repository.existsByUsername(user.getUsername(), user.getId())).isFalse();
            assertThat(repository.existsByUsername(user.getUsername(), UUID.randomUUID())).isTrue();
        }

        @Test
        void encontraPeloUserHandleDaPasskey() {
            UserEntity user = fixtures.createUserWithPasskey();

            assertThat(repository.findByWebauthnUserHandle(user.getWebauthnUserHandle()))
                    .get().extracting(UserEntity::getId).isEqualTo(user.getId());
            assertThat(repository.findByWebauthnUserHandle(RandomData.bytes(64))).isEmpty();
            assertThat(repository.findByWebauthnUserHandle(new byte[0])).isEmpty();
        }

        @Test
        void apagadoNaoEEncontradoMasContinuaOcupandoOContato() {
            UserEntity user = fixtures.createDeletedUser();

            assertThat(repository.findByPhone(user.getPhone())).isEmpty();
            assertThat(repository.findByEmail(user.getEmail())).isEmpty();
            assertThat(repository.existsByPhone(user.getPhone())).isTrue();
            assertThat(repository.existsByEmail(user.getEmail())).isTrue();
        }
    }

    @Nested
    class UpdateEVersao {

        @Test
        void updateIncrementaVersao() {
            UserEntity user = fixtures.createUser();
            user.changeDisplayName("Novo Nome", fixtures.now());

            repository.update(user);

            UserEntity found = repository.findById(user.getId()).orElseThrow();
            assertThat(user.getVersion()).isEqualTo(1);
            assertThat(found.getVersion()).isEqualTo(1);
            assertThat(found.getDisplayName()).isEqualTo("Novo Nome");
        }

        @Test
        void updateComVersaoDesatualizadaFalha() {
            UserEntity user = fixtures.createUser();
            UserEntity copiaA = repository.findById(user.getId()).orElseThrow();
            UserEntity copiaB = repository.findById(user.getId()).orElseThrow();

            copiaA.changeBio("primeira edição", fixtures.now());
            repository.update(copiaA);

            copiaB.changeBio("edição concorrente", fixtures.now());

            assertThatThrownBy(() -> repository.update(copiaB))
                    .isInstanceOf(OptimisticLockingFailureException.class);
            assertThat(repository.findById(user.getId()).orElseThrow().getBio()).isEqualTo("primeira edição");
        }

        @Test
        void updatePodeLimparCampos() {
            UserEntity user = fixtures.createUser();
            user.changeBio("tem bio", fixtures.now());
            repository.update(user);

            user.changeBio(null, fixtures.now());
            repository.update(user);

            assertThat(repository.findById(user.getId()).orElseThrow().getBio()).isNull();
        }

        @Test
        void updateLastSeenNaoMexeEmVersaoNemUpdatedAt() {
            UserEntity user = fixtures.createUser();
            OffsetDateTime seenAt = fixtures.now().plusMinutes(10);

            boolean updated = repository.updateLastSeen(user.getId(), seenAt);

            UserEntity found = repository.findById(user.getId()).orElseThrow();
            assertThat(updated).isTrue();
            assertThat(found.getLastSeenAt()).isAtSameInstantAs(seenAt);
            assertThat(found.getVersion()).isZero();
            assertThat(found.getUpdatedAt()).isAtSameInstantAs(user.getUpdatedAt());
        }
    }

    @Nested
    class ExclusaoERestauracao {

        @Test
        void softDeleteERestoreRespeitamAVersao() {
            UserEntity user = fixtures.createUser();

            assertThat(repository.softDeleteById(user.getId(), 5)).isFalse();
            assertThat(repository.softDeleteById(user.getId(), 0)).isTrue();
            assertThat(repository.findById(user.getId())).isEmpty();
            assertThat(repository.findByIdWithDeleted(user.getId())).isPresent();

            assertThat(repository.restoreById(user.getId(), 0)).isFalse();
            assertThat(repository.restoreById(user.getId(), 1)).isTrue();
            assertThat(repository.findById(user.getId())).isPresent();
        }

        @Test
        void softDeleteEmLote() {
            UserEntity a = fixtures.createUser();
            UserEntity b = fixtures.createUser();

            int deleted = repository.softDeleteAllByIds(List.of(a.getId(), b.getId(), UUID.randomUUID()));

            assertThat(deleted).isEqualTo(2);
            assertThat(repository.restoreAllByIds(List.of(a.getId(), b.getId()))).isEqualTo(2);
        }

        @Test
        void forceDeleteRemoveDeVerdade() {
            UserEntity user = fixtures.createUser();

            assertThat(repository.forceDeleteById(user.getId())).isTrue();
            assertThat(repository.findByIdWithDeleted(user.getId())).isEmpty();
            assertThat(repository.forceDeleteById(user.getId())).isFalse();
        }
    }

    @Nested
    class Lock {

        @Test
        void findByIdForUpdateExigeTransacao() {
            UserEntity user = fixtures.createUser();

            assertThatThrownBy(() -> repository.findByIdForUpdate(user.getId()))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @Transactional
        void findByIdForUpdateDentroDeTransacao() {
            UserEntity user = fixtures.createUser();

            assertThat(repository.findByIdForUpdate(user.getId())).isPresent();
        }
    }

    @Nested
    class Search {

        @Test
        void filtraPorNomeOrdenaEPagina() {
            String token = RandomData.lowerAlnum(10);
            UserEntity ana = fixtures.createUser(RandomData.phone(), null, "Ana " + token);
            UserEntity bia = fixtures.createUser(RandomData.phone(), null, "Bia " + token);

            UserFilterDTO filter = UserFilterDTO.builder()
                    .displayName(token)
                    .displayNameMatch(StringMatchModeEnum.CONTAINS)
                    .sort(List.of("displayName,asc"))
                    .size(1)
                    .build();

            Result<Page<UserEntity>> result = repository.search(filter);

            Page<UserEntity> page = result.requireData();
            assertThat(page.content()).extracting(UserEntity::getId).containsExactly(ana.getId());
            assertThat(page.page().totalElements()).isEqualTo(2);
            assertThat(page.hasNext()).isTrue();

            filter.setPage(1);
            assertThat(repository.search(filter).requireData().content())
                    .extracting(UserEntity::getId).containsExactly(bia.getId());
        }

        @Test
        void filtraPorStatusEPresencaDeEmail() {
            UserEntity semEmail = fixtures.createUser(RandomData.phone(), null, RandomData.displayName());
            UserEntity banido = fixtures.createUser();
            banido.ban(fixtures.now());
            repository.update(banido);

            UserFilterDTO porStatus = UserFilterDTO.builder()
                    .ids(Set.of(semEmail.getId(), banido.getId()))
                    .statuses(Set.of(UserStatusEnum.BANNED))
                    .build();
            UserFilterDTO semEmailFilter = UserFilterDTO.builder()
                    .ids(Set.of(semEmail.getId(), banido.getId()))
                    .hasEmail(false)
                    .build();

            assertThat(repository.search(porStatus).requireData().content())
                    .extracting(UserEntity::getId).containsExactly(banido.getId());
            assertThat(repository.search(semEmailFilter).requireData().content())
                    .extracting(UserEntity::getId).containsExactly(semEmail.getId());
        }

        @Test
        void ignoraApagadosPorPadrao() {
            UserEntity deleted = fixtures.createDeletedUser();

            UserFilterDTO filter = UserFilterDTO.builder().ids(Set.of(deleted.getId())).build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }

        @Test
        void ordenacaoForaDaWhitelistViraErroDeValidacao() {
            UserFilterDTO filter = UserFilterDTO.builder().sort(List.of("phone")).build();

            Result<Page<UserEntity>> result = repository.search(filter);

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("sort");
        }
    }
}