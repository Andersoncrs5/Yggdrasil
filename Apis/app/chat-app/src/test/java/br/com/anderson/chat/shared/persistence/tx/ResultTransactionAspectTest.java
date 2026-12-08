package br.com.anderson.chat.shared.persistence.tx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.result.Result;
import br.com.anderson.chat.support.BaseRepositoryTest;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.util.UUID;

class ResultTransactionAspectTest extends BaseRepositoryTest {

    @Autowired
    private ProbeService probe;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private boolean persisted(UUID id) {
        return userRepository.findByIdWithDeleted(id).isPresent();
    }

    @Test
    void serviceIsProxied() {
        assertThat(AopUtils.isAopProxy(probe)).isTrue();
    }

    @Test
    void commitsWhenResultSucceeds() {
        UserEntity user = fixtures.newUser();

        Result<Void> result = probe.insertAndSucceed(user);

        assertThat(result.isSuccess()).isTrue();
        assertThat(persisted(user.getId())).isTrue();
    }

    @Test
    void rollsBackWhenResultFails() {
        UserEntity user = fixtures.newUser();

        Result<Void> result = probe.insertAndFail(user);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(persisted(user.getId())).isFalse();
    }

    @Test
    void rollsBackAndRethrowsUncheckedExceptions() {
        UserEntity user = fixtures.newUser();

        assertThatThrownBy(() -> probe.insertAndThrowUnchecked(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
        assertThat(persisted(user.getId())).isFalse();
    }

    @Test
    void rollsBackAndRethrowsCheckedExceptions() {
        UserEntity user = fixtures.newUser();

        assertThatThrownBy(() -> probe.insertAndThrowChecked(user))
                .isExactlyInstanceOf(IOException.class)
                .hasMessage("io");
        assertThat(persisted(user.getId())).isFalse();
    }

    @Test
    void failedResultMarksAnOuterTransactionAsRollbackOnly() {
        UserEntity inner = fixtures.newUser();
        UserEntity outer = fixtures.newUser();

        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            assertThat(probe.insertAndFail(inner).isFailure()).isTrue();
            userRepository.insert(outer);
        })).isInstanceOf(UnexpectedRollbackException.class);

        assertThat(persisted(inner.getId())).isFalse();
        assertThat(persisted(outer.getId())).isFalse();
    }

    @Test
    void exceptionMarksAnOuterTransactionAsRollbackOnly() {
        UserEntity inner = fixtures.newUser();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            assertThatThrownBy(() -> probe.insertAndThrowUnchecked(inner))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(status.isRollbackOnly()).isTrue();
            status.setRollbackOnly();
        });

        assertThat(persisted(inner.getId())).isFalse();
    }

    @TestConfiguration
    static class ProbeConfig {

        @Bean
        ProbeService probeService(UserRepository userRepository) {
            return new ProbeService(userRepository);
        }
    }

    static class ProbeService {

        private final UserRepository userRepository;

        ProbeService(UserRepository userRepository) {
            this.userRepository = userRepository;
        }

        @ResultTransaction
        public Result<Void> insertAndSucceed(UserEntity user) {
            userRepository.insert(user);
            return Result.ok();
        }

        @ResultTransaction
        public Result<Void> insertAndFail(UserEntity user) {
            userRepository.insert(user);
            return Result.conflict("forced failure");
        }

        @ResultTransaction
        public Result<Void> insertAndThrowUnchecked(UserEntity user) {
            userRepository.insert(user);
            throw new IllegalStateException("boom");
        }

        @ResultTransaction
        public Result<Void> insertAndThrowChecked(UserEntity user) throws IOException {
            userRepository.insert(user);
            throw new IOException("io");
        }
    }
}