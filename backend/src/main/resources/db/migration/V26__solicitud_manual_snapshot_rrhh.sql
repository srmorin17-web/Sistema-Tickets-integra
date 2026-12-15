ALTER TABLE integracion.rrhh_sync_estado
    ADD COLUMN snapshot_solicitud_id UUID;

CREATE TABLE integracion.rrhh_sync_solicitud (
    solicitud_id UUID PRIMARY KEY,
    estado VARCHAR(20) NOT NULL CHECK (estado IN ('PENDIENTE', 'ENVIADA', 'COMPLETADA')),
    solicitado_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_rrhh_sync_solicitud_pendiente
    ON integracion.rrhh_sync_solicitud (solicitado_en)
    WHERE estado = 'PENDIENTE';
