package com.duoc.aquachile_backend.auth.entra;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.auth.dto.LoginRequest;
import com.duoc.aquachile_backend.auth.dto.LoginResponse;
import com.duoc.aquachile_backend.auth.service.AuthService;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * SIMULACION ACADEMICA del acceso corporativo con Microsoft Entra ID (no se conecta a Microsoft).
 * Reproduce los pasos del flujo OpenID Connect "authorization code":
 * 1) autorizar: el proveedor de identidad autentica a la persona (aqui, con la cuenta corporativa del
 *    sistema) y entrega un codigo de un solo uso que vence en 2 minutos;
 * 2) token: la aplicacion canjea el codigo por su propia sesion (JWT).
 * En una integracion real, el paso 1 lo hace la pagina de Microsoft y el backend valida el id_token
 * firmado por Entra ID (emisor, audiencia y dominio @aquachile.cl). Ver el informe tecnico.
 */
@Service
public class EntraSimuladoService {

    private static final String USO = "entra-simulado-codigo";
    private static final Duration VIGENCIA = Duration.ofMinutes(2);

    private final AuthService authService;
    private final UsuarioRepository usuarioRepository;
    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final boolean habilitado;
    /** Codigos ya canjeados (cada codigo sirve una sola vez). */
    private final Set<String> usados = ConcurrentHashMap.newKeySet();

    public EntraSimuladoService(AuthService authService, UsuarioRepository usuarioRepository, JwtEncoder jwtEncoder,
                                JwtDecoder jwtDecoder, @Value("${app.auth.entra-simulado:true}") boolean habilitado) {
        this.authService = authService;
        this.usuarioRepository = usuarioRepository;
        this.jwtEncoder = jwtEncoder;
        this.jwtDecoder = jwtDecoder;
        this.habilitado = habilitado;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> autorizar(LoginRequest request) {
        exigirHabilitado();
        Usuario usuario = authService.autenticar(request);
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("entra-id-simulado")
                .issuedAt(ahora)
                .expiresAt(ahora.plus(VIGENCIA))
                .id(UUID.randomUUID().toString())
                .subject(usuario.getEmail())
                .claim("uid", usuario.getId())
                .claim("uso", USO)
                .build();
        String codigo = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return Map.of("codigo", codigo, "expiraEnSegundos", VIGENCIA.toSeconds(), "proveedor", "Microsoft Entra ID (simulado)");
    }

    @Transactional
    public LoginResponse canjear(String codigo) {
        exigirHabilitado();
        try {
            Jwt jwt = jwtDecoder.decode(codigo);
            if (!USO.equals(jwt.getClaimAsString("uso")) || !usados.add(jwt.getId())) {
                throw invalido();
            }
            Number uid = jwt.getClaim("uid");
            Usuario usuario = usuarioRepository.findById(uid.longValue()).filter(Usuario::isActivo).orElseThrow(this::invalido);
            return authService.emitirSesion(usuario, "Inició sesión con Microsoft Entra ID (simulación)");
        } catch (JwtException e) {
            throw invalido();
        }
    }

    private ResponseStatusException invalido() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "El código de acceso no es válido o ya venció");
    }

    private void exigirHabilitado() {
        if (!habilitado) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El acceso corporativo simulado no está habilitado");
        }
    }
}
