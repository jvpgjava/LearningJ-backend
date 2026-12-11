package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.certificate.application.port.in.CertificateUseCase;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase.CertificateView;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase.VerificationResult;
import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CertificateController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CertificateControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CertificateUseCase certificates;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID COURSE_ID = UUID.randomUUID();

    private CertificateView view() {
        Certificate certificate = new Certificate(UUID.randomUUID(), ACTOR, COURSE_ID,
                "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false, Instant.now(), null);
        return new CertificateView(certificate, "Java Básico", "java-basico");
    }

    @Test
    void listarMeusCertificados() throws Exception {
        when(certificates.listMyCertificates(any())).thenReturn(List.of(view()));
        mockMvc.perform(get("/api/v1/me/certificates")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseTitle").value("Java Básico"))
                .andExpect(jsonPath("$[0].code").value("ABCDEFGHJKLM"));
    }

    @Test
    void downloadRetornaPdf() throws Exception {
        UUID id = UUID.randomUUID();
        when(certificates.downloadMyCertificate(any(), any()))
                .thenReturn("%PDF-1.7 fake".getBytes());
        mockMvc.perform(get("/api/v1/me/certificates/" + id + "/download")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void verificacaoPublicaNaoExigeToken() throws Exception {
        when(certificates.verifyByCode("ABCDEFGHJKLM")).thenReturn(new VerificationResult(
                "ABCDEFGHJKLM", true, "ACTIVE", "Java Básico", Instant.now(), true));
        mockMvc.perform(get("/api/v1/certificates/verify/ABCDEFGHJKLM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.courseTitle").value("Java Básico"));
    }

    @Test
    void meusCertificadosSemTokenRetorna401() throws Exception {
        mockMvc.perform(get("/api/v1/me/certificates"))
                .andExpect(status().isUnauthorized());
    }
}
