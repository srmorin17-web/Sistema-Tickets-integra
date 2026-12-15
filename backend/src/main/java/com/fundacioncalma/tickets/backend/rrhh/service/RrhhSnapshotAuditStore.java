package com.fundacioncalma.tickets.backend.rrhh.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fundacioncalma.tickets.backend.rrhh.dto.RrhhSnapshotManifiestoDTO;
import com.fundacioncalma.tickets.backend.rrhh.dto.RrhhSyncBitacoraDTO;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class RrhhSnapshotAuditStore {

    private final JdbcTemplate jdbcTemplate;

    public void iniciarSnapshot(UUID snapshotId, UUID solicitudId, long version) {
        jdbcTemplate.update(
                """
                INSERT INTO integracion.rrhh_snapshot_manifiesto
                    (snapshot_id, solicitud_id, version, estado, iniciado_en)
                VALUES (?, ?, ?, 'RECIBIENDO', CURRENT_TIMESTAMP)
                ON CONFLICT (snapshot_id) DO UPDATE
                SET solicitud_id = EXCLUDED.solicitud_id, version = EXCLUDED.version,
                    estado = 'RECIBIENDO', iniciado_en = CURRENT_TIMESTAMP,
                    finalizado_en = NULL, total_registros = 0,
                    checksum_sha256 = NULL, archivo_nombre = NULL, error = NULL
                """,
                snapshotId,
                solicitudId,
                version);
        registrar(snapshotId, solicitudId, "SNAPSHOT_INICIO", version, null, null);
    }

    public void completarSnapshot(
            UUID snapshotId,
            UUID solicitudId,
            long version,
            long totalRegistros,
            String checksum,
            String archivoNombre) {
        int actualizados = jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_snapshot_manifiesto
                SET estado = 'APLICADO', finalizado_en = CURRENT_TIMESTAMP, total_registros = ?,
                    checksum_sha256 = ?, archivo_nombre = ?, error = NULL
                WHERE snapshot_id = ? AND solicitud_id IS NOT DISTINCT FROM ? AND version = ?
                """,
                totalRegistros,
                checksum,
                archivoNombre,
                snapshotId,
                solicitudId,
                version);
        if (actualizados != 1) {
            throw new IllegalStateException("No se pudo completar el manifiesto del snapshot");
        }
        registrar(snapshotId, solicitudId, "SNAPSHOT_APLICADO", version, null,
                totalRegistros + " empleados; SHA-256 " + checksum);
    }

    public void registrarSolicitud(UUID solicitudId, String evento, String detalle) {
        registrar(null, solicitudId, evento, null, null, detalle);
    }

    public void registrarCambioIncremental(String evento, long version, UUID idEmpleado) {
        registrar(null, null, evento, version, idEmpleado, null);
    }

    public void registrarError(UUID snapshotId, UUID solicitudId, Long version, String detalle) {
        String acotado = acotar(detalle);
        if (snapshotId != null) {
            jdbcTemplate.update(
                    """
                    UPDATE integracion.rrhh_snapshot_manifiesto
                    SET estado = 'ERROR', finalizado_en = CURRENT_TIMESTAMP, error = ?
                    WHERE snapshot_id = ? AND estado = 'RECIBIENDO'
                    """,
                    acotado,
                    snapshotId);
        }
        registrar(snapshotId, solicitudId, "ERROR", version, null, acotado);
    }

    public List<RrhhSnapshotManifiestoDTO> listarManifiestos(int desde, int limite) {
        return jdbcTemplate.query(
                """
                SELECT snapshot_id, solicitud_id, version, estado, iniciado_en, finalizado_en,
                       total_registros, checksum_sha256, archivo_nombre, error
                FROM integracion.rrhh_snapshot_manifiesto
                ORDER BY iniciado_en DESC, snapshot_id DESC
                LIMIT ?
                OFFSET ?
                """,
                (rs, rowNum) -> new RrhhSnapshotManifiestoDTO(
                        rs.getObject("snapshot_id", UUID.class),
                        rs.getObject("solicitud_id", UUID.class),
                        rs.getLong("version"),
                        rs.getString("estado"),
                        instant(rs.getTimestamp("iniciado_en")),
                        instant(rs.getTimestamp("finalizado_en")),
                        rs.getLong("total_registros"),
                        rs.getString("checksum_sha256"),
                        rs.getString("archivo_nombre"),
                        rs.getString("error")),
                limite,
                desde);
    }

    public Optional<RrhhSnapshotManifiestoDTO> manifiesto(UUID snapshotId) {
        List<RrhhSnapshotManifiestoDTO> encontrados = jdbcTemplate.query(
                """
                SELECT snapshot_id, solicitud_id, version, estado, iniciado_en, finalizado_en,
                       total_registros, checksum_sha256, archivo_nombre, error
                FROM integracion.rrhh_snapshot_manifiesto
                WHERE snapshot_id = ?
                """,
                (rs, rowNum) -> new RrhhSnapshotManifiestoDTO(
                        rs.getObject("snapshot_id", UUID.class),
                        rs.getObject("solicitud_id", UUID.class),
                        rs.getLong("version"),
                        rs.getString("estado"),
                        instant(rs.getTimestamp("iniciado_en")),
                        instant(rs.getTimestamp("finalizado_en")),
                        rs.getLong("total_registros"),
                        rs.getString("checksum_sha256"),
                        rs.getString("archivo_nombre"),
                        rs.getString("error")),
                snapshotId);
        return encontrados.stream().findFirst();
    }

    public List<RrhhSyncBitacoraDTO> bitacoraReciente(int desde, int limite) {
        return jdbcTemplate.query(
                """
                SELECT id, snapshot_id, solicitud_id, evento, version, id_empleado, detalle, ocurrido_en
                FROM integracion.rrhh_sync_bitacora
                ORDER BY ocurrido_en DESC, id DESC
                LIMIT ?
                OFFSET ?
                """,
                this::mapearBitacora,
                limite,
                desde);
    }

    public List<RrhhSyncBitacoraDTO> bitacoraSnapshot(
            UUID snapshotId,
            UUID solicitudId,
            int limite) {
        if (solicitudId == null) {
            return jdbcTemplate.query(
                    """
                    SELECT id, snapshot_id, solicitud_id, evento, version, id_empleado, detalle, ocurrido_en
                    FROM integracion.rrhh_sync_bitacora
                    WHERE snapshot_id = ?
                    ORDER BY ocurrido_en, id
                    LIMIT ?
                    """,
                    this::mapearBitacora,
                    snapshotId,
                    limite);
        }
        return jdbcTemplate.query(
                """
                SELECT id, snapshot_id, solicitud_id, evento, version, id_empleado, detalle, ocurrido_en
                FROM integracion.rrhh_sync_bitacora
                WHERE snapshot_id = ? OR solicitud_id = ?
                ORDER BY ocurrido_en, id
                LIMIT ?
                """,
                this::mapearBitacora,
                snapshotId,
                solicitudId,
                limite);
    }

    public List<ArchivoSnapshot> archivosExpirados(int retencionDias) {
        return jdbcTemplate.query(
                """
                SELECT snapshot_id, archivo_nombre
                FROM integracion.rrhh_snapshot_manifiesto
                WHERE iniciado_en < CURRENT_TIMESTAMP - (? * INTERVAL '1 day')
                ORDER BY iniciado_en
                """,
                (rs, rowNum) -> new ArchivoSnapshot(
                        rs.getObject("snapshot_id", UUID.class),
                        rs.getString("archivo_nombre")),
                retencionDias);
    }

    public void eliminarManifiesto(UUID snapshotId) {
        jdbcTemplate.update(
                "DELETE FROM integracion.rrhh_sync_bitacora WHERE snapshot_id = ?",
                snapshotId);
        jdbcTemplate.update(
                "DELETE FROM integracion.rrhh_snapshot_manifiesto WHERE snapshot_id = ?",
                snapshotId);
    }

    public void eliminarBitacoraAntigua(int retencionDias) {
        jdbcTemplate.update(
                """
                DELETE FROM integracion.rrhh_sync_bitacora
                WHERE ocurrido_en < CURRENT_TIMESTAMP - (? * INTERVAL '1 day')
                """,
                retencionDias);
    }

    private void registrar(
            UUID snapshotId,
            UUID solicitudId,
            String evento,
            Long version,
            UUID idEmpleado,
            String detalle) {
        jdbcTemplate.update(
                """
                INSERT INTO integracion.rrhh_sync_bitacora
                    (snapshot_id, solicitud_id, evento, version, id_empleado, detalle)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                snapshotId,
                solicitudId,
                evento,
                version,
                idEmpleado,
                detalle == null ? null : acotar(detalle));
    }

    private RrhhSyncBitacoraDTO mapearBitacora(java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {
        return new RrhhSyncBitacoraDTO(
                rs.getLong("id"),
                rs.getObject("snapshot_id", UUID.class),
                rs.getObject("solicitud_id", UUID.class),
                rs.getString("evento"),
                rs.getObject("version", Long.class),
                rs.getObject("id_empleado", UUID.class),
                rs.getString("detalle"),
                instant(rs.getTimestamp("ocurrido_en")));
    }

    private Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    private String acotar(String texto) {
        return texto == null ? "Error no especificado" : texto.substring(0, Math.min(1000, texto.length()));
    }

    public record ArchivoSnapshot(UUID snapshotId, String archivoNombre) {}
}
