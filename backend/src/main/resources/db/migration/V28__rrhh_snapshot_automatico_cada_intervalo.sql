ALTER TABLE integracion.rrhh_sync_estado
    ADD COLUMN ultima_solicitud_automatica TIMESTAMPTZ;

ALTER TABLE integracion.rrhh_sync_solicitud
    ADD COLUMN origen VARCHAR(20) NOT NULL DEFAULT 'MANUAL'
        CHECK (origen IN ('MANUAL', 'AUTOMATICA'));
