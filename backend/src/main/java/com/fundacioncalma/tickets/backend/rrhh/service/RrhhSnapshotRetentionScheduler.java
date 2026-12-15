package com.fundacioncalma.tickets.backend.rrhh.service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RrhhSnapshotRetentionScheduler {

    private final RrhhSnapshotAuditStore auditStore;
    private final RrhhSnapshotArchiveService archiveService;
    private final int retencionDias;

    public RrhhSnapshotRetentionScheduler(
            RrhhSnapshotAuditStore auditStore,
            RrhhSnapshotArchiveService archiveService,
            @Value("${rrhh.sync.archivos.retencion-dias:90}") int retencionDias) {
        if (retencionDias < 1) {
            throw new IllegalArgumentException("La retención de archivos RR. HH. debe ser de al menos un día");
        }
        this.auditStore = auditStore;
        this.archiveService = archiveService;
        this.retencionDias = retencionDias;
    }

    @Scheduled(cron = "${rrhh.sync.archivos.retencion-cron:0 30 3 * * *}")
    public void aplicarRetencion() {
        for (RrhhSnapshotAuditStore.ArchivoSnapshot archivo : auditStore.archivosExpirados(retencionDias)) {
            try {
                String nombre = archivo.archivoNombre() == null
                        ? "rrhh-snapshot-" + archivo.snapshotId() + ".json"
                        : archivo.archivoNombre();
                archiveService.eliminar(nombre);
            } catch (IOException e) {
                log.error("No se pudo eliminar el archivo de snapshot vencido {}.", archivo.archivoNombre(), e);
                continue;
            }
            auditStore.eliminarManifiesto(archivo.snapshotId());
        }
        Instant limite = Instant.now().minus(Duration.ofDays(retencionDias));
        try {
            archiveService.eliminarTemporalesAnterioresA(limite);
        } catch (IOException e) {
            log.error("No se pudieron eliminar archivos temporales de snapshots vencidos.", e);
        }
        auditStore.eliminarBitacoraAntigua(retencionDias);
    }
}
