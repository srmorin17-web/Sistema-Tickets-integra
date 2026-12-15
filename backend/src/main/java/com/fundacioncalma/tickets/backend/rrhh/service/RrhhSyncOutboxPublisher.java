package com.fundacioncalma.tickets.backend.rrhh.service;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fundacioncalma.tickets.backend.rrhh.kafka.SolicitudSnapshotRrhh;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RrhhSyncOutboxPublisher {

    private final RrhhSyncStateStore stateStore;
    private final RrhhSnapshotAuditStore auditStore;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final TransactionTemplate transaccion;
    private final String topico;

    public RrhhSyncOutboxPublisher(
            RrhhSyncStateStore stateStore,
            RrhhSnapshotAuditStore auditStore,
            KafkaTemplate<String, Object> kafkaTemplate,
            PlatformTransactionManager transactionManager,
            @Value("${rrhh.kafka.request-topic:rrhh.empleados.snapshot-request.v1}") String topico) {
        this.stateStore = stateStore;
        this.auditStore = auditStore;
        this.kafkaTemplate = kafkaTemplate;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.topico = topico;
    }

    @Scheduled(fixedDelayString = "${rrhh.kafka.request-poll-ms:1000}")
    public void publicarPendientes() {
        for (int i = 0; i < 10; i++) {
            try {
                Boolean publicada = transaccion.execute(status -> publicarSiguiente());
                if (!Boolean.TRUE.equals(publicada)) {
                    return;
                }
            } catch (RuntimeException e) {
                log.error("No se pudo enviar la solicitud manual de snapshot a Kafka; se reintentará.", e);
                return;
            }
        }
    }

    private boolean publicarSiguiente() {
        RrhhSyncStateStore.SolicitudPendiente solicitud = stateStore.siguienteSolicitudPendiente();
        if (solicitud == null) {
            return false;
        }
        try {
            kafkaTemplate.send(
                            topico,
                            solicitud.solicitudId().toString(),
                            new SolicitudSnapshotRrhh(1, solicitud.solicitudId()))
                    .get(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió el envío de la solicitud manual a Kafka", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka no confirmó la solicitud manual de snapshot", e);
        }
        stateStore.marcarSolicitudEnviada(solicitud);
        auditStore.registrarSolicitud(
                solicitud.solicitudId(),
                "SOLICITUD_" + solicitud.origen() + "_ENVIADA",
                null);
        return true;
    }
}
