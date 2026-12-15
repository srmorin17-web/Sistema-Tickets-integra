CREATE TABLE integracion.rrhh_snapshot_manifiesto (
    snapshot_id UUID PRIMARY KEY,
    solicitud_id UUID,
    version BIGINT NOT NULL,
    estado VARCHAR(20) NOT NULL CHECK (estado IN ('RECIBIENDO', 'APLICADO', 'ERROR')),
    iniciado_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalizado_en TIMESTAMPTZ,
    total_registros BIGINT NOT NULL DEFAULT 0,
    checksum_sha256 CHAR(64),
    archivo_nombre VARCHAR(255),
    error VARCHAR(1000)
);

CREATE INDEX idx_rrhh_snapshot_manifiesto_fecha
    ON integracion.rrhh_snapshot_manifiesto (iniciado_en DESC);

CREATE TABLE integracion.rrhh_sync_bitacora (
    id BIGSERIAL PRIMARY KEY,
    snapshot_id UUID,
    solicitud_id UUID,
    evento VARCHAR(64) NOT NULL,
    version BIGINT,
    id_empleado UUID,
    detalle VARCHAR(1000),
    ocurrido_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_rrhh_sync_bitacora_fecha
    ON integracion.rrhh_sync_bitacora (ocurrido_en DESC);

CREATE INDEX idx_rrhh_sync_bitacora_snapshot
    ON integracion.rrhh_sync_bitacora (snapshot_id, ocurrido_en DESC);

CREATE INDEX idx_rrhh_sync_bitacora_solicitud
    ON integracion.rrhh_sync_bitacora (solicitud_id, ocurrido_en DESC);
