package br.com.thermalinsight;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class ApiController {
    private final AuthService auth;
    private final DashboardService dash;
    private final ReportService reports;
    private final DataSeeder seeder;

    ApiController(AuthService auth, DashboardService dash, ReportService reports, DataSeeder seeder) {
        this.auth = auth;
        this.dash = dash;
        this.reports = reports;
        this.seeder = seeder;
    }

    private static boolean money(HttpServletRequest req) {
        AppUser u = (AppUser) req.getAttribute("user");
        return u != null && (u.role.equals("ADMIN") || u.role.equals("DIRETOR"));
    }

    /** Periodo: "24h", "7d", "30d" ou datas from/to (yyyy-MM-dd). */
    private static Filter filter(String unit, String room, String server, String period, String from, String to) {
        LocalDateTime end;
        LocalDateTime start;
        if (from != null && !from.isBlank()) {
            start = LocalDate.parse(from).atStartOfDay();
            end = (to != null && !to.isBlank()) ? LocalDate.parse(to).plusDays(1).atStartOfDay() : LocalDateTime.now().plusMinutes(1);
        } else {
            end = LocalDateTime.now().plusMinutes(1);
            long hours = switch (period == null ? "24h" : period) {
                case "7d" -> 24 * 7;
                case "30d" -> 24 * 30;
                default -> 24;
            };
            start = end.minus(hours, ChronoUnit.HOURS);
        }
        return new Filter(unit, room, server, start, end);
    }

    @GetMapping("/health")
    Map<String, Object> health() {
        return Map.of("service", "Thermal Insight API", "status", "ok");
    }

    // ---- RF-01 ----
    @PostMapping("/auth/login")
    ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String token = auth.login(body.get("email"), body.get("password"));
        if (token == null) return ResponseEntity.status(401).body(Map.of("error", "Credenciais inválidas. Verifique e-mail e senha."));
        return ResponseEntity.ok(Map.of("token", token, "user", userMap(auth.get(token).user())));
    }

    @GetMapping("/auth/me")
    Map<String, Object> me(HttpServletRequest req) {
        return userMap((AppUser) req.getAttribute("user"));
    }

    @PostMapping("/auth/logout")
    Map<String, Object> logout(HttpServletRequest req) {
        auth.logout(AuthInterceptor.tokenOf(req));
        return Map.of("ok", true);
    }

    private static Map<String, Object> userMap(AppUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", u.name);
        m.put("email", u.email);
        m.put("role", u.role);
        m.put("roleLabel", u.roleLabel);
        m.put("canSeeFinancial", u.role.equals("ADMIN") || u.role.equals("DIRETOR"));
        m.put("isAdmin", u.role.equals("ADMIN"));
        return m;
    }

    @GetMapping("/meta")
    List<Map<String, Object>> meta() {
        return dash.meta();
    }

    // ---- RF-02 / dashboards ----
    @GetMapping("/dashboard/summary")
    Map<String, Object> summary(HttpServletRequest req, @RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                @RequestParam(required = false) String period) {
        return dash.summary(filter(unit, room, null, period, null, null), money(req));
    }

    @GetMapping("/dashboard/timeline")
    List<Map<String, Object>> timeline(HttpServletRequest req, @RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                       @RequestParam(required = false) String period) {
        return dash.timeline(filter(unit, room, null, period, null, null), money(req));
    }

    @GetMapping("/dashboard/by-unit")
    List<Map<String, Object>> byUnit(HttpServletRequest req, @RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                     @RequestParam(required = false) String period) {
        return dash.byUnit(filter(unit, room, null, period, null, null), money(req));
    }

    @GetMapping("/dashboard/racks")
    List<Map<String, Object>> racks(@RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                    @RequestParam(required = false) String period) {
        return dash.racks(filter(unit, room, null, period, null, null));
    }

    @GetMapping("/dashboard/servers")
    List<Map<String, Object>> servers(HttpServletRequest req, @RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                      @RequestParam(required = false) String period, @RequestParam(defaultValue = "6") int limit) {
        return dash.servers(filter(unit, room, null, period, null, null), Math.min(limit, 100), money(req));
    }

    // ---- RF-03 ----
    @GetMapping("/throttling")
    Map<String, Object> throttling(HttpServletRequest req, @RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                   @RequestParam(required = false) String server, @RequestParam(required = false) String period,
                                   @RequestParam(required = false) String from, @RequestParam(required = false) String to,
                                   @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size) {
        return dash.events(filter(unit, room, server, period, from, to), Math.max(0, page), Math.min(Math.max(1, size), 200), money(req));
    }

    // ---- RF-04 / RF-05 ----
    @GetMapping("/financial/summary")
    Map<String, Object> financial(@RequestParam(required = false) String unit, @RequestParam(required = false) String room,
                                  @RequestParam(required = false) String period, @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to) {
        return dash.financial(filter(unit, room, null, period, from, to));
    }

    @GetMapping("/tariffs")
    List<Map<String, Object>> tariffs() {
        return dash.tariffs();
    }

    @PutMapping("/tariffs/{code}")
    ResponseEntity<?> tariff(@PathVariable String code, @RequestBody Map<String, Object> body) {
        double v = Double.parseDouble(String.valueOf(body.get("tariff")).replace(',', '.'));
        if (v <= 0 || v > 10) return ResponseEntity.badRequest().body(Map.of("error", "Tarifa inválida (use R$/kWh entre 0 e 10)."));
        return dash.updateTariff(code, v) ? ResponseEntity.ok(Map.of("ok", true)) : ResponseEntity.notFound().build();
    }

    // ---- RF-06 ----
    @GetMapping("/reports/export")
    ResponseEntity<byte[]> export(HttpServletRequest req, @RequestParam(defaultValue = "xlsx") String format, @RequestParam(required = false) String unit,
                                  @RequestParam(required = false) String room, @RequestParam(required = false) String server,
                                  @RequestParam(required = false) String period, @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to) throws Exception {
        Filter f = filter(unit, room, server, period, from, to);
        boolean pdf = format.equalsIgnoreCase("pdf");
        byte[] data = pdf ? reports.pdf(f, money(req)) : reports.excel(f, money(req));
        String name = "thermal-insight-relatorio." + (pdf ? "pdf" : "xlsx");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(MediaType.parseMediaType(pdf ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    // ---- Administracao ----
    @PostMapping("/admin/simulator/reset")
    Map<String, Object> reset() {
        seeder.reset();
        return Map.of("ok", true);
    }
}
