package com.pulsia.security;

import com.pulsia.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static AppProperties props(String env, String secret) {
        return new AppProperties(env, "America/Argentina/Buenos_Aires", null,
                new AppProperties.Jwt(secret, 24), new AppProperties.Security(5, 15, 15), null, null);
    }

    @Test
    void productionRefusesTheExampleSecret() {
        // "prod" es el valor documentado (README, .env.example); "production" también se acepta
        for (String env : new String[]{"prod", "production", "PROD"}) {
            assertThatThrownBy(() -> new JwtService(props(env, AppProperties.DEV_JWT_SECRET), Clock.systemUTC()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("JWT_SECRET");
        }
    }

    @Test
    void developmentAllowsTheExampleSecretAndProductionAllowsARealOne() {
        assertThatCode(() -> new JwtService(props("dev", AppProperties.DEV_JWT_SECRET), Clock.systemUTC()))
                .doesNotThrowAnyException();
        assertThatCode(() -> new JwtService(props("production", "una-clave-larga-y-secreta-de-verdad-123456"), Clock.systemUTC()))
                .doesNotThrowAnyException();
    }

    @Test
    void shortSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService(props("dev", "corta"), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}
