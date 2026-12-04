package com.teamon5.auth.adaptor.out.persistence;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.flyway.autoconfigure.FlywayDataSource;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class AuthDataSourceConfig {

    /**
     * 세션·리프레시·OTP·이벤트·아웃박스의 JPA와 Flyway가 쓰는 auth_db 풀.
     * 구매자 계정 풀이 있으면 부트는 DataSource가 이미 있다고 보고 spring.datasource를 만들지 않는다.
     */
    @Bean(destroyMethod = "close")
    @Primary
    @FlywayDataSource
    public HikariDataSource dataSource(DataSourceProperties properties) {
        HikariDataSource dataSource = (HikariDataSource) properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        dataSource.setPoolName("auth");
        return dataSource;
    }
}
