package br.org.educacao.education;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.mockito.stubbing.Answer;
import org.springframework.jdbc.core.RowMapper;

/** Monta ResultSets falsos e respostas de JdbcTemplate que executam o RowMapper. */
public final class JdbcTestFixture {

    private JdbcTestFixture() {
    }

    public static ResultSet row(Map<String, Object> values) {
        ResultSet rs = mock(ResultSet.class, org.mockito.Mockito.withSettings().lenient());
        values.forEach((column, value) -> {
            try {
                when(rs.getObject(column)).thenReturn(value);
                when(rs.getString(column))
                        .thenReturn(value == null ? null : value.toString());
                if (value instanceof Number number) {
                    when(rs.getInt(column)).thenReturn(number.intValue());
                    when(rs.getLong(column)).thenReturn(number.longValue());
                    when(rs.getDouble(column)).thenReturn(number.doubleValue());
                }
                if (value instanceof Boolean bool) {
                    when(rs.getBoolean(column)).thenReturn(bool);
                }
                if (value instanceof Instant instant) {
                    when(rs.getTimestamp(column)).thenReturn(Timestamp.from(instant));
                }
                if (value instanceof UUID uuid) {
                    when(rs.getObject(column)).thenReturn(uuid);
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        return rs;
    }

    public static <T> Answer<java.util.List<T>> oneRow(Map<String, Object> values) {
        return invocation -> {
            RowMapper<T> mapper = invocation.getArgument(1);
            return java.util.List.of(mapper.mapRow(row(values), 0));
        };
    }

    public static <T> Answer<java.util.List<T>> noRows() {
        return invocation -> java.util.List.of();
    }

    public static Map<String, Object> courseRow(UUID id, String slug, String status) {
        return Map.of(
                "id", id,
                "slug", slug,
                "title", "Java Básico",
                "level", "BEGINNER",
                "owner_id", UUID.randomUUID(),
                "status", status,
                "version", 1);
    }
}
