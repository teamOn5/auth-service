package com.teamon5.auth.adaptor.out.identity;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("!test")
@ConditionalOnExpression("'${auth.account-service.base-url:}'.length() == 0")
public class BuyerAccountPersistenceConfig {

    @Bean(destroyMethod = "close")
    public HikariDataSource buyerAccountDataSource(Environment environment) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("buyer-account");
        config.setJdbcUrl(environment.getRequiredProperty("auth.buyer-account.url"));
        config.setUsername(environment.getRequiredProperty("spring.datasource.username"));
        config.setPassword(environment.getRequiredProperty("spring.datasource.password"));
        config.setMaximumPoolSize(5);
        return new HikariDataSource(config);
    }

    @Bean
    public BuyerAccountSchema buyerAccountSchema(@Qualifier("buyerAccountDataSource") DataSource buyerAccountDataSource) {
        Flyway.configure()
                .dataSource(buyerAccountDataSource)
                .locations("classpath:db/identity")
                .table("flyway_schema_history")
                .load()
                .migrate();
        return new BuyerAccountSchema();
    }

    @Bean
    @DependsOn("buyerAccountSchema")
    public JdbcBuyerAccountStore buyerAccountStore(
            @Qualifier("buyerAccountDataSource") DataSource buyerAccountDataSource
    ) {
        return new JdbcBuyerAccountStore(new JdbcTemplate(buyerAccountDataSource));
    }

    /**
     * cmd_identity 마이그레이션이 끝났다는 표시. Flyway 빈으로 등록하면 인증 데이터베이스 Flyway가 빠진다.
     */
    static final class BuyerAccountSchema {
    }
}
