package com.fundacioncalma.tickets.backend.rrhh.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

import java.util.UUID;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fundacioncalma.tickets.backend.rrhh.cliente.EmpleadoRrhh;
import com.fundacioncalma.tickets.backend.rrhh.kafka.EventoEmpleadoRrhh;
import com.fundacioncalma.tickets.backend.usuario.service.ProvisionamientoCuentasService;
import com.fasterxml.jackson.databind.ObjectMapper;

class RrhhKafkaSyncServiceTest {

    @Test
    void ignoraUnEventoConVersionYaAplicada() throws Exception {
        RrhhSyncStateStore stateStore = mock(RrhhSyncStateStore.class);
        RrhhSincronizador sincronizador = mock(RrhhSincronizador.class);
        when(stateStore.obtener()).thenReturn(
                new RrhhSyncStateStore.SyncState(5, true, 5L, UUID.randomUUID(), null));
        RrhhKafkaSyncService service = crearServicio(stateStore, sincronizador);
        String mensaje = new ObjectMapper().writeValueAsString(
                new EventoEmpleadoRrhh(1, "DELETE", null, 5, UUID.randomUUID(), null, null));

        service.recibir(mensaje);

        verify(sincronizador, never()).desactivar(org.mockito.ArgumentMatchers.any());
        verify(stateStore, never()).guardarCursorCambio(5);
    }

    @Test
    void noAvanzaSobreUnSaltoDeVersiones() throws Exception {
        RrhhSyncStateStore stateStore = mock(RrhhSyncStateStore.class);
        when(stateStore.obtener()).thenReturn(
                new RrhhSyncStateStore.SyncState(5, true, 5L, UUID.randomUUID(), null));
        RrhhKafkaSyncService service = crearServicio(stateStore, mock(RrhhSincronizador.class));
        UUID empleadoId = UUID.randomUUID();
        String mensaje = new ObjectMapper().writeValueAsString(
                new EventoEmpleadoRrhh(1, "UPSERT", null, 7, empleadoId,
                        new EmpleadoRrhh(empleadoId, "Ana", "Pérez", "ana@empresa.org", null,
                                null, null, "Analista", "ACTIVO", null, null, null, null, null),
                        null));

        assertThrows(IllegalStateException.class, () -> service.recibir(mensaje));

        verify(stateStore).marcarError("El flujo Kafka de RR. HH. tiene un salto de versión");
        verify(stateStore, never()).guardarCursorCambio(7);
    }

    @Test
    void completaLaSolicitudCuandoAplicaElSnapshotCorrelacionado() throws Exception {
        UUID snapshotId = UUID.randomUUID();
        UUID solicitudId = UUID.randomUUID();
        RrhhSyncStateStore stateStore = mock(RrhhSyncStateStore.class);
        when(stateStore.obtener()).thenReturn(
                new RrhhSyncStateStore.SyncState(5, false, 5L, snapshotId, solicitudId));
        when(stateStore.empleadosSnapshot(snapshotId)).thenReturn(List.of());
        when(stateStore.completarSnapshot(snapshotId, 5, 0)).thenReturn(1);
        RrhhSnapshotArchiveService archiveService = mock(RrhhSnapshotArchiveService.class);
        when(archiveService.guardar(snapshotId, solicitudId, 5, List.of()))
                .thenReturn(new RrhhSnapshotArchiveService.ArchivoSnapshot("rrhh-snapshot.json", "checksum"));
        when(stateStore.completarSolicitud(solicitudId)).thenReturn("MANUAL");
        RrhhKafkaSyncService service =
                crearServicio(stateStore, mock(RrhhSincronizador.class), archiveService);
        String mensaje = new ObjectMapper().writeValueAsString(
                new EventoEmpleadoRrhh(1, "SNAPSHOT_FIN", snapshotId, 5, null, null, solicitudId));

        service.recibir(mensaje);

        verify(stateStore).completarSolicitud(solicitudId);
        verify(stateStore, times(1)).completarSnapshot(snapshotId, 5, 0);
    }

    @Test
    void encolaSnapshotAutomaticoConElIntervaloConfigurado() {
        UUID solicitudId = UUID.randomUUID();
        RrhhSyncStateStore stateStore = mock(RrhhSyncStateStore.class);
        RrhhSnapshotAuditStore auditStore = mock(RrhhSnapshotAuditStore.class);
        when(stateStore.crearSolicitudAutomatica(300_000)).thenReturn(solicitudId);
        RrhhKafkaSyncService service = crearServicio(
                stateStore,
                mock(RrhhSincronizador.class),
                mock(RrhhSnapshotArchiveService.class),
                auditStore,
                300_000);

        service.solicitarSnapshotAutomatico();

        verify(auditStore).registrarSolicitud(solicitudId, "SOLICITUD_AUTOMATICA_CREADA", null);
    }

    @Test
    void rechazaLaSolicitudManualDuranteElCooldown() {
        RrhhSyncStateStore stateStore = mock(RrhhSyncStateStore.class);
        when(stateStore.crearSolicitudManual()).thenThrow(
                new IllegalStateException("La sincronización manual está en cooldown"));
        RrhhKafkaSyncService service = crearServicio(stateStore, mock(RrhhSincronizador.class));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                service::solicitarSincronizacionManual);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatusCode());
    }

    private RrhhKafkaSyncService crearServicio(
            RrhhSyncStateStore stateStore,
            RrhhSincronizador sincronizador) {
        return crearServicio(stateStore, sincronizador, mock(RrhhSnapshotArchiveService.class));
    }

    private RrhhKafkaSyncService crearServicio(
            RrhhSyncStateStore stateStore,
            RrhhSincronizador sincronizador,
            RrhhSnapshotArchiveService archiveService) {
        return crearServicio(stateStore, sincronizador, archiveService, mock(RrhhSnapshotAuditStore.class), 60_000);
    }

    private RrhhKafkaSyncService crearServicio(
            RrhhSyncStateStore stateStore,
            RrhhSincronizador sincronizador,
            RrhhSnapshotArchiveService archiveService,
            RrhhSnapshotAuditStore auditStore,
            long intervaloMs) {
        return new RrhhKafkaSyncService(
                stateStore,
                auditStore,
                archiveService,
                sincronizador,
                mock(ProvisionamientoCuentasService.class),
                new ObjectMapper(),
                new PlatformTransactionManager() {
                    @Override
                    public TransactionStatus getTransaction(TransactionDefinition definition) {
                        return new SimpleTransactionStatus();
                    }

                    @Override
                    public void commit(TransactionStatus status) {}

                    @Override
                    public void rollback(TransactionStatus status) {}
                },
                intervaloMs);
    }
}
