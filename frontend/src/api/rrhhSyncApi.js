import axiosClient from './axiosClient';

export const obtenerEstadoSincronizacionRrhh = () =>
  axiosClient.get('/admin/rrhh-sync').then((r) => r.data);

export const solicitarSincronizacionRrhh = () =>
  axiosClient.post('/admin/rrhh-sync').then((r) => r.data);

export const listarManifiestosRrhh = (limite = 10, desde = 0) =>
  axiosClient.get('/admin/rrhh-sync/snapshots', { params: { limite, desde } }).then((r) => r.data);

export const obtenerBitacoraRrhh = (limite = 50, desde = 0) =>
  axiosClient.get('/admin/rrhh-sync/bitacora', { params: { limite, desde } }).then((r) => r.data);

export const obtenerBitacoraSnapshotRrhh = (snapshotId, limite = 100) =>
  axiosClient
    .get(`/admin/rrhh-sync/snapshots/${snapshotId}/bitacora`, { params: { limite } })
    .then((r) => r.data);

export async function descargarArchivoSnapshotRrhh(snapshotId, nombreArchivo) {
  const { data } = await axiosClient.get(`/admin/rrhh-sync/snapshots/${snapshotId}/archivo`, {
    responseType: 'blob',
  });
  const url = URL.createObjectURL(data);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombreArchivo;
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  URL.revokeObjectURL(url);
}
