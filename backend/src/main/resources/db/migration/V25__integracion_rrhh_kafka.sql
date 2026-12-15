CREATE TABLE integracion.rrhh_empleado_sync (
    id_empleado UUID PRIMARY KEY REFERENCES empleado.empleado(id) ON DELETE CASCADE
);

INSERT INTO integracion.rrhh_empleado_sync (id_empleado)
SELECT id FROM empleado.empleado
ON CONFLICT (id_empleado) DO NOTHING;

ALTER TABLE integracion.rrhh_sync_estado
    ADD COLUMN snapshot_id UUID;

CREATE TABLE integracion.rrhh_snapshot_empleado (
    snapshot_id UUID NOT NULL,
    id_empleado UUID NOT NULL,
    payload JSONB NOT NULL,
    PRIMARY KEY (snapshot_id, id_empleado)
);
