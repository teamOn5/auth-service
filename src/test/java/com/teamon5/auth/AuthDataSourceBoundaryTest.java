package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamon5.auth.adaptor.out.identity.BuyerAccountPersistenceConfig;
import com.teamon5.auth.adaptor.out.persistence.AuthDataSourceConfig;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionEntity;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class AuthDataSourceBoundaryTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withPropertyValues(
                    "spring.datasource.url=jdbc:h2:mem:auth_db;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
                    "spring.datasource.driver-class-name=org.h2.Driver",
                    "spring.datasource.username=sa",
                    "spring.datasource.password=",
                    "spring.jpa.hibernate.ddl-auto=none",
                    "spring.flyway.locations=classpath:db/migration",
                    "auth.buyer-account.url=jdbc:h2:mem:cmd_identity;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
                    "auth.account-service.base-url="
            )
            .withUserConfiguration(AuthDataSourceConfig.class, BuyerAccountPersistenceConfig.class, Scan.class)
            .withConfiguration(org.springframework.boot.autoconfigure.AutoConfigurations.of(
                    DataSourceAutoConfiguration.class,
                    FlywayAutoConfiguration.class,
                    HibernateJpaAutoConfiguration.class
            ));

    @Test
    void JPA와_인증_Flyway는_auth_db이고_구매자_계정은_cmd_identity다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            HikariDataSource auth = context.getBean(HikariDataSource.class);
            HikariDataSource buyer = context.getBean("buyerAccountDataSource", HikariDataSource.class);
            assertThat(auth.getJdbcUrl()).contains("auth_db");
            assertThat(auth.getPoolName()).isEqualTo("auth");
            assertThat(buyer.getJdbcUrl()).contains("cmd_identity");
            assertThat(buyer.getPoolName()).isEqualTo("buyer-account");
            assertThat(context).hasSingleBean(Flyway.class);

            Flyway flyway = context.getBean(Flyway.class);
            assertThat(java.util.Arrays.toString(flyway.getConfiguration().getLocations()))
                    .contains("db/migration")
                    .doesNotContain("db/identity");
            assertThat(jdbcUrl(flyway.getConfiguration().getDataSource())).contains("auth_db");

            EntityManagerFactory factory = context.getBean(EntityManagerFactory.class);
            try (EntityManager entityManager = factory.createEntityManager()) {
                String jpaUrl = entityManager.unwrap(Session.class)
                        .doReturningWork(connection -> connection.getMetaData().getURL());
                assertThat(jpaUrl).contains("auth_db");
            }

            assertThat(tableExists(auth, "AUTH_SESSION")).isTrue();
            assertThat(tableExists(auth, "BUYER_ACCOUNTS")).isFalse();
            assertThat(tableExists(buyer, "BUYER_ACCOUNTS")).isTrue();
            assertThat(tableExists(buyer, "AUTH_SESSION")).isFalse();
        });
    }

    private static String jdbcUrl(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getURL();
        }
    }

    private static boolean tableExists(DataSource dataSource, String tableName) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE UPPER(TABLE_NAME) = ?"
             )) {
            statement.setString(1, tableName);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    @Configuration
    @EntityScan(basePackageClasses = AuthSessionEntity.class)
    static class Scan {
    }
}
