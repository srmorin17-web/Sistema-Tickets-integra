package com.fundacioncalma.tickets.backend.rrhh.dto;

import java.time.Instant;
import java.util.UUID;

public record RrhhSnapshotManifiestoDTO(
        UUID snapshotId,
        UUID solicitudId,
        long version,
        String estado,
        Instant iniciadoEn,
        Instant finalizadoEn,
        long totalRegistros,
        String checksumSha256,
        String archivoNombre,
        String error) {
}
