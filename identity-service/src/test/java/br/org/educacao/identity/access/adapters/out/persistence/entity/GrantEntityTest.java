package br.org.educacao.identity.access.adapters.out.persistence.entity;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.identity.access.domain.model.ScopeType;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GrantEntityTest {

    private static Instant fieldValue(GrantEntity entity, String name) throws Exception {
        Field field = GrantEntity.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Instant) field.get(entity);
    }

    @Test
    void onCreatePreencheDatas() throws Exception {
        GrantEntity entity = new GrantEntity(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), ScopeType.GLOBAL, null, Instant.now(), null, null, null);

        entity.onCreate();

        assertNotNull(fieldValue(entity, "createdAt"));
        assertNotNull(fieldValue(entity, "updatedAt"));
    }

    @Test
    void onUpdateAtualizaUpdatedAt() throws Exception {
        GrantEntity entity = new GrantEntity(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), ScopeType.GLOBAL, null, Instant.now(), null, null, null);
        entity.onCreate();
        Instant before = fieldValue(entity, "updatedAt");
        Thread.sleep(2);

        entity.onUpdate();

        assertTrue(!fieldValue(entity, "updatedAt").isBefore(before));
    }
}
