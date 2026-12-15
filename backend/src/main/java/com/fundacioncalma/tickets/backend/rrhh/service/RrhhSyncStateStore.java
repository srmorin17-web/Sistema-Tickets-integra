package com.fundacioncalma.tickets.backend.rrhh.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fundacioncalma.tickets.backend.rrhh.dto.EstadoSincronizacionRrhhDTO;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class RrhhSyncStateStore {

    private final JdbcTemplate jdbcTemplate;

    public SyncState obtener() {
        return jdbcTemplate.queryForObject(
                """
                SELECT cursor_version, snapshot_completo, snapshot_version, snapshot_id,
                       snapshot_solicitud_id
                FROM integracion.rrhh_sync_estado WHERE id = 1
                """,
                (rs, rowNum) -> new SyncState(
                        rs.getLong("cursor_version"),
                        rs.getBoolean("snapshot_completo"),
                        rs.getObject("snapshot_version", Long.class),
                        rs.getObject("snapshot_id", UUID.class),
                        rs.getObject("snapshot_solicitud_id", UUID.class)));
    }

    public void iniciarSnapshot(UUID snapshotId, long version, UUID solicitudId) {
        jdbcTemplate.update("DELETE FROM integracion.rrhh_snapshot_empleado");
        jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_estado
                SET snapshot_id = ?, snapshot_version = ?, snapshot_after_id = NULL,
                    snapshot_solicitud_id = ?, snapshot_completo = FALSE, estado = 'CONECTANDO',
                    ultima_intento = CURRENT_TIMESTAMP, ultimo_error = NULL
                WHERE id = 1
                """,
                snapshotId,
                version,
                solicitudId);
    }

    public void guardarEmpleadoSnapshot(UUID snapshotId, UUID idEmpleado, String payload) {
        int guardados = jdbcTemplate.update(
                """
                INSERT INTO integracion.rrhh_snapshot_empleado (snapshot_id, id_empleado, payload)
                SELECT ?, ?, CAST(? AS JSONB)
                WHERE EXISTS (
                    SELECT 1 FROM integracion.rrhh_sync_estado
                    WHERE id = 1 AND snapshot_id = ? AND NOT snapshot_completo
                )
                ON CONFLICT (snapshot_id, id_empleado)
                DO UPDATE SET payload = EXCLUDED.payload
                """,
                snapshotId,
                idEmpleado,
                payload,
                snapshotId);
        if (guardados != 1) {
            throw new IllegalStateException("El evento pertenece a un snapshot que no está activo");
        }
    }

    public List<String> empleadosSnapshot(UUID snapshotId) {
        return jdbcTemplate.query(
                """
                SELECT payload::text
                FROM integracion.rrhh_snapshot_empleado
                WHERE snapshot_id = ?
                ORDER BY id_empleado
                """,
                (rs, rowNum) -> rs.getString(1),
                snapshotId);
    }

    public int completarSnapshot(UUID snapshotId, long version, long aplicados) {
        int actualizados = jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_estado
                SET snapshot_completo = TRUE, cursor_version = ?, estado = 'CONECTADA',
                    ultima_conexion = CURRENT_TIMESTAMP, ultima_sincronizacion = CURRENT_TIMESTAMP,
                    ultimo_error = NULL, registros_aplicados = registros_aplicados + ?
                WHERE id = 1 AND snapshot_id = ? AND snapshot_version = ? AND NOT snapshot_completo
                """,
                version,
                aplicados,
                snapshotId,
                version);
        jdbcTemplate.update("DELETE FROM integracion.rrhh_snapshot_empleado WHERE snapshot_id = ?", snapshotId);
        return actualizados;
    }

    public String completarSolicitud(UUID solicitudId) {
        String origen = jdbcTemplate.queryForObject(
                """
                SELECT origen FROM integracion.rrhh_sync_solicitud
                WHERE solicitud_id = ?
                """,
                String.class,
                solicitudId);
        int actualizadas = jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_solicitud
                SET estado = 'COMPLETADA', actualizado_en = CURRENT_TIMESTAMP
                WHERE solicitud_id = ? AND estado IN ('PENDIENTE', 'ENVIADA')
                """,
                solicitudId);
        if (actualizadas != 1) {
            Boolean yaCompletada = jdbcTemplate.queryForObject(
                    """
                    SELECT EXISTS (
                        SELECT 1 FROM integracion.rrhh_sync_solicitud
                        WHERE solicitud_id = ? AND estado = 'COMPLETADA'
                    )
                    """,
                    Boolean.class,
                    solicitudId);
            if (!Boolean.TRUE.equals(yaCompletada)) {
                throw new IllegalStateException("No se pudo completar la solicitud de sincronización");
            }
        }
        return origen;
    }

    public UUID crearSolicitudManual() {
        List<Timestamp> reservadas = jdbcTemplate.query(
                """
                UPDATE integracion.rrhh_sync_estado
                SET ultima_sincronizacion_manual = CURRENT_TIMESTAMP
                WHERE id = 1
                  AND (ultima_sincronizacion_manual IS NULL
                       OR ultima_sincronizacion_manual <= CURRENT_TIMESTAMP - INTERVAL '10 minutes')
                  AND NOT EXISTS (
                      SELECT 1 FROM integracion.rrhh_sync_solicitud
                      WHERE origen = 'MANUAL' AND estado IN ('PENDIENTE', 'ENVIADA')
                  )
                RETURNING ultima_sincronizacion_manual
                """,
                (rs, rowNum) -> rs.getTimestamp(1));
        if (reservadas.isEmpty()) {
            throw new IllegalStateException("La sincronización manual está en cooldown o ya hay una solicitud activa");
        }
        UUID solicitudId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO integracion.rrhh_sync_solicitud (solicitud_id, estado, origen)
                VALUES (?, 'PENDIENTE', 'MANUAL')
                """,
                solicitudId);
        return solicitudId;
    }

    public UUID crearSolicitudAutomatica(long intervaloMs) {
        List<Integer> reservadas = jdbcTemplate.query(
                """
                UPDATE integracion.rrhh_sync_estado
                SET ultima_solicitud_automatica = CURRENT_TIMESTAMP
                WHERE id = 1
                  AND (ultima_solicitud_automatica IS NULL
                       OR ultima_solicitud_automatica <= CURRENT_TIMESTAMP - (? * INTERVAL '1 millisecond'))
                  AND NOT EXISTS (
                      SELECT 1 FROM integracion.rrhh_sync_solicitud
                      WHERE estado IN ('PENDIENTE', 'ENVIADA')
                  )
                  AND (
                      NOT snapshot_completo
                      OR snapshot_version IS NULL
                      OR cursor_version > snapshot_version
                  )
                RETURNING id
                """,
                (rs, rowNum) -> rs.getInt(1),
                intervaloMs);
        if (reservadas.isEmpty()) {
            return null;
        }
        UUID solicitudId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO integracion.rrhh_sync_solicitud (solicitud_id, estado, origen)
                VALUES (?, 'PENDIENTE', 'AUTOMATICA')
                """,
                solicitudId);
        return solicitudId;
    }

    public SolicitudPendiente siguienteSolicitudPendiente() {
        List<SolicitudPendiente> solicitudes = jdbcTemplate.query(
                """
                SELECT solicitud_id, origen
                FROM integracion.rrhh_sync_solicitud
                WHERE estado = 'PENDIENTE'
                ORDER BY solicitado_en
                LIMIT 1
                FOR UPDATE SKIP LOCKED
                """,
                (rs, rowNum) -> new SolicitudPendiente(
                        rs.getObject("solicitud_id", UUID.class),
                        rs.getString("origen")));
        return solicitudes.isEmpty() ? null : solicitudes.get(0);
    }

    public void marcarSolicitudEnviada(SolicitudPendiente solicitud) {
        int actualizadas = jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_solicitud
                SET estado = 'ENVIADA', actualizado_en = CURRENT_TIMESTAMP
                WHERE solicitud_id = ? AND estado = 'PENDIENTE' AND origen = ?
                """,
                solicitud.solicitudId(),
                solicitud.origen());
        if (actualizadas != 1) {
            throw new IllegalStateException("No se pudo marcar la solicitud de sincronización como enviada");
        }
    }

    public void guardarCursorCambio(long version) {
        SyncState state = obtener();
        int actualizados = jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_estado
                SET cursor_version = ?, estado = 'CONECTADA', ultima_conexion = CURRENT_TIMESTAMP,
                    ultima_sincronizacion = CURRENT_TIMESTAMP, ultimo_error = NULL,
                    registros_aplicados = registros_aplicados + 1
                WHERE id = 1 AND snapshot_completo AND cursor_version = ?
                """,
                version,
                state.cursorVersion());
        if (actualizados != 1) {
            throw new IllegalStateException("No se pudo avanzar el cursor de sincronización de RR. HH.");
        }
    }

    public void marcarError(String mensaje) {
        String acotado = mensaje == null ? "Error no especificado" : mensaje.substring(0, Math.min(mensaje.length(), 1000));
        jdbcTemplate.update(
                """
                UPDATE integracion.rrhh_sync_estado
                SET estado = 'ERROR', ultimo_error = ?
                WHERE id = 1
                """,
                acotado);
    }

    public EstadoSincronizacionRrhhDTO estado(boolean habilitada, long intervaloMinutos) {
        return jdbcTemplate.queryForObject(
                """
                SELECT sync_estado.estado, sync_estado.ultima_conexion, sync_estado.ultima_sincronizacion,
                       sync_estado.ultima_intento, sync_estado.ultimo_error, sync_estado.cursor_version,
                       sync_estado.registros_aplicados, sync_estado.ultima_sincronizacion_manual,
                       GREATEST(
                           0,
                           CEIL(EXTRACT(EPOCH FROM (
                               sync_estado.ultima_sincronizacion_manual
                                   + INTERVAL '10 minutes' - CURRENT_TIMESTAMP
                           )))
                       )::BIGINT AS cooldown_manual_segundos
                       , solicitud.solicitud_id AS solicitud_manual_id,
                       solicitud.estado AS solicitud_manual_estado
                FROM integracion.rrhh_sync_estado sync_estado
                LEFT JOIN LATERAL (
                    SELECT solicitud_id, estado
                    FROM integracion.rrhh_sync_solicitud
                    WHERE origen = 'MANUAL'
                    ORDER BY solicitado_en DESC
                    LIMIT 1
                ) solicitud ON TRUE
                WHERE sync_estado.id = 1
                """,
                (rs, rowNum) -> new EstadoSincronizacionRrhhDTO(
                        habilitada,
                        habilitada ? rs.getString("estado") : "DESHABILITADA",
                        instant(rs.getTimestamp("ultima_conexion")),
                        instant(rs.getTimestamp("ultima_sincronizacion")),
                        instant(rs.getTimestamp("ultima_intento")),
                        habilitada ? rs.getString("ultimo_error") : null,
                        rs.getLong("cursor_version"),
                        rs.getLong("registros_aplicados"),
                        intervaloMinutos,
                        instant(rs.getTimestamp("ultima_sincronizacion_manual")),
                        rs.getLong("cooldown_manual_segundos"),
                        rs.getObject("solicitud_manual_id", UUID.class),
                        rs.getString("solicitud_manual_estado")));
    }

    private Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    public record SyncState(
            long cursorVersion,
            boolean snapshotCompleto,
            Long snapshotVersion,
            UUID snapshotId,
            UUID solicitudId) {}

    public record SolicitudPendiente(UUID solicitudId, String origen) {}
}
