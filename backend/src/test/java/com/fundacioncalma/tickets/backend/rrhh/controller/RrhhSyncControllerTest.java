package com.fundacioncalma.tickets.backend.rrhh.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.fundacioncalma.tickets.backend.rrhh.service.RrhhKafkaSyncService;
import com.fundacioncalma.tickets.backend.rrhh.service.RrhhSnapshotArchiveService;
import com.fundacioncalma.tickets.backend.rrhh.service.RrhhSnapshotAuditStore;

class RrhhSyncControllerTest {

    @Test
    void listaManifiestosDesdeElDesplazamientoSolicitado() {
        RrhhSnapshotAuditStore auditStore = mock(RrhhSnapshotAuditStore.class);
        when(auditStore.listarManifiestos(5, 10)).thenReturn(List.of());
        RrhhSyncController controller = crearController(auditStore);

        assertEquals(List.of(), controller.listarManifiestos(10, 5));

        verify(auditStore).listarManifiestos(5, 10);
    }

    @Test
    void listaBitacoraDesdeElDesplazamientoSolicitado() {
        RrhhSnapshotAuditStore auditStore = mock(RrhhSnapshotAuditStore.class);
        when(auditStore.bitacoraReciente(60, 31)).thenReturn(List.of());
        RrhhSyncController controller = crearController(auditStore);

        assertEquals(List.of(), controller.consultarBitacora(31, 60));

        verify(auditStore).bitacoraReciente(60, 31);
    }

    @Test
    void rechazaDesplazamientosFueraDelRangoPermitido() {
        RrhhSyncController controller = crearController(mock(RrhhSnapshotAuditStore.class));

        assertThrows(ResponseStatusException.class, () -> controller.listarManifiestos(5, -1));
        assertThrows(ResponseStatusException.class, () -> controller.listarManifiestos(5, 100_001));
    }

    private RrhhSyncController crearController(RrhhSnapshotAuditStore auditStore) {
        return new RrhhSyncController(
                mock(RrhhKafkaSyncService.class),
                auditStore,
                mock(RrhhSnapshotArchiveService.class));
    }
}
