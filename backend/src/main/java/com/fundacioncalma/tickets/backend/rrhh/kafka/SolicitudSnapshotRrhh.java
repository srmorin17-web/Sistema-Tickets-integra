package com.fundacioncalma.tickets.backend.rrhh.kafka;

import java.util.UUID;

public record SolicitudSnapshotRrhh(int schemaVersion, UUID solicitudId) {
}
