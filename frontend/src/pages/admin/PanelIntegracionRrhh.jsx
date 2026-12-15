import { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Download, FileText, RefreshCw } from 'lucide-react';
import {
  descargarArchivoSnapshotRrhh,
  listarManifiestosRrhh,
  obtenerBitacoraRrhh,
  obtenerBitacoraSnapshotRrhh,
  obtenerEstadoSincronizacionRrhh,
  solicitarSincronizacionRrhh,
} from '../../api/rrhhSyncApi';
import { mensajeDeError } from '../../api/ticketsApi';
import { Button, Card } from '../../components/ui';

const MANIFIESTOS_POR_PAGINA = 5;
const EVENTOS_POR_PAGINA = 30;

function AccionSincronizacion({ estado, consultadoEn, solicitando, onSolicitar }) {
  const [reloj, setReloj] = useState(0);

  useEffect(() => {
    const actualizar = () => setReloj(Date.now());
    const inicio = window.setTimeout(actualizar, 0);
    const temporizador = window.setInterval(actualizar, 1000);
    return () => {
      window.clearTimeout(inicio);
      window.clearInterval(temporizador);
    };
  }, []);

  const cooldown = estado
    ? Math.max(0, estado.cooldownManualSegundos - Math.floor((reloj - consultadoEn) / 1000))
    : 0;
  const solicitudActiva = ['PENDIENTE', 'ENVIADA'].includes(estado?.solicitudManualEstado);
  const tiempoCooldown = `${Math.floor(cooldown / 60)}:${String(cooldown % 60).padStart(2, '0')}`;

  return (
    <div className="flex flex-col items-start gap-2 sm:items-end">
      <Button
        variant="primary"
        size="sm"
        onClick={onSolicitar}
        disabled={!estado?.habilitada || solicitando || solicitudActiva || cooldown > 0}
      >
        <RefreshCw size={14} className={solicitando ? 'animate-spin' : ''} />
        {solicitando
          ? 'Solicitando...'
          : solicitudActiva
            ? 'Sincronización en curso'
            : cooldown > 0
              ? `Disponible en ${tiempoCooldown}`
              : 'Sincronizar ahora'}
      </Button>
      <p className="text-xs text-slate-500">
        Solicita un snapshot completo, aunque no haya cambios. Disponible cada 10 minutos.{' '}
        {estado?.solicitudManualEstado === 'COMPLETADA'
          ? 'La última solicitud se completó.'
          : solicitudActiva
            ? 'Esperando que Tickets aplique el snapshot de RR. HH.'
            : ''}
      </p>
    </div>
  );
}

function Panel({ titulo, nota, acciones, children }) {
  return (
    <Card className="p-5">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 className="text-sm font-semibold text-slate-900">{titulo}</h2>
          {nota && <p className="mt-0.5 text-xs text-slate-500">{nota}</p>}
        </div>
        {acciones}
      </div>
      <div className="mt-3">{children}</div>
    </Card>
  );
}

