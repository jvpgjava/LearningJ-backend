package br.org.educacao.education.material.adapters.out.persistence;

import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMaterialStore implements MaterialStore {

    private static final RowMapper<Material> MATERIAL_MAPPER = (rs, n) -> new Material(
            uuid(rs, "id"), uuid(rs, "course_id"), uuid(rs, "owner_id"),
            rs.getString("file_name"), rs.getString("storage_key"),
            rs.getString("checksum_sha256"), rs.getLong("size_bytes"),
            rs.getString("mime_type"), rs.getString("license"),
            rs.getBoolean("index_eligible"),
            MaterialStatus.valueOf(rs.getString("status")),
            instant(rs, "created_at"));

    private final JdbcTemplate jdbc;

    public JdbcMaterialStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveMaterial(Material material) {
        jdbc.update("""
                INSERT INTO materials (id, course_id, owner_id, file_name, storage_key,
                    checksum_sha256, size_bytes, mime_type, license, index_eligible, status,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now())
                """,
                material.id(), material.courseId(), material.ownerId(), material.fileName(),
                material.storageKey(), material.checksumSha256(), material.sizeBytes(),
                material.mimeType(), material.license(), material.indexEligible(),
                material.status().name(), Timestamp.from(material.createdAt()));
    }

    @Override
    public Optional<Material> findMaterialById(UUID id) {
        return jdbc.query("SELECT * FROM materials WHERE id = ?", MATERIAL_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public Optional<Material> findMaterialByStorageKey(String storageKey) {
        return jdbc.query("SELECT * FROM materials WHERE storage_key = ?", MATERIAL_MAPPER,
                        storageKey)
                .stream().findFirst();
    }

    @Override
    public List<Material> listMaterialsByCourse(UUID courseId) {
        return jdbc.query("SELECT * FROM materials WHERE course_id = ? ORDER BY created_at",
                MATERIAL_MAPPER, courseId);
    }

    @Override
    public boolean updateMaterialStatus(UUID id, MaterialStatus status, MaterialStatus expected) {
        return jdbc.update("UPDATE materials SET status = ?, updated_at = now()"
                        + " WHERE id = ? AND status = ?",
                status.name(), id, expected.name()) == 1;
    }

    @Override
    public void updateMaterialMetadata(UUID id, String license, boolean indexEligible) {
        jdbc.update("UPDATE materials SET license = ?, index_eligible = ?, updated_at = now()"
                        + " WHERE id = ?",
                license, indexEligible, id);
    }

    @Override
    public void saveUploadSession(UUID materialId, String storageKey, Instant expiresAt) {
        jdbc.update("INSERT INTO upload_sessions (id, material_id, storage_key, expires_at,"
                        + " created_at) VALUES (?, ?, ?, ?, now())",
                UUID.randomUUID(), materialId, storageKey, Timestamp.from(expiresAt));
    }

    @Override
    public Optional<Instant> findUploadSessionExpiry(UUID materialId) {
        return jdbc.query("SELECT expires_at FROM upload_sessions WHERE material_id = ?"
                        + " ORDER BY created_at DESC LIMIT 1",
                        (rs, n) -> instant(rs, "expires_at"), materialId)
                .stream().findFirst().flatMap(Optional::ofNullable);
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
