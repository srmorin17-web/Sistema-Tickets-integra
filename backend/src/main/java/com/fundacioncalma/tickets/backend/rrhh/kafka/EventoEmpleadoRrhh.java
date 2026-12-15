package com.fundacioncalma.tickets.backend.rrhh.kafka;

import java.util.UUID;

import com.fundacioncalma.tickets.backend.rrhh.cliente.EmpleadoRrhh;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoEmpleadoRrhh(
        int schemaVersion,
        String tipo,
        UUID snapshotId,
        long version,
        UUID idEmpleado,
        EmpleadoRrhh empleado,
        UUID solicitudId) {
}
