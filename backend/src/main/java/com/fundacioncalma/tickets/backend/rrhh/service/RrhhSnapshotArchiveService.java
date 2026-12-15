package com.fundacioncalma.tickets.backend.rrhh.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RrhhSnapshotArchiveService {

    private final ObjectMapper objectMapper;
    private final Path directorio;

    public RrhhSnapshotArchiveService(
            ObjectMapper objectMapper,
            @Value("${rrhh.sync.archivos.directorio:${user.dir}/data/rrhh-sync}") String directorio) {
        this.objectMapper = objectMapper;
        this.directorio = Path.of(directorio).toAbsolutePath().normalize();
    }

    public ArchivoSnapshot guardar(
            UUID snapshotId,
            UUID solicitudId,
            long version,
            List<String> empleados) {
        Path temporal = null;
        try {
            Files.createDirectories(directorio);
            String nombre = "rrhh-snapshot-" + snapshotId + ".json";
            Path destino = resolver(nombre);
            ObjectNode raiz = objectMapper.createObjectNode();
            raiz.put("schemaVersion", 1);
            raiz.put("snapshotId", snapshotId.toString());
            if (solicitudId == null) {
                raiz.putNull("solicitudId");
            } else {
                raiz.put("solicitudId", solicitudId.toString());
            }
            raiz.put("version", version);
            raiz.put("generadoEn", Instant.now().toString());
            ArrayNode registros = raiz.putArray("empleados");
            for (String empleado : empleados) {
                registros.add(objectMapper.readTree(empleado));
            }
            byte[] contenido = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(raiz);
            String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
            temporal = Files.createTempFile(directorio, snapshotId.toString(), ".tmp");
            Files.write(temporal, contenido);
            try {
                Files.move(temporal, destino, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
            }
            return new ArchivoSnapshot(nombre, checksum);
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo archivar el snapshot de empleados", e);
        } finally {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException e) {
                    log.warn("No se pudo eliminar el archivo temporal de snapshot {}.", temporal, e);
                }
            }
        }
    }

    public Resource abrir(String nombre) throws IOException {
        Path archivo = resolver(nombre);
        if (Files.isSymbolicLink(archivo) || !Files.isRegularFile(archivo)) {
            throw new java.io.FileNotFoundException("El archivo de snapshot no existe");
        }
        return new FileSystemResource(archivo);
    }

    public void eliminar(String nombre) throws IOException {
        if (nombre != null) {
            Files.deleteIfExists(resolver(nombre));
        }
    }

    public void eliminarTemporalesAnterioresA(Instant limite) throws IOException {
        if (!Files.isDirectory(directorio)) {
            return;
        }
        try (var archivos = Files.list(directorio)) {
            for (Path archivo : archivos.filter(Files::isRegularFile).toList()) {
                String nombre = archivo.getFileName().toString();
                if (nombre.startsWith("rrhh-snapshot-") && nombre.endsWith(".tmp")
                        && Files.getLastModifiedTime(archivo).toInstant().isBefore(limite)) {
                    Files.deleteIfExists(archivo);
                }
            }
        }
    }

    private Path resolver(String nombre) {
        if (nombre == null || !nombre.matches("rrhh-snapshot-[0-9a-fA-F-]{36}\\.json")) {
            throw new IllegalArgumentException("Nombre de archivo de snapshot inválido");
        }
        Path archivo = directorio.resolve(nombre).normalize();
        if (!archivo.startsWith(directorio)) {
            throw new IllegalArgumentException("Ruta de archivo de snapshot inválida");
        }
        return archivo;
    }

    public record ArchivoSnapshot(String nombre, String checksumSha256) {}
}
