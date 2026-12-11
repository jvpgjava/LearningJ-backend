package br.org.educacao.education.material.adapters.out.persistence;

import static br.org.educacao.education.JdbcTestFixture.noRows;
import static br.org.educacao.education.JdbcTestFixture.oneRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcMaterialStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcMaterialStore store() {
        return new JdbcMaterialStore(jdbc);
    }

    private final UUID materialId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    private Map<String, Object> materialRow() {
        return Map.ofEntries(
                Map.entry("id", materialId),
                Map.entry("course_id", courseId),
                Map.entry("owner_id", UUID.randomUUID()),
                Map.entry("file_name", "aula.pdf"),
                Map.entry("storage_key", "courses/x/aula.pdf"),
                Map.entry("checksum_sha256", "a".repeat(64)),
                Map.entry("size_bytes", 100L),
                Map.entry("mime_type", "application/pdf"),
                Map.entry("index_eligible", true),
                Map.entry("status", "QUARANTINED"),
                Map.entry("created_at", now));
    }

    private Material material() {
        return new Material(materialId, courseId, UUID.randomUUID(), "aula.pdf",
                "courses/x/aula.pdf", "a".repeat(64), 100, "application/pdf", null, true,
                MaterialStatus.QUARANTINED, now);
    }

    @Test
    void salvarEBuscar() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(materialRow()));
        store.saveMaterial(material());
        assertTrue(store.findMaterialById(materialId).isPresent());
        assertTrue(store.findMaterialByStorageKey("courses/x/aula.pdf").isPresent());
        assertEquals(1, store.listMaterialsByCourse(courseId).size());
    }

    @Test
    void buscarAusenteRetornaVazio() {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertTrue(store().findMaterialById(materialId).isEmpty());
    }

    @Test
    void atualizarStatusEMetadados() {
        var store = store();
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateMaterialStatus(materialId, MaterialStatus.VALIDATED,
                MaterialStatus.QUARANTINED));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        assertFalse(store.updateMaterialStatus(materialId, MaterialStatus.VALIDATED,
                MaterialStatus.QUARANTINED));
        store.updateMaterialMetadata(materialId, "CC-BY", false);
    }

    @Test
    void sessoesDeUpload() {
        var store = store();
        store.saveUploadSession(materialId, "courses/x/aula.pdf", now.plusSeconds(1800));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("expires_at", now.plusSeconds(1800))));
        assertTrue(store.findUploadSessionExpiry(materialId).isPresent());
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertTrue(store.findUploadSessionExpiry(materialId).isEmpty());
    }
}
