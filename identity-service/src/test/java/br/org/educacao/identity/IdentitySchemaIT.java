package br.org.educacao.identity;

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
class IdentitySchemaIT {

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
    void flywayV2CriaTabelasF01() {
        assertEquals(1, countTable("user_profile"));
        assertEquals(1, countTable("role"));
        assertEquals(1, countTable("permission"));
        assertEquals(1, countTable("role_permission"));
        assertEquals(1, countTable("grant"));
        assertEquals(1, countTable("creator_application"));
        assertEquals(1, countTable("organization"));
        assertEquals(1, countTable("membership"));
        assertEquals(1, countTable("invitation"));
        assertEquals(1, countTable("audit_entry"));
        assertEquals(1, countTable("revoked_token"));
    }

    @Test
    void seedDeRolesEPermissoes() {
        assertEquals(12, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM role", Integer.class));
        assertEquals(16, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM permission", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM role_permission rp JOIN role r ON r.id = rp.role_id "
                        + "WHERE r.code = 'TEACHER' AND rp.permission_code = 'course:edit'",
                Integer.class));
    }

    private Integer countTable(String table) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = '" + table + "'",
                Integer.class);
    }
}
