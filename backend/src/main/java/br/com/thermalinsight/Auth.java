package br.com.thermalinsight;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

record Session(AppUser user, Instant expires) {
}

/** RF-01: autenticacao com token de sessao e perfis (RBAC). */
@Service
class AuthService {
    private final UserRepo users;
    private final BCryptPasswordEncoder enc = new BCryptPasswordEncoder();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    AuthService(UserRepo users) {
        this.users = users;
    }

    String login(String email, String password) {
        if (email == null || password == null) return null;
        return users.findByEmail(email.trim().toLowerCase())
                .filter(u -> enc.matches(password, u.passwordHash))
                .map(u -> {
                    String token = UUID.randomUUID().toString();
                    sessions.put(token, new Session(u, Instant.now().plusSeconds(8 * 3600)));
                    return token;
                }).orElse(null);
    }

    Session get(String token) {
        if (token == null) return null;
        Session s = sessions.get(token);
        if (s == null) return null;
        if (s.expires().isBefore(Instant.now())) {
            sessions.remove(token);
            return null;
        }
        return s;
    }

    void logout(String token) {
        if (token != null) sessions.remove(token);
    }
}

/** Exige autenticacao em /api/** e aplica as regras por perfil. */
class AuthInterceptor implements HandlerInterceptor {
    private final AuthService auth;

    AuthInterceptor(AuthService auth) {
        this.auth = auth;
    }

    static String tokenOf(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) return h.substring(7);
        return req.getParameter("token"); // usado nos downloads de relatorio
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        if ("OPTIONS".equals(req.getMethod())) return true;
        String path = req.getRequestURI();
        if (path.equals("/api/auth/login") || path.equals("/api/health")) return true;
        Session s = auth.get(tokenOf(req));
        if (s == null) return deny(res, 401, "Não autenticado");
        String role = s.user().role;
        boolean money = role.equals("ADMIN") || role.equals("DIRETOR");
        if ((path.startsWith("/api/financial")) && !money) return deny(res, 403, "Sem permissão");
        if (path.startsWith("/api/admin") && !role.equals("ADMIN")) return deny(res, 403, "Apenas administradores");
        if (path.startsWith("/api/tariffs") && !req.getMethod().equals("GET") && !role.equals("ADMIN"))
            return deny(res, 403, "Apenas administradores");
        req.setAttribute("user", s.user());
        return true;
    }

    private boolean deny(HttpServletResponse res, int code, String msg) throws Exception {
        res.setStatus(code);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"error\":\"" + msg + "\"}");
        return false;
    }
}

@Configuration
class WebConfig implements WebMvcConfigurer {
    private final AuthService auth;

    WebConfig(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor(auth)).addPathPatterns("/api/**");
    }
}
