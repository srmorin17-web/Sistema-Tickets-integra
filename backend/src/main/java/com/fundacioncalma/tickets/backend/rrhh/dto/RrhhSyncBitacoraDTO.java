package com.fundacioncalma.tickets.backend.rrhh.dto;

import java.time.Instant;
import java.util.UUID;

public record RrhhSyncBitacoraDTO(
        long id,
        UUID snapshotId,
        UUID solicitudId,
        String evento,
        Long version,
        UUID idEmpleado,
        String detalle,
        Instant ocurridoEn) {
}
