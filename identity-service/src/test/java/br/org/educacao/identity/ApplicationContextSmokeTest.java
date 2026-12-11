package br.org.educacao.identity;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.identity.access.adapters.out.persistence.repository.GrantJpaRepository;
import br.org.educacao.identity.access.adapters.out.persistence.repository.RoleJpaRepository;
import br.org.educacao.identity.audit.adapters.out.persistence.repository.AuditEntryJpaRepository;
import br.org.educacao.identity.creator.adapters.out.persistence.repository.CreatorApplicationJpaRepository;
import br.org.educacao.identity.invitation.adapters.out.persistence.repository.InvitationJpaRepository;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.MembershipJpaRepository;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.OrganizationJpaRepository;
import br.org.educacao.identity.profile.adapters.out.persistence.repository.UserProfileJpaRepository;
import br.org.educacao.identity.shared.adapters.out.persistence.repository.RevokedTokenJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration",
        "oidc.issuer-uri=http://localhost:18080/realms/learningj"
})
class ApplicationContextSmokeTest {

    static final String EXCLUDED_AUTOCONFIG = "spring.autoconfigure.exclude="
            + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
            + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration,"
            + "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration";

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    @TestConfiguration
    static class MockInfrastructureConfig {

        @Bean
        UserProfileJpaRepository userProfileJpaRepository() {
            return Mockito.mock(UserProfileJpaRepository.class);
        }

        @Bean
        RoleJpaRepository roleJpaRepository() {
            return Mockito.mock(RoleJpaRepository.class);
        }

        @Bean
        GrantJpaRepository grantJpaRepository() {
            return Mockito.mock(GrantJpaRepository.class);
        }

        @Bean
        CreatorApplicationJpaRepository creatorApplicationJpaRepository() {
            return Mockito.mock(CreatorApplicationJpaRepository.class);
        }

        @Bean
        OrganizationJpaRepository organizationJpaRepository() {
            return Mockito.mock(OrganizationJpaRepository.class);
        }

        @Bean
        MembershipJpaRepository membershipJpaRepository() {
            return Mockito.mock(MembershipJpaRepository.class);
        }

        @Bean
        InvitationJpaRepository invitationJpaRepository() {
            return Mockito.mock(InvitationJpaRepository.class);
        }

        @Bean
        AuditEntryJpaRepository auditEntryJpaRepository() {
            return Mockito.mock(AuditEntryJpaRepository.class);
        }

        @Bean
        RevokedTokenJpaRepository revokedTokenJpaRepository() {
            return Mockito.mock(RevokedTokenJpaRepository.class);
        }

        @Bean
        JdbcTemplate jdbcTemplate() {
            return Mockito.mock(JdbcTemplate.class);
        }
    }

    static BeanFactoryPostProcessor mockInfrastructureInitializer() {
        return beanFactory -> {
            DefaultListableBeanFactory factory = (DefaultListableBeanFactory) beanFactory;
            factory.registerSingleton("userProfileJpaRepository",
                    Mockito.mock(UserProfileJpaRepository.class));
            factory.registerSingleton("roleJpaRepository",
                    Mockito.mock(RoleJpaRepository.class));
            factory.registerSingleton("grantJpaRepository",
                    Mockito.mock(GrantJpaRepository.class));
            factory.registerSingleton("creatorApplicationJpaRepository",
                    Mockito.mock(CreatorApplicationJpaRepository.class));
            factory.registerSingleton("organizationJpaRepository",
                    Mockito.mock(OrganizationJpaRepository.class));
            factory.registerSingleton("membershipJpaRepository",
                    Mockito.mock(MembershipJpaRepository.class));
            factory.registerSingleton("invitationJpaRepository",
                    Mockito.mock(InvitationJpaRepository.class));
            factory.registerSingleton("auditEntryJpaRepository",
                    Mockito.mock(AuditEntryJpaRepository.class));
            factory.registerSingleton("revokedTokenJpaRepository",
                    Mockito.mock(RevokedTokenJpaRepository.class));
            factory.registerSingleton("jdbcTemplate", Mockito.mock(JdbcTemplate.class));
            factory.registerSingleton("mockJwtDecoder", Mockito.mock(JwtDecoder.class));
        };
    }

    @Test
    void contextLoads() {
    }

    @Test
    void semIssuerUriFalhaFechado() {
        BeanCreationException ex = assertThrows(BeanCreationException.class, () ->
                new SpringApplicationBuilder(IdentityApplication.class)
                        .web(WebApplicationType.NONE)
                        .initializers(ctx -> ctx.addBeanFactoryPostProcessor(
                                mockInfrastructureInitializer()))
                        .properties("oidc.issuer-uri=", EXCLUDED_AUTOCONFIG)
                        .run());
        Throwable cause = ex;
        boolean found = false;
        while (cause != null) {
            if (cause instanceof IllegalStateException
                    && cause.getMessage() != null
                    && cause.getMessage().contains("OIDC_ISSUER_URI")) {
                found = true;
                break;
            }
            cause = cause.getCause();
        }
        assertTrue(found, "esperava IllegalStateException de OIDC_ISSUER_URI na cadeia: " + ex);
        assertInstanceOf(BeanCreationException.class, ex);
    }
}
