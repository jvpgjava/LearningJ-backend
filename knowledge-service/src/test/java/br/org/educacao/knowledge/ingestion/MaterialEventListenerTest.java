package br.org.educacao.knowledge.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import br.org.educacao.knowledge.ingestion.adapters.in.messaging.MaterialEventListener;
import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MaterialEventListenerTest {

    @Test
    void consomeEventosValidadosERevogados() {
        IngestionUseCase ingestion = mock(IngestionUseCase.class);
        MaterialEventListener listener = new MaterialEventListener(ingestion);
        UUID materialId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        listener.onMaterialValidated("{\"eventId\":\"" + eventId
                + "\",\"materialId\":\"" + materialId + "\"}");
        verify(ingestion).receiveValidated(eventId, materialId, null);
        listener.onMaterialRevoked("{\"materialId\":\"" + materialId + "\"}");
        ArgumentCaptor<UUID> captor = ArgumentCaptor.forClass(UUID.class);
        verify(ingestion).receiveRevoked(captor.capture(), org.mockito.ArgumentMatchers
                .eq(materialId));
        assertEquals(null, captor.getValue());
    }

    @Test
    void payloadInvalidoEhIgnorado() {
        IngestionUseCase ingestion = mock(IngestionUseCase.class);
        MaterialEventListener listener = new MaterialEventListener(ingestion);
        listener.onMaterialValidated("sem ids");
        listener.onMaterialRevoked(null);
        verifyNoInteractions(ingestion);
    }
}
