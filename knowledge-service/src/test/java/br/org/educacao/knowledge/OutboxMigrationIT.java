package br.org.educacao.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@SpringBootTest(properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@EnabledIfSystemProperty(named = "learningj.it.enabled", matches = "true")
class OutboxMigrationIT {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    @Test
    void flywayCriaOutboxEInbox() {
        Integer outbox = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'outbox'", Integer.class);
        Integer inbox = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'inbox'", Integer.class);
        assertEquals(1, outbox);
        assertEquals(1, inbox);
    }
}