export default function PanelIntegracionRrhh() {
  const [estado, setEstado] = useState(null);
  const [estadoConsultadoEn, setEstadoConsultadoEn] = useState(0);
  const [errorEstado, setErrorEstado] = useState('');
  const [solicitando, setSolicitando] = useState(false);
  const [manifiestos, setManifiestos] = useState([]);
  const [bitacora, setBitacora] = useState([]);
  const [snapshotSeleccionado, setSnapshotSeleccionado] = useState(null);
  const [errorAuditoria, setErrorAuditoria] = useState('');
  const [recarga, setRecarga] = useState(0);
  const [actualizando, setActualizando] = useState(false);
  const [paginaManifiestos, setPaginaManifiestos] = useState(0);
  const [hayMasManifiestos, setHayMasManifiestos] = useState(false);
  const [paginaBitacora, setPaginaBitacora] = useState(0);
  const [hayMasBitacora, setHayMasBitacora] = useState(false);

  useEffect(() => {
    let activo = true;
    const cargarEstado = async () => {
      try {
        const respuesta = await obtenerEstadoSincronizacionRrhh();
        if (activo) {
          setEstado(respuesta);
          setEstadoConsultadoEn(Date.now());
          setErrorEstado('');
        }
      } catch {
        if (activo) setErrorEstado('No se pudo consultar el estado de RR. HH.');
      }
    };
    const cargarAuditoria = async () => {
      try {
        const eventosPromise = snapshotSeleccionado
          ? obtenerBitacoraSnapshotRrhh(snapshotSeleccionado.snapshotId)
          : obtenerBitacoraRrhh(
            EVENTOS_POR_PAGINA + 1,
            paginaBitacora * EVENTOS_POR_PAGINA
          );
        const [resultadosManifiestos, eventos] = await Promise.all([
          listarManifiestosRrhh(
            MANIFIESTOS_POR_PAGINA + 1,
            paginaManifiestos * MANIFIESTOS_POR_PAGINA
          ),
          eventosPromise,
        ]);
        if (activo) {
          setManifiestos(resultadosManifiestos.slice(0, MANIFIESTOS_POR_PAGINA));
          setHayMasManifiestos(resultadosManifiestos.length > MANIFIESTOS_POR_PAGINA);
          if (snapshotSeleccionado) {
            setBitacora(eventos);
            setHayMasBitacora(false);
          } else {
            setBitacora(eventos.slice(0, EVENTOS_POR_PAGINA));
            setHayMasBitacora(eventos.length > EVENTOS_POR_PAGINA);
          }
          setErrorAuditoria('');
        }
      } catch (e) {
        if (activo) setErrorAuditoria(mensajeDeError(e, 'No se pudo consultar la auditoría de sincronización.'));
      }
    };

    const cargarVista = async () => {
      await Promise.all([cargarEstado(), cargarAuditoria()]);
      if (activo) setActualizando(false);
    };

    cargarVista();
    const temporizadorEstado = window.setInterval(cargarEstado, 15_000);
    const temporizadorAuditoria = window.setInterval(cargarAuditoria, 30_000);
    return () => {
      activo = false;
      window.clearInterval(temporizadorEstado);
      window.clearInterval(temporizadorAuditoria);
    };
  }, [paginaBitacora, paginaManifiestos, recarga, snapshotSeleccionado]);

  const fecha = (valor) => (valor ? new Date(valor).toLocaleString() : 'Aún no disponible');

  const actualizarVista = () => {
    setActualizando(true);
    setRecarga((actual) => actual + 1);
  };

  const solicitarSnapshot = async () => {
    setSolicitando(true);
    setErrorEstado('');
    try {
      const respuesta = await solicitarSincronizacionRrhh();
      setEstado(respuesta);
      setEstadoConsultadoEn(Date.now());
      setPaginaManifiestos(0);
      setPaginaBitacora(0);
      setRecarga((actual) => actual + 1);
    } catch (e) {
      setErrorEstado(mensajeDeError(e, 'No se pudo solicitar la sincronización de RR. HH.'));
    } finally {
      setSolicitando(false);
    }
  };

  const verBitacoraSnapshot = (manifiesto) => {
    setSnapshotSeleccionado(manifiesto);
    setPaginaBitacora(0);
    setHayMasBitacora(false);
    setBitacora([]);
    setErrorAuditoria('');
  };

  const volverABitacoraReciente = () => {
    setSnapshotSeleccionado(null);
    setPaginaBitacora(0);
    setErrorAuditoria('');
  };

  const descargarSnapshot = async (manifiesto) => {
    setErrorAuditoria('');
    try {
      await descargarArchivoSnapshotRrhh(manifiesto.snapshotId, manifiesto.archivoNombre);
    } catch (e) {
      setErrorAuditoria(mensajeDeError(e, 'No se pudo descargar el archivo del snapshot.'));
    }
  };

  return (
    <div className="space-y-6">
      <Card className="flex flex-col gap-3 p-5 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-sm font-semibold text-slate-900">Integración con RR. HH.</h2>
          {errorEstado ? (
            <p role="alert" className="mt-1 text-sm text-rose-700">{errorEstado}</p>
          ) : estado ? (
            <>
              <p className="mt-1 text-sm text-slate-700">
                Estado:{' '}
                <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
                  estado.estado === 'CONECTADA'
                    ? 'bg-emerald-100 text-emerald-800'
                    : estado.estado === 'ERROR'
                      ? 'bg-rose-100 text-rose-800'
                      : 'bg-amber-100 text-amber-800'
                }`}>
                  {estado.estado}
                </span>
                {estado.habilitada
                  && ` · cambios por Kafka y snapshot cada ${estado.intervaloMinutos} min si hay versión nueva`}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Última conexión: {fecha(estado.ultimaConexion)}
                {' · '}Última sincronización: {fecha(estado.ultimaSincronizacion)}
              </p>
              {estado.ultimoError && (
                <p role="alert" className="mt-1 text-xs text-rose-700">{estado.ultimoError}</p>
              )}
            </>
          ) : (
            <p className="mt-1 text-sm text-slate-500">Consultando estado de conexión...</p>
          )}
        </div>
        <AccionSincronizacion
          estado={estado}
          consultadoEn={estadoConsultadoEn}
          solicitando={solicitando}
          onSolicitar={solicitarSnapshot}
        />
      </Card>

      <Panel
        titulo="Manifiestos y bitácora de sincronización"
        nota="Los snapshots completos generan manifiestos; los cambios incrementales aparecen en la bitácora reciente. Se conservan durante 90 días."
        acciones={(
          <Button
            variant="outline"
            size="sm"
            onClick={actualizarVista}
            disabled={actualizando}
          >
            <RefreshCw size={14} className={actualizando ? 'animate-spin' : ''} />
            {actualizando ? 'Actualizando...' : 'Actualizar vista'}
          </Button>
        )}
      >
        {errorAuditoria && (
          <p role="alert" className="mb-3 text-sm text-rose-700">{errorAuditoria}</p>
        )}
        <div className="space-y-2">
          {manifiestos.length === 0 ? (
            <p className="text-sm text-slate-500">
              {paginaManifiestos === 0 ? 'Aún no se ha aplicado un snapshot.' : 'No hay más manifiestos.'}
            </p>
          ) : manifiestos.map((manifiesto) => (
            <div
              key={manifiesto.snapshotId}
              className="flex flex-col gap-3 rounded-lg border border-slate-200 p-3 sm:flex-row sm:items-center sm:justify-between"
            >
              <div className="min-w-0">
                <p className="flex flex-wrap items-center gap-2 text-sm font-medium text-slate-800">
                  <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
                    manifiesto.estado === 'APLICADO'
                      ? 'bg-emerald-100 text-emerald-800'
                      : manifiesto.estado === 'ERROR'
                        ? 'bg-rose-100 text-rose-800'
                        : 'bg-amber-100 text-amber-800'
                  }`}>
                    {manifiesto.estado}
                  </span>
                  Versión {manifiesto.version} · {manifiesto.totalRegistros} empleados
                </p>
                <p className="mt-1 truncate text-xs text-slate-500" title={manifiesto.snapshotId}>
                  Snapshot {manifiesto.snapshotId} · {fecha(manifiesto.iniciadoEn)}
                </p>
                {manifiesto.checksumSha256 && (
                  <p className="mt-1 truncate font-mono text-xs text-slate-500" title={manifiesto.checksumSha256}>
                    SHA-256: {manifiesto.checksumSha256}
                  </p>
                )}
                {manifiesto.error && (
                  <p role="alert" className="mt-1 text-xs text-rose-700">{manifiesto.error}</p>
                )}
              </div>
              <div className="flex shrink-0 flex-wrap gap-2">
                <Button variant="outline" size="sm" onClick={() => verBitacoraSnapshot(manifiesto)}>
                  <FileText size={14} /> Bitácora
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={!manifiesto.archivoNombre}
                  onClick={() => descargarSnapshot(manifiesto)}
                >
                  <Download size={14} /> Descargar JSON
                </Button>
              </div>
            </div>
          ))}
        </div>
        {(manifiestos.length > 0 || paginaManifiestos > 0) && (
          <div className="mt-3 flex items-center justify-between gap-3">
            <p className="text-xs text-slate-500">
              Página {paginaManifiestos + 1} · {manifiestos.length} manifiestos
            </p>
            <div className="flex gap-2">
              <Button
                variant="outline"
                size="sm"
                disabled={paginaManifiestos === 0 || actualizando}
                onClick={() => {
                  setActualizando(true);
                  setPaginaManifiestos((pagina) => Math.max(0, pagina - 1));
                }}
              >
                <ChevronLeft size={14} /> Anterior
              </Button>
              <Button
                variant="outline"
                size="sm"
                disabled={!hayMasManifiestos || actualizando}
                onClick={() => {
                  setActualizando(true);
                  setPaginaManifiestos((pagina) => pagina + 1);
                }}
              >
                Siguiente <ChevronRight size={14} />
              </Button>
            </div>
          </div>
        )}
        <div className="mt-5 border-t border-slate-200 pt-4">
          <div className="mb-2 flex items-center justify-between gap-3">
            <h3 className="text-sm font-semibold text-slate-800">
              {snapshotSeleccionado
                ? `Bitácora del snapshot ${snapshotSeleccionado.snapshotId}`
                : 'Bitácora reciente'}
            </h3>
            {snapshotSeleccionado && (
              <Button variant="ghost" size="sm" onClick={volverABitacoraReciente}>
                Ver eventos recientes
              </Button>
            )}
          </div>
          {bitacora.length === 0 ? (
            <p className="text-sm text-slate-500">No hay eventos de auditoría para mostrar.</p>
          ) : (
            <ul className="max-h-64 space-y-2 overflow-y-auto">
              {bitacora.map((evento) => (
                <li key={evento.id} className="flex flex-col gap-0.5 border-l-2 border-slate-200 pl-3 text-xs">
                  <span className="font-medium text-slate-700">
                    {evento.evento} · {fecha(evento.ocurridoEn)}
                    {evento.version != null && ` · versión ${evento.version}`}
                  </span>
                  {evento.detalle && <span className="break-words text-slate-500">{evento.detalle}</span>}
                  {evento.idEmpleado && (
                    <span className="font-mono text-slate-400">Empleado {evento.idEmpleado}</span>
                  )}
                </li>
              ))}
            </ul>
          )}
          {!snapshotSeleccionado && (bitacora.length > 0 || paginaBitacora > 0) && (
            <div className="mt-3 flex items-center justify-between gap-3">
              <p className="text-xs text-slate-500">
                Página {paginaBitacora + 1} · {bitacora.length} eventos
              </p>
              <div className="flex gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={paginaBitacora === 0 || actualizando}
                  onClick={() => {
                    setActualizando(true);
                    setPaginaBitacora((pagina) => Math.max(0, pagina - 1));
                  }}
                >
                  <ChevronLeft size={14} /> Anterior
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={!hayMasBitacora || actualizando}
                  onClick={() => {
                    setActualizando(true);
                    setPaginaBitacora((pagina) => pagina + 1);
                  }}
                >
                  Siguiente <ChevronRight size={14} />
                </Button>
              </div>
            </div>
          )}
        </div>
      </Panel>
    </div>
  );
}
