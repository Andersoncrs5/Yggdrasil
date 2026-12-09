package br.com.anderson.chat.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.YugabyteDBYSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    YugabyteDBYSQLContainer yugabyteContainer() {
        return new PostgresDriverYugabyteContainer(DockerImageName.parse("yugabytedb/yugabyte:latest"))
                .withDatabaseName("yugabyte")
                .withUsername("yugabyte")
                .withPassword("yugabyte")
                .withStartupTimeout(Duration.ofMinutes(3));
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka-native:latest"));
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>(DockerImageName.parse("redis:alpine"))
                .withExposedPorts(6379);
    }

    static final class PostgresDriverYugabyteContainer extends YugabyteDBYSQLContainer {

        private static final int YSQL_PORT = 5433;

        PostgresDriverYugabyteContainer(DockerImageName image) {
            super(image);
        }

        @Override
        public String getDriverClassName() {
            return "org.postgresql.Driver";
        }

        @Override
        public String getJdbcUrl() {
            return "jdbc:postgresql://" + getHost() + ":" + getMappedPort(YSQL_PORT) + "/" + getDatabaseName();
        }
    }
}