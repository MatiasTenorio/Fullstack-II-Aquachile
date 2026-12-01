import { Link, Outlet } from 'react-router-dom';
import logo from '../../assets/aquachile-logo.png';
import './Portal.css';

// Marco del portal público: logo y acceso para el equipo interno.
function PortalLayout() {
  return (
    <div className="portal">
      <header className="portal-cabecera">
        <Link to="/empleos" aria-label="Ofertas laborales de AquaChile">
          <img src={logo} alt="AquaChile" />
        </Link>
        <Link to="/login" className="btn btn-sm btn-outline-secondary">
          <i className="bi bi-person-lock" aria-hidden="true"></i> Acceso interno
        </Link>
      </header>
      <Outlet />
    </div>
  );
}

export default PortalLayout;
