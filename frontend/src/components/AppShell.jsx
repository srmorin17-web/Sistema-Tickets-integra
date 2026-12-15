import { useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { ChevronDown, KeyRound, LogOut, Menu, X } from 'lucide-react';
import { obtenerMisAreas } from '../api/areaApi';
import { useAuth } from '../context/AuthContext';
import { CatalogosProvider } from '../context/CatalogosContext';
import { menuPara } from '../lib/roles';
import { Avatar } from './ui';

function Sidebar({ items, onNavigate }) {
  return (
    <div className="flex h-full flex-col bg-[#35B2F5]">
      <div className="flex flex-col items-center px-4 pb-5 pt-4">
        <img
          src="/C%C3%81LMA%20Logo.png"
          alt="Logo Fundación CALMA"
          className="w-30 object-contain"
        />
        <p className="mt-1 text-[8px] font-medium uppercase tracking-wider text-white/90">Mesa de Ayuda</p>
      </div>
      <nav className="flex-1 space-y-1 px-3 py-2" aria-label="Navegación principal">
        {items.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            onClick={onNavigate}
            className={({ isActive }) =>
              `flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium text-white transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-white ${
                isActive ? 'bg-white/20' : 'hover:bg-white/10'
              }`
            }
          >
            <Icon size={18} />
            {label}
          </NavLink>
        ))}
      </nav>
    </div>
  );
}

export default function AppShell() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  const [esRepresentante, setEsRepresentante] = useState(false);
  const items = menuPara(user, esRepresentante);

  // Quien es representante de un área ve "Escalados a mi área" (si la consulta falla, simplemente no aparece)
  useEffect(() => {
    let activo = true;
    obtenerMisAreas()
      .then((areas) => activo && setEsRepresentante(areas.length > 0))
      .catch(() => {});
    return () => {
      activo = false;
    };
  }, []);

  // Cierra el menú de usuario con clic externo o Escape
  useEffect(() => {
    if (!menuOpen) return undefined;
    const onClick = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) setMenuOpen(false);
    };
    const onKey = (e) => e.key === 'Escape' && setMenuOpen(false);
    document.addEventListener('mousedown', onClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onClick);
      document.removeEventListener('keydown', onKey);
    };
  }, [menuOpen]);

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="flex h-screen overflow-hidden bg-slate-50">
      <aside className="hidden w-60 shrink-0 border-r border-white/20 bg-[#35B2F5] lg:block">
        <Sidebar items={items} />
      </aside>

      {mobileOpen && (
        <>
          <div className="fixed inset-0 z-40 bg-slate-900/40 lg:hidden" onClick={() => setMobileOpen(false)} />
          <aside className="fixed left-0 top-0 z-50 h-full w-64 border-r border-white/20 bg-[#35B2F5] lg:hidden">
            <button
              type="button"
              aria-label="Cerrar menú"
              onClick={() => setMobileOpen(false)}
              className="absolute right-3 top-4 rounded-lg p-1.5 text-white hover:bg-white/10"
            >
              <X size={18} />
            </button>
            <Sidebar items={items} onNavigate={() => setMobileOpen(false)} />
          </aside>
        </>
      )}

      <div className="flex flex-1 flex-col overflow-hidden">
        <header className="flex h-16 shrink-0 items-center justify-between border-b border-[#249fe2] bg-[#35B2F5] px-4 text-white lg:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              className="rounded-lg p-1 hover:bg-white/10 lg:hidden"
              aria-label="Abrir menú"
              onClick={() => setMobileOpen(true)}
            >
              <Menu size={22} />
            </button>
            <div>
              <p className="text-sm font-semibold">{user.rol}</p>
              <p className="text-xs text-white/85">Sistema de gestión de tickets</p>
            </div>
          </div>

          <div className="relative" ref={menuRef}>
            <button
              type="button"
              aria-haspopup="menu"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((v) => !v)}
              className="flex items-center gap-2 rounded-lg p-1.5 pr-2 hover:bg-white/10 focus-visible:outline focus-visible:outline-2 focus-visible:outline-white"
            >
              <Avatar initials={user.iniciales} />
              <div className="hidden text-left sm:block">
                <p className="text-sm font-medium">{user.nombre}</p>
                <p className="text-xs text-white/85">{user.rol}</p>
              </div>
              <ChevronDown size={16} className="text-white/85" />
            </button>
            {menuOpen && (
              <div
                role="menu"
                className="absolute right-0 top-full z-20 mt-1 w-52 overflow-hidden rounded-xl border border-slate-200 bg-white py-1 text-slate-700 shadow-xl"
              >
                <div className="border-b border-slate-100 px-3 py-2 sm:hidden">
                  <p className="truncate text-sm font-medium text-slate-900">{user.nombre}</p>
                  <p className="text-xs text-slate-500">{user.rol}</p>
                </div>
                <button
                  type="button"
                  role="menuitem"
                  onClick={() => navigate('/cambiar-contrasena')}
                  className="flex w-full items-center gap-2 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
                >
                  <KeyRound size={15} /> Cambiar contraseña
                </button>
                <button
                  type="button"
                  role="menuitem"
                  onClick={handleLogout}
                  className="flex w-full items-center gap-2 px-3 py-2 text-sm text-rose-600 hover:bg-rose-50"
                >
                  <LogOut size={15} /> Cerrar sesión
                </button>
              </div>
            )}
          </div>
        </header>

        <main className="flex-1 overflow-y-auto">
          <div className="mx-auto max-w-7xl px-4 py-6 lg:px-8">
            <CatalogosProvider>
              <Outlet />
            </CatalogosProvider>
          </div>
        </main>
      </div>
    </div>
  );
}
