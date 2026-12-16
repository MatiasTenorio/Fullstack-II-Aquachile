import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import MainLayout from './layouts/MainLayout';
import FormularioSolicitud from './pages/FormularioSolicitud';
import HistorialSolicitudes from './pages/HistorialSolicitudes';
import DetalleSolicitud from './pages/DetalleSolicitud';
import Candidatos from './pages/Candidatos';
import Usuarios from './pages/Usuarios';
import CorreosEnviados from './pages/CorreosEnviados';
import Gestion from './pages/Gestion';
import Tablero from './pages/Tablero';
import AccesoCorporativo from './pages/AccesoCorporativo';
import HistorialAcciones from './pages/HistorialAcciones';
import Dashboard from './pages/Dashboard';
import Calendario from './pages/Calendario';
import Login from './pages/Login';
import RestablecerPassword from './pages/RestablecerPassword';
import PortalLayout from './pages/portal/PortalLayout';
import PortalOfertas from './pages/portal/PortalOfertas';
import DetalleOferta from './pages/portal/DetalleOferta';
import PostularOferta from './pages/portal/PostularOferta';
import OfertasAdmin from './pages/ofertas/OfertasAdmin';
import OfertaForm from './pages/ofertas/OfertaForm';
import Postulaciones from './pages/postulaciones/Postulaciones';
import DetallePostulacion from './pages/postulaciones/DetallePostulacion';
import { ROLES, rutaInicio } from './data/catalogos';

// Página de entrada: con sesión, el dashboard; sin sesión, el portal público de empleos.
function Inicio() {
  const { usuarioActual } = useAuth();
  return <Navigate to={usuarioActual ? rutaInicio(usuarioActual.rol) : '/empleos'} replace />;
}

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<Inicio />} />
          <Route path="/login" element={<Login />} />
          <Route path="/acceso-corporativo" element={<AccesoCorporativo />} />
          <Route path="/restablecer-password" element={<RestablecerPassword />} />

          {/* Portal público de empleos: no requiere sesión */}
          <Route element={<PortalLayout />}>
            <Route path="/empleos" element={<PortalOfertas />} />
            <Route path="/empleos/:id" element={<DetalleOferta />} />
            <Route path="/empleos/:id/postular" element={<PostularOferta />} />
          </Route>

          {/* Todo lo demás exige sesión; cada grupo indica qué roles pueden entrar */}
          <Route
            element={
              <ProtectedRoute>
                <MainLayout />
              </ProtectedRoute>
            }
          >
            {/* El dashboard es la página de inicio de los tres roles */}
            <Route path="/dashboard" element={<Dashboard />} />

            <Route element={<ProtectedRoute roles={[ROLES.ANALISTA, ROLES.EVALUADOR]} />}>
              <Route path="/calendario" element={<Calendario />} />
            </Route>

            {/* La jefatura consulta solicitudes, tablero y gestión, pero no modifica nada */}
            <Route element={<ProtectedRoute roles={[ROLES.ANALISTA, ROLES.EVALUADOR, ROLES.JEFATURA]} />}>
              <Route path="/solicitudes" element={<HistorialSolicitudes />} />
              <Route path="/solicitudes/:id" element={<DetalleSolicitud />} />
              <Route path="/tablero" element={<Tablero />} />
            </Route>

            <Route element={<ProtectedRoute roles={[ROLES.ANALISTA, ROLES.JEFATURA]} />}>
              <Route path="/gestion" element={<Gestion />} />
            </Route>

            <Route element={<ProtectedRoute roles={[ROLES.ANALISTA]} />}>
              <Route path="/solicitudes/nueva" element={<FormularioSolicitud />} />
              <Route path="/candidatos" element={<Candidatos />} />
              <Route path="/postulaciones" element={<Postulaciones />} />
              <Route path="/postulaciones/:id" element={<DetallePostulacion />} />
            </Route>

            <Route element={<ProtectedRoute roles={[ROLES.ANALISTA, ROLES.ADMIN]} />}>
              <Route path="/ofertas" element={<OfertasAdmin />} />
              <Route path="/ofertas/nueva" element={<OfertaForm />} />
              <Route path="/ofertas/:id/editar" element={<OfertaForm />} />
            </Route>

            <Route element={<ProtectedRoute roles={[ROLES.ADMIN]} />}>
              <Route path="/usuarios" element={<Usuarios />} />
              <Route path="/acciones" element={<HistorialAcciones />} />
              <Route path="/correos" element={<CorreosEnviados />} />
              <Route path="/acciones/:usuarioId" element={<HistorialAcciones />} />
            </Route>
          </Route>

          <Route path="*" element={<Inicio />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
