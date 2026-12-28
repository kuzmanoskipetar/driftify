package com.driftify.user.service.impl;

import com.driftify.config.ModelMapperConfig;
import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.user.model.User;
import com.driftify.user.service.UserService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(
        showSql = false,
        properties = "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
@Import({
        UserServiceImpl.class,
        UserValidationServiceImpl.class,
        CarResponseMapper.class,
        ModelMapperConfig.class
})
class DashboardQueryCountIntegrationTest {

    private static final long EXPECTED_DASHBOARD_QUERY_COUNT = 8L;

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private UserService userService;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> true);
    }

    @Test
    void shouldMeasureDashboardQueryCount() {
        User user = saveUser();

        entityManager.flush();
        entityManager.clear();

        Statistics statistics = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();

        statistics.clear();

        userService.getDashboard(user.getId());

        assertEquals(
                EXPECTED_DASHBOARD_QUERY_COUNT,
                statistics.getPrepareStatementCount()
        );
    }

    private User saveUser() {
        return entityManager.persistAndFlush(User.builder()
                .username("dashboard_query_user")
                .firstName("Dashboard")
                .lastName("Query")
                .password("encoded-password")
                .email("dashboard-query@driftify.com")
                .isEmailVerified(true)
                .roles(new ArrayList<>())
                .build());
    }
}
