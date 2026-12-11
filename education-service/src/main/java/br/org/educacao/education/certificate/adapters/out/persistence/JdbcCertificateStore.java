package br.org.educacao.education.certificate.adapters.out.persistence;

import br.org.educacao.education.certificate.application.port.out.CertificateStore;
import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCertificateStore implements CertificateStore {

    private static final RowMapper<Certificate> CERTIFICATE_MAPPER = (rs, n) -> new Certificate(
            uuid(rs, "id"), uuid(rs, "user_id"), uuid(rs, "course_id"),
            codeOf(rs), CertificateStatus.valueOf(rs.getString("status")),
            rs.getBoolean("shared"), instant(rs, "issued_at"), instant(rs, "revoked_at"));

    private final JdbcTemplate jdbc;

    public JdbcCertificateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Certificate insertIfAbsent(Certificate certificate) {
        try {
            jdbc.update("""
                    INSERT INTO certificates (id, user_id, course_id, status, shared, issued_at,
                        revoked_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (user_id, course_id) DO NOTHING
                    """,
                    certificate.id(), certificate.userId(), certificate.courseId(),
                    certificate.status().name(), certificate.shared(),
                    Timestamp.from(certificate.issuedAt()),
                    certificate.revokedAt() == null ? null
                            : Timestamp.from(certificate.revokedAt()));
            jdbc.update("INSERT INTO verification_codes (code, certificate_id) VALUES (?, ?)"
                            + " ON CONFLICT (code) DO NOTHING",
                    certificate.code(), certificate.id());
        } catch (DataAccessException e) {
            throw new IllegalStateException("falha ao emitir certificado", e);
        }
        return findByUserAndCourse(certificate.userId(), certificate.courseId())
                .orElseThrow(() -> new IllegalStateException("certificado não emitido"));
    }

    @Override
    public Optional<Certificate> findById(UUID certificateId) {
        return jdbc.query("SELECT * FROM certificates c"
                        + " LEFT JOIN verification_codes v ON v.certificate_id = c.id"
                        + " WHERE c.id = ?",
                        CERTIFICATE_MAPPER, certificateId)
                .stream().findFirst();
    }

    @Override
    public Optional<Certificate> findByUserAndCourse(UUID userId, UUID courseId) {
        return jdbc.query("SELECT * FROM certificates c"
                        + " LEFT JOIN verification_codes v ON v.certificate_id = c.id"
                        + " WHERE c.user_id = ? AND c.course_id = ?",
                        CERTIFICATE_MAPPER, userId, courseId)
                .stream().findFirst();
    }

    @Override
    public Optional<Certificate> findByCode(String code) {
        return jdbc.query("SELECT * FROM certificates c"
                        + " JOIN verification_codes v ON v.certificate_id = c.id"
                        + " WHERE v.code = ?",
                        CERTIFICATE_MAPPER, code)
                .stream().findFirst();
    }

    @Override
    public List<Certificate> listByUser(UUID userId) {
        return jdbc.query("SELECT * FROM certificates c"
                        + " LEFT JOIN verification_codes v ON v.certificate_id = c.id"
                        + " WHERE c.user_id = ? ORDER BY c.issued_at DESC",
                CERTIFICATE_MAPPER, userId);
    }

    @Override
    public void updateShared(UUID certificateId, boolean shared) {
        jdbc.update("UPDATE certificates SET shared = ? WHERE id = ?", shared, certificateId);
    }

    @Override
    public void revoke(UUID certificateId, UUID revokedBy, String reason, Instant revokedAt) {
        jdbc.update("UPDATE certificates SET status = 'REVOKED', revoked_at = ? WHERE id = ?",
                Timestamp.from(revokedAt), certificateId);
        jdbc.update("""
                INSERT INTO certificate_revocations (id, certificate_id, reason, revoked_by,
                    revoked_at)
                VALUES (?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(), certificateId, reason, revokedBy,
                Timestamp.from(revokedAt));
    }

    private static String codeOf(ResultSet rs) throws SQLException {
        return rs.getString("code");
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value == null) {
            return null;
        }
        if (value instanceof UUID uuid) {
            return uuid;
        }
        return UUID.fromString(value.toString());
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }
}
