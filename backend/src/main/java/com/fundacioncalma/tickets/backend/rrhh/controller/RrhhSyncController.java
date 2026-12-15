package com.fundacioncalma.tickets.backend.rrhh.controller;

import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.fundacioncalma.tickets.backend.rrhh.dto.EstadoSincronizacionRrhhDTO;
import com.fundacioncalma.tickets.backend.rrhh.dto.RrhhSnapshotManifiestoDTO;
import com.fundacioncalma.tickets.backend.rrhh.dto.RrhhSyncBitacoraDTO;
import com.fundacioncalma.tickets.backend.rrhh.service.RrhhKafkaSyncService;
import com.fundacioncalma.tickets.backend.rrhh.service.RrhhSnapshotArchiveService;
import com.fundacioncalma.tickets.backend.rrhh.service.RrhhSnapshotAuditStore;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/rrhh-sync")
@RequiredArgsConstructor
public class RrhhSyncController {

    private final RrhhKafkaSyncService syncService;
    private final RrhhSnapshotAuditStore auditStore;
    private final RrhhSnapshotArchiveService archiveService;

    @GetMapping
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public EstadoSincronizacionRrhhDTO obtenerEstado() {
        return syncService.obtenerEstado();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public EstadoSincronizacionRrhhDTO solicitarSincronizacionManual() {
        return syncService.solicitarSincronizacionManual();
    }

    @GetMapping("/snapshots")
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public List<RrhhSnapshotManifiestoDTO> listarManifiestos(
            @RequestParam(defaultValue = "10") int limite,
            @RequestParam(defaultValue = "0") int desde) {
        return auditStore.listarManifiestos(limitarDesde(desde), limitar(limite));
    }

    @GetMapping("/bitacora")
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public List<RrhhSyncBitacoraDTO> consultarBitacora(
            @RequestParam(defaultValue = "50") int limite,
            @RequestParam(defaultValue = "0") int desde) {
        return auditStore.bitacoraReciente(limitarDesde(desde), limitar(limite));
    }

    @GetMapping("/snapshots/{snapshotId}/bitacora")
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public List<RrhhSyncBitacoraDTO> consultarBitacoraSnapshot(
            @PathVariable UUID snapshotId,
            @RequestParam(defaultValue = "100") int limite) {
        RrhhSnapshotManifiestoDTO manifiesto = manifiesto(snapshotId);
        return auditStore.bitacoraSnapshot(
                snapshotId,
                manifiesto.solicitudId(),
                limitar(limite));
    }

    @GetMapping("/snapshots/{snapshotId}/archivo")
    @PreAuthorize("hasAnyRole('Administrador', 'Superadmin')")
    public ResponseEntity<Resource> descargarArchivo(@PathVariable UUID snapshotId) {
        RrhhSnapshotManifiestoDTO manifiesto = manifiesto(snapshotId);
        if (manifiesto.archivoNombre() == null || !"APLICADO".equals(manifiesto.estado())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El archivo del snapshot no está disponible");
        }
        try {
            Resource archivo = archiveService.abrir(manifiesto.archivoNombre());
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .cacheControl(org.springframework.http.CacheControl.noStore())
                    .header("X-Content-Type-Options", "nosniff")
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment()
                                    .filename(manifiesto.archivoNombre(), StandardCharsets.UTF_8)
                                    .build()
                                    .toString())
                    .body(archivo);
        } catch (FileNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El archivo del snapshot ya no existe", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("No se pudo abrir el archivo de sincronización", e);
        }
    }

    private RrhhSnapshotManifiestoDTO manifiesto(UUID snapshotId) {
        return auditStore.manifiesto(snapshotId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No se encontró el manifiesto solicitado"));
    }

    private int limitar(int limite) {
        if (limite < 1 || limite > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El límite debe estar entre 1 y 200");
        }
        return limite;
    }

    private int limitarDesde(int desde) {
        if (desde < 0 || desde > 100_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El desplazamiento debe estar entre 0 y 100000");
        }
        return desde;
    }
}
