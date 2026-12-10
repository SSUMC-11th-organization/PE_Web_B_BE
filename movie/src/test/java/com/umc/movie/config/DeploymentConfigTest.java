package com.umc.movie.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeploymentConfigTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void productionUsesRdsAndExplicitFrontendWithoutChangingSchema() {
        runner.withPropertyValues("spring.profiles.active=prod", "DB_HOST=sample.rds.invalid",
                "DB_NAME=existing_movie", "DB_USER=movie_app", "DB_PASSWORD=test-only",
                "FRONTEND_ORIGIN=https://front.example").run(context -> {
            var env = context.getEnvironment();
            assertThat(env.getProperty("spring.datasource.url"))
                    .isEqualTo("jdbc:mysql://sample.rds.invalid:3306/existing_movie?characterEncoding=UTF-8");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
            assertThat(env.getProperty("server.address")).isEqualTo("0.0.0.0");
            assertThat(env.getProperty("app.cors.allowed-origins")).isEqualTo("https://front.example");
        });
    }

    @Test
    void productionDoesNotSilentlyFallBackToLocalDatabaseOrFrontend() {
        runner.withPropertyValues("spring.profiles.active=prod").run(context -> {
            assertThatThrownBy(() -> context.getEnvironment().getProperty("spring.datasource.url"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DB_HOST");
            assertThatThrownBy(() -> context.getEnvironment().getProperty("app.cors.allowed-origins"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("FRONTEND_ORIGIN");
        });
    }

    @Test
    void localProfileKeepsExistingDatabaseNameAndValidation() {
        runner.withPropertyValues("spring.profiles.active=local").run(context -> {
            var env = context.getEnvironment();
            assertThat(env.getProperty("spring.datasource.url")).contains("localhost:3306/umc_movie");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        });
    }

    @Test
    void testProfileUsesOnlyDisposableH2Database() {
        runner.withPropertyValues("spring.profiles.active=test").run(context -> {
            var env = context.getEnvironment();
            assertThat(env.getProperty("spring.datasource.url")).startsWith("jdbc:h2:mem:");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("create-drop");
        });
    }
}
