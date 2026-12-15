package com.fundacioncalma.tickets.backend.rrhh.kafka;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class EventoEmpleadoRrhhJsonTest {

    @Test
    void deserializaElContratoCamelCaseEmitidoPorRrhh() throws Exception {
        UUID id = UUID.randomUUID();
        String json = """
                {
                  "schemaVersion": 1,
                  "tipo": "UPSERT",
                  "snapshotId": null,
                  "version": 9,
                  "idEmpleado": "%s",
                  "empleado": {
                    "id": "%s",
                    "nombres": "Ana",
                    "apellidos": "Pérez",
                    "correoCorporativo": "ana@empresa.org",
                    "estadoLaboral": "ACTIVO",
                    "fechaIngreso": "2024-01-15"
                  }
                }
                """.formatted(id, id);

        EventoEmpleadoRrhh evento = new ObjectMapper().findAndRegisterModules()
                .readValue(json, EventoEmpleadoRrhh.class);

        assertEquals(1, evento.schemaVersion());
        assertEquals("UPSERT", evento.tipo());
        assertEquals(id, evento.idEmpleado());
        assertEquals(id, evento.empleado().id());
        assertEquals("ana@empresa.org", evento.empleado().correoCorporativo());
    }
}
