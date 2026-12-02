package br.com.anderson.chat.support;

import br.com.anderson.chat.config.TestcontainersConfiguration;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class BaseRepositoryTest {

    @Autowired
    protected IdentityTestFixtures fixtures;

    @Autowired
    protected DSLContext dsl;

    @Autowired
    protected Clock clock;
}