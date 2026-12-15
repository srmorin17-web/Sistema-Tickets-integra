package com.fundacioncalma.tickets.backend.rrhh.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;

class RrhhSnapshotArchiveServiceTest {

    @TempDir
    Path directorio;

    @Test
    void guardaElPayloadCompletoConSuChecksum() throws Exception {
        UUID snapshotId = UUID.randomUUID();
        RrhhSnapshotArchiveService service =
                new RrhhSnapshotArchiveService(new ObjectMapper(), directorio.toString());

        var archivo = service.guardar(
                snapshotId,
                null,
                17,
                List.of("{\"id\":\"empleado-1\",\"correoCorporativo\":\"persona@empresa.test\"}"));

        Path ruta = directorio.resolve(archivo.nombre());
        var json = new ObjectMapper().readTree(ruta.toFile());
        assertTrue(Files.isRegularFile(ruta));
        assertEquals(snapshotId.toString(), json.get("snapshotId").asText());
        assertEquals(17, json.get("version").asLong());
        assertEquals(1, json.get("empleados").size());
        assertEquals(64, archivo.checksumSha256().length());
    }

    @Test
    void noPermiteLeerArchivosFueraDelDirectorioDeSnapshots() {
        RrhhSnapshotArchiveService service =
                new RrhhSnapshotArchiveService(new ObjectMapper(), directorio.toString());

        assertThrows(IllegalArgumentException.class, () -> service.abrir("../secreto.json"));
        assertFalse(Files.exists(directorio.resolve("secreto.json")));
    }
}
