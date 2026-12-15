package com.fundacioncalma.tickets.backend.rrhh.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.fundacioncalma.tickets.backend.rrhh.cliente.EmpleadoRrhh;
import com.fundacioncalma.tickets.backend.rrhh.kafka.EventoEmpleadoRrhh;
import com.fundacioncalma.tickets.backend.rrhh.dto.EstadoSincronizacionRrhhDTO;
import com.fundacioncalma.tickets.backend.usuario.service.ProvisionamientoCuentasService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Objects;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RrhhKafkaSyncService {

    private final RrhhSyncStateStore stateStore;
    private final RrhhSnapshotAuditStore auditStore;
    private final RrhhSnapshotArchiveService archiveService;
    private final RrhhSincronizador sincronizador;
    private final ProvisionamientoCuentasService provisionamientoCuentasService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transaccion;
    private final long intervaloMs;
    private final long intervaloMinutos;

    public RrhhKafkaSyncService(
            RrhhSyncStateStore stateStore,
            RrhhSnapshotAuditStore auditStore,
            RrhhSnapshotArchiveService archiveService,
            RrhhSincronizador sincronizador,
            ProvisionamientoCuentasService provisionamientoCuentasService,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager,
            @Value("${rrhh.sync.intervalo-ms:300000}") long intervaloMs) {
        this.stateStore = stateStore;
        this.auditStore = auditStore;
        this.archiveService = archiveService;
        this.sincronizador = sincronizador;
        this.provisionamientoCuentasService = provisionamientoCuentasService;
        this.objectMapper = objectMapper;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.intervaloMs = intervaloMs;
        this.intervaloMinutos = Math.max(1, intervaloMs / 60_000);
    }

    @KafkaListener(
            topics = "${rrhh.kafka.topic:rrhh.empleados.v1}",
            groupId = "${rrhh.kafka.group-id:tickets-rrhh-sync}",
            containerFactory = "rrhhKafkaListenerContainerFactory")
    public void recibir(String mensaje) {
        EventoEmpleadoRrhh evento = null;
        try {
            evento = objectMapper.readValue(mensaje, EventoEmpleadoRrhh.class);
            EventoEmpleadoRrhh eventoAplicado = evento;
            transaccion.executeWithoutResult(status -> aplicar(eventoAplicado));
        } catch (JsonProcessingException e) {
            stateStore.marcarError("Mensaje Kafka de RR. HH. con formato inválido");
            auditStore.registrarError(null, null, null, "Mensaje Kafka de RR. HH. con formato inválido");
            throw new IllegalStateException("No se pudo interpretar un evento Kafka de RR. HH.", e);
        } catch (RuntimeException e) {
            stateStore.marcarError(errorAcotado(e));
            auditStore.registrarError(
                    evento == null ? null : evento.snapshotId(),
                    evento == null ? null : evento.solicitudId(),
                    evento == null ? null : evento.version(),
                    errorAcotado(e));
            throw e;
        }
    }

    public EstadoSincronizacionRrhhDTO obtenerEstado() {
        return stateStore.estado(true, intervaloMinutos);
    }

    @Transactional
    public EstadoSincronizacionRrhhDTO solicitarSincronizacionManual() {
        try {
            UUID solicitudId = stateStore.crearSolicitudManual();
            auditStore.registrarSolicitud(solicitudId, "SOLICITUD_MANUAL_CREADA", null);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "La sincronización manual está en cooldown o ya hay una solicitud activa",
                    e);
        }
        return obtenerEstado();
    }

    @Scheduled(
            fixedDelayString = "${rrhh.sync.intervalo-ms:300000}",
            initialDelayString = "${rrhh.sync.intervalo-ms:300000}")
    @Transactional
    public void solicitarSnapshotAutomatico() {
        UUID solicitudId = stateStore.crearSolicitudAutomatica(intervaloMs);
        if (solicitudId != null) {
            auditStore.registrarSolicitud(solicitudId, "SOLICITUD_AUTOMATICA_CREADA", null);
        }
    }

    private void aplicar(EventoEmpleadoRrhh evento) {
        if (evento == null || evento.schemaVersion() != 1 || evento.tipo() == null) {
            throw new IllegalStateException("Evento Kafka de RR. HH. inválido o sin versión compatible");
        }
        switch (evento.tipo()) {
            case "SNAPSHOT_INICIO" -> iniciarSnapshot(evento);
            case "SNAPSHOT_EMPLEADO" -> guardarEmpleadoSnapshot(evento);
            case "SNAPSHOT_FIN" -> finalizarSnapshot(evento);
            case "UPSERT" -> aplicarUpsert(evento);
            case "DELETE" -> aplicarDelete(evento);
            default -> throw new IllegalStateException("Tipo de evento Kafka de RR. HH. no reconocido");
        }
    }

    private void iniciarSnapshot(EventoEmpleadoRrhh evento) {
        validarSnapshot(evento);
        stateStore.iniciarSnapshot(evento.snapshotId(), evento.version(), evento.solicitudId());
        auditStore.iniciarSnapshot(evento.snapshotId(), evento.solicitudId(), evento.version());
    }

    private void guardarEmpleadoSnapshot(EventoEmpleadoRrhh evento) {
        validarSnapshot(evento);
        if (evento.idEmpleado() == null || evento.empleado() == null
                || !evento.idEmpleado().equals(evento.empleado().id())) {
            throw new IllegalStateException("Evento de snapshot sin un empleado válido");
        }
        RrhhSyncStateStore.SyncState estado = stateStore.obtener();
        if (!evento.snapshotId().equals(estado.snapshotId())
                || !Long.valueOf(evento.version()).equals(estado.snapshotVersion())
                || estado.snapshotCompleto()) {
            if (estado.snapshotCompleto() && evento.snapshotId().equals(estado.snapshotId())) {
                return;
            }
            throw new IllegalStateException("El empleado pertenece a un snapshot que no está activo");
        }
        try {
            stateStore.guardarEmpleadoSnapshot(
                    evento.snapshotId(),
                    evento.idEmpleado(),
                    objectMapper.writeValueAsString(evento.empleado()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el empleado del snapshot", e);
        }
    }

    private void finalizarSnapshot(EventoEmpleadoRrhh evento) {
        validarSnapshot(evento);
        RrhhSyncStateStore.SyncState estado = stateStore.obtener();
        if (!evento.snapshotId().equals(estado.snapshotId())
                || !Long.valueOf(evento.version()).equals(estado.snapshotVersion())
                || !Objects.equals(evento.solicitudId(), estado.solicitudId())) {
            throw new IllegalStateException("El cierre no corresponde al snapshot activo");
        }
        if (estado.snapshotCompleto()) {
            return;
        }

        var empleados = stateStore.empleadosSnapshot(evento.snapshotId());
        var archivo = archiveService.guardar(
                evento.snapshotId(),
                evento.solicitudId(),
                evento.version(),
                empleados);
        sincronizador.desactivarNoIncluidosEnSnapshot(evento.snapshotId());
        for (String payload : empleados) {
            try {
                EmpleadoRrhh empleado = objectMapper.readValue(payload, EmpleadoRrhh.class);
                sincronizador.guardar(empleado);
                provisionamientoCuentasService.encolarSiAutomatico(empleado.id());
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("El snapshot almacenado contiene un empleado inválido", e);
            }
        }
        if (stateStore.completarSnapshot(evento.snapshotId(), evento.version(), empleados.size()) != 1) {
            throw new IllegalStateException("No se pudo completar el snapshot de empleados");
        }
        auditStore.completarSnapshot(
                evento.snapshotId(),
                evento.solicitudId(),
                evento.version(),
                empleados.size(),
                archivo.checksumSha256(),
                archivo.nombre());
        if (evento.solicitudId() != null) {
            String origen = stateStore.completarSolicitud(evento.solicitudId());
            auditStore.registrarSolicitud(
                    evento.solicitudId(),
                    "SOLICITUD_" + origen + "_COMPLETADA",
                    "Snapshot " + evento.snapshotId());
        }
    }

    private void aplicarUpsert(EventoEmpleadoRrhh evento) {
        validarCambio(evento);
        if (evento.empleado() == null || !evento.idEmpleado().equals(evento.empleado().id())) {
            throw new IllegalStateException("Evento UPSERT sin un empleado válido");
        }
        if (!avanzarCambioSiNuevo(evento.version())) {
            return;
        }
        sincronizador.guardar(evento.empleado());
        provisionamientoCuentasService.encolarSiAutomatico(evento.idEmpleado());
        stateStore.guardarCursorCambio(evento.version());
        auditStore.registrarCambioIncremental("UPSERT", evento.version(), evento.idEmpleado());
    }

    private void aplicarDelete(EventoEmpleadoRrhh evento) {
        validarCambio(evento);
        if (!avanzarCambioSiNuevo(evento.version())) {
            return;
        }
        sincronizador.desactivar(evento.idEmpleado());
        stateStore.guardarCursorCambio(evento.version());
        auditStore.registrarCambioIncremental("DELETE", evento.version(), evento.idEmpleado());
    }

    private boolean avanzarCambioSiNuevo(long version) {
        RrhhSyncStateStore.SyncState estado = stateStore.obtener();
        if (!estado.snapshotCompleto()) {
            throw new IllegalStateException("Se recibió un cambio incremental antes del snapshot inicial");
        }
        if (version <= estado.cursorVersion()) {
            return false;
        }
        if (version != estado.cursorVersion() + 1) {
            throw new IllegalStateException("El flujo Kafka de RR. HH. tiene un salto de versión");
        }
        return true;
    }

    private void validarSnapshot(EventoEmpleadoRrhh evento) {
        if (evento.snapshotId() == null || evento.version() < 0) {
            throw new IllegalStateException("Evento de snapshot sin identificador o versión válida");
        }
    }

    private void validarCambio(EventoEmpleadoRrhh evento) {
        if (evento.idEmpleado() == null || evento.version() < 1) {
            throw new IllegalStateException("Evento incremental sin identificador o versión válida");
        }
    }

    private String errorAcotado(RuntimeException error) {
        String mensaje = error.getMessage();
        return mensaje == null ? error.getClass().getSimpleName() : mensaje.substring(0, Math.min(1000, mensaje.length()));
    }
}
