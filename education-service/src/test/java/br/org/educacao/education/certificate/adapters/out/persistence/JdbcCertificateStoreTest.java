package br.org.educacao.education.certificate.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcCertificateStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcCertificateStore store() {
        return new JdbcCertificateStore(jdbc);
    }

    private final UUID userId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID certificateId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void certificadosECodigos() {
        var store = store();
        Map<String, Object> row = new HashMap<>();
        row.put("id", certificateId);
        row.put("user_id", userId);
        row.put("course_id", courseId);
        row.put("code", "ABCDEFGHJKLM");
        row.put("status", "ACTIVE");
        row.put("shared", false);
        row.put("issued_at", now);
        row.put("revoked_at", null);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    RowMapper<?> mapper = inv.getArgument(1);
                    return java.util.List.of(mapper.mapRow(
                            br.org.educacao.education.JdbcTestFixture.row(row), 0));
                });
        Certificate certificate = new Certificate(certificateId, userId, courseId,
                "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false, now, null);
        assertEquals("ABCDEFGHJKLM", store.insertIfAbsent(certificate).code());
        assertTrue(store.findById(certificateId).isPresent());
        assertTrue(store.findByUserAndCourse(userId, courseId).isPresent());
        assertTrue(store.findByCode("ABCDEFGHJKLM").isPresent());
        assertEquals(1, store.listByUser(userId).size());
        store.updateShared(certificateId, true);
        store.revoke(certificateId, userId, "fraude", now);
    }
}
