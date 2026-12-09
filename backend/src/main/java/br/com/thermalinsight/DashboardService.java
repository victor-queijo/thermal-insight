package br.com.thermalinsight;

import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Filtros comuns (RF-06): periodo, data center, sala e equipamento. */
record Filter(String unit, String room, String server, LocalDateTime from, LocalDateTime to) {
    Filter shiftedBack() {
        Duration d = Duration.between(from, to);
        return new Filter(unit, room, server, from.minus(d), from);
    }
}

/** Consultas agregadas dos dashboards e dos relatorios (RF-02 a RF-05). */
@Service
class DashboardService {
    private final JdbcTemplate jdbc;
    private volatile Boolean mysql;

    DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private boolean isMysql() {
        Boolean cached = this.mysql;
        if (cached != null) return cached;
        boolean detected = false;
        DataSource ds = jdbc.getDataSource();
        if (ds != null) {
            try (Connection c = ds.getConnection()) {
                String product = c.getMetaData().getDatabaseProductName();
                detected = product != null && product.toLowerCase(Locale.ROOT).contains("mysql");
            } catch (Exception ignored) {
                detected = false;
            }
        }
        this.mysql = detected;
        return detected;
    }

    private String dateBucket(String col, boolean hourly) {
        if (isMysql()) {
            return "DATE_FORMAT(" + col + ",'" + (hourly ? "%Y-%m-%d %H:00" : "%Y-%m-%d") + "')";
        }
        return "FORMATDATETIME(" + col + ",'" + (hourly ? "yyyy-MM-dd HH:00" : "yyyy-MM-dd") + "')";
    }

    private static final String READ_FROM = " FROM readings rd JOIN racks r ON rd.rack_id=r.id"
            + " JOIN rooms rm ON r.room_id=rm.id JOIN units u ON rm.unit_id=u.id ";
    private static final String EVT_FROM = " FROM throttling_events e JOIN servers s ON e.server_id=s.id"
            + " JOIN racks r ON s.rack_id=r.id JOIN rooms rm ON r.room_id=rm.id JOIN units u ON rm.unit_id=u.id ";

    private String where(Filter f, String tsCol, boolean events, List<Object> a) {
        StringBuilder w = new StringBuilder(" WHERE " + tsCol + " >= ? AND " + tsCol + " < ?");
        a.add(Timestamp.valueOf(f.from()));
        a.add(Timestamp.valueOf(f.to()));
        if (f.unit() != null && !f.unit().isBlank()) {
            w.append(" AND u.code = ?");
            a.add(f.unit());
        }
        if (f.room() != null && !f.room().isBlank()) {
            w.append(" AND rm.name = ?");
            a.add(f.room());
        }
        if (f.server() != null && !f.server().isBlank()) {
            w.append(events ? " AND UPPER(s.code) LIKE ?" : " AND UPPER(r.code) LIKE ?");
            a.add("%" + f.server().toUpperCase() + "%");
        }
        return w.toString();
    }

    static double d(Object o) {
        return o == null ? 0 : ((Number) o).doubleValue();
    }

    static double r(double v, int n) {
        double m = Math.pow(10, n);
        return Math.round(v * m) / m;
    }

    // ---- Metadados (filtros) ----
    List<Map<String, Object>> meta() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> u : jdbc.queryForList("SELECT id, code, name, city, profile, pue, tariff, threshold_c FROM units ORDER BY code")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", u.get("CODE"));
            m.put("name", u.get("NAME"));
            m.put("city", u.get("CITY"));
            m.put("profile", u.get("PROFILE"));
            m.put("pue", u.get("PUE"));
            m.put("tariff", u.get("TARIFF"));
            m.put("thresholdC", u.get("THRESHOLD_C"));
            m.put("rooms", jdbc.queryForList("SELECT name FROM rooms WHERE unit_id=? ORDER BY name", String.class, u.get("ID")));
            out.add(m);
        }
        return out;
    }

    // ---- Resumo / KPIs ----
    private Map<String, Object> periodStats(Filter f) {
        List<Object> a = new ArrayList<>();
        Map<String, Object> rd = jdbc.queryForMap("SELECT AVG(rd.temp_c) avg_t, MAX(rd.temp_c) max_t, AVG(rd.humidity) hum" + READ_FROM + where(f, "rd.ts", false, a), a.toArray());
        a = new ArrayList<>();
        String w = where(f, "rd.ts", false, a);
        Object pw = jdbc.queryForObject("SELECT COALESCE(SUM(x),0) FROM (SELECT AVG(rd.power_kw) x" + READ_FROM + w + " GROUP BY rd.rack_id) sub", Object.class, a.toArray());
        a = new ArrayList<>();
        Map<String, Object> ev = jdbc.queryForMap("SELECT COUNT(*) n, COALESCE(SUM(e.duration_min),0) mins, COALESCE(SUM(e.extra_kwh),0) kwh,"
                + " COALESCE(SUM(e.extra_kwh*u.tariff),0) brl, COUNT(DISTINCT e.server_id) srv" + EVT_FROM + where(f, "e.start_ts", true, a), a.toArray());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("avgTemp", r(d(rd.get("AVG_T")), 1));
        m.put("maxTemp", r(d(rd.get("MAX_T")), 1));
        m.put("humidity", r(d(rd.get("HUM")), 1));
        m.put("powerKw", r(d(pw), 1));
        m.put("events", ((Number) ev.get("N")).longValue());
        m.put("throttlingMinutes", ((Number) ev.get("MINS")).longValue());
        m.put("serversAffected", ((Number) ev.get("SRV")).longValue());
        m.put("extraKwh", r(d(ev.get("KWH")), 1));
        m.put("lossBrl", r(d(ev.get("BRL")), 2));
        return m;
    }

    private static Object delta(double cur, double prev) {
        if (prev == 0) return null;
        return r((cur - prev) / prev * 100, 1);
    }

    Map<String, Object> summary(Filter f, boolean money) {
        Map<String, Object> cur = periodStats(f);
        Map<String, Object> prev = periodStats(f.shiftedBack());
        double pueBase;
        if (f.unit() != null && !f.unit().isBlank()) {
            pueBase = d(jdbc.queryForObject("SELECT pue FROM units WHERE code=?", Object.class, f.unit()));
        } else {
            pueBase = d(jdbc.queryForObject("SELECT AVG(pue) FROM units", Object.class));
        }
        double pue = r(pueBase + 0.01 * (d(cur.get("avgTemp")) - 25), 2);
        cur.put("pue", pue);
        Map<String, Object> deltas = new LinkedHashMap<>();
        deltas.put("avgTemp", r(d(cur.get("avgTemp")) - d(prev.get("avgTemp")), 1));
        deltas.put("events", delta(d(cur.get("events")), d(prev.get("events"))));
        deltas.put("extraKwh", delta(d(cur.get("extraKwh")), d(prev.get("extraKwh"))));
        deltas.put("lossBrl", delta(d(cur.get("lossBrl")), d(prev.get("lossBrl"))));
        deltas.put("powerKw", delta(d(cur.get("powerKw")), d(prev.get("powerKw"))));
        cur.put("deltas", deltas);
        if (!money) {
            cur.put("lossBrl", null);
            deltas.put("lossBrl", null);
        }
        return cur;
    }

    // ---- Linha do tempo ----
    List<Map<String, Object>> timeline(Filter f, boolean money) {
        boolean hourly = Duration.between(f.from(), f.to()).toHours() <= 48;
        String bucket = dateBucket("rd.ts", hourly);
        List<Object> a = new ArrayList<>();
        String w = where(f, "rd.ts", false, a);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT b, AVG(t) t, SUM(p) p FROM (SELECT " + bucket + " b, rd.rack_id, AVG(rd.temp_c) t, AVG(rd.power_kw) p"
                + READ_FROM + w + " GROUP BY " + bucket + ", rd.rack_id) sub GROUP BY b ORDER BY b", a.toArray());
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String b = (String) row.get("B");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", hourly ? b.substring(11, 16) : b.substring(8, 10) + "/" + b.substring(5, 7));
            m.put("avgTemp", r(d(row.get("T")), 1));
            m.put("powerKw", r(d(row.get("P")), 1));
            m.put("events", 0L);
            m.put("extraKwh", 0.0);
            m.put("lossBrl", money ? 0.0 : null);
            map.put(b, m);
        }
        a = new ArrayList<>();
        String ebucket = dateBucket("e.start_ts", hourly);
        String ew = where(f, "e.start_ts", true, a);
        for (Map<String, Object> row : jdbc.queryForList("SELECT " + ebucket + " b, COUNT(*) n, SUM(e.extra_kwh) k, SUM(e.extra_kwh*u.tariff) c" + EVT_FROM + ew + " GROUP BY " + ebucket, a.toArray())) {
            Map<String, Object> m = map.get((String) row.get("B"));
            if (m == null) continue;
            m.put("events", ((Number) row.get("N")).longValue());
            m.put("extraKwh", r(d(row.get("K")), 2));
            if (money) m.put("lossBrl", r(d(row.get("C")), 2));
        }
        return new ArrayList<>(map.values());
    }

    // ---- Distribuicao do kWh extra por unidade ----
    List<Map<String, Object>> byUnit(Filter f, boolean money) {
        List<Object> a = new ArrayList<>();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT u.code, u.name, u.tariff, COUNT(*) n, SUM(e.duration_min) mins, SUM(e.extra_kwh) kwh, SUM(e.extra_kwh*u.tariff) brl"
                + EVT_FROM + where(f, "e.start_ts", true, a) + " GROUP BY u.code, u.name, u.tariff ORDER BY u.code", a.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", row.get("CODE"));
            m.put("name", row.get("NAME"));
            m.put("tariff", row.get("TARIFF"));
            m.put("events", ((Number) row.get("N")).longValue());
            m.put("minutes", ((Number) row.get("MINS")).longValue());
            m.put("extraKwh", r(d(row.get("KWH")), 1));
            m.put("lossBrl", money ? r(d(row.get("BRL")), 2) : null);
            out.add(m);
        }
        return out;
    }

    // ---- Racks (RF-02) ----
    List<Map<String, Object>> racks(Filter f) {
        List<Object> a = new ArrayList<>();
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT r.id, r.code, u.code unit, rm.name room, r.capacity_kw cap, u.threshold_c thr, AVG(rd.temp_c) avg_t, MAX(rd.temp_c) max_t, AVG(rd.power_kw) pw,"
                + " (SELECT x.temp_c FROM readings x WHERE x.rack_id=r.id ORDER BY x.ts DESC LIMIT 1) latest"
                + READ_FROM + where(f, "rd.ts", false, a) + " GROUP BY r.id, r.code, u.code, rm.name, r.capacity_kw, u.threshold_c ORDER BY u.code, r.code", a.toArray());
        a = new ArrayList<>();
        Map<Long, Long> evCount = new HashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT r.id, COUNT(*) n" + EVT_FROM + where(f, "e.start_ts", true, a) + " GROUP BY r.id", a.toArray())) {
            evCount.put(((Number) row.get("ID")).longValue(), ((Number) row.get("N")).longValue());
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            double thr = d(row.get("THR"));
            double latest = d(row.get("LATEST"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rack", row.get("CODE"));
            m.put("unit", row.get("UNIT"));
            m.put("room", row.get("ROOM"));
            m.put("capacityKw", row.get("CAP"));
            m.put("thresholdC", thr);
            m.put("avgTemp", r(d(row.get("AVG_T")), 1));
            m.put("maxTemp", r(d(row.get("MAX_T")), 1));
            m.put("latestTemp", r(latest, 1));
            m.put("powerKw", r(d(row.get("PW")), 1));
            m.put("events", evCount.getOrDefault(((Number) row.get("ID")).longValue(), 0L));
            m.put("status", latest >= thr ? "critical" : latest >= thr - 2.5 ? "warning" : "normal");
            out.add(m);
        }
        return out;
    }

    // ---- Servidores com mais throttling ----
    List<Map<String, Object>> servers(Filter f, int limit, boolean money) {
        List<Object> a = new ArrayList<>();
        a.add(Timestamp.valueOf(LocalDateTime.now()));
        String w = where(f, "e.start_ts", true, a);
        a.add(limit);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT s.code, r.code rack, u.code unit, s.nominal_kw nk, COUNT(*) n, SUM(e.duration_min) mins, SUM(e.extra_kwh) kwh,"
                + " SUM(e.extra_kwh*u.tariff) brl, AVG(e.reduction_pct) red, MAX(e.peak_temp_c) peak, MAX(CASE WHEN e.end_ts > ? THEN 1 ELSE 0 END) active"
                + EVT_FROM + w + " GROUP BY s.code, r.code, u.code, s.nominal_kw ORDER BY mins DESC LIMIT ?", a.toArray())) {
            double red = d(row.get("RED"));
            boolean active = d(row.get("ACTIVE")) > 0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("server", row.get("CODE"));
            m.put("rack", row.get("RACK"));
            m.put("unit", row.get("UNIT"));
            m.put("nominalKw", row.get("NK"));
            m.put("events", ((Number) row.get("N")).longValue());
            m.put("minutes", ((Number) row.get("MINS")).longValue());
            m.put("extraKwh", r(d(row.get("KWH")), 2));
            m.put("lossBrl", money ? r(d(row.get("BRL")), 2) : null);
            m.put("avgReduction", r(red, 1));
            m.put("peakTemp", row.get("PEAK"));
            m.put("active", active);
            m.put("status", active ? "critical" : red >= 18 ? "warning" : "normal");
            out.add(m);
        }
        return out;
    }

    // ---- Eventos de throttling (RF-03) ----
    Map<String, Object> events(Filter f, int page, int size, boolean money) {
        List<Object> a = new ArrayList<>();
        String w = where(f, "e.start_ts", true, a);
        Map<String, Object> tot = jdbc.queryForMap("SELECT COUNT(*) n, COALESCE(SUM(e.duration_min),0) mins, COALESCE(SUM(e.extra_kwh),0) kwh, COALESCE(SUM(e.extra_kwh*u.tariff),0) brl" + EVT_FROM + w, a.toArray());
        a.add(size);
        a.add(page * size);
        List<Map<String, Object>> items = eventRows(EVT_FROM + w + " ORDER BY e.start_ts DESC LIMIT ? OFFSET ?", a, money);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", ((Number) tot.get("N")).longValue());
        out.put("minutes", ((Number) tot.get("MINS")).longValue());
        out.put("extraKwh", r(d(tot.get("KWH")), 1));
        out.put("lossBrl", money ? r(d(tot.get("BRL")), 2) : null);
        out.put("page", page);
        out.put("size", size);
        out.put("items", items);
        return out;
    }

    List<Map<String, Object>> allEvents(Filter f, int max, boolean money) {
        List<Object> a = new ArrayList<>();
        String w = where(f, "e.start_ts", true, a);
        a.add(max);
        return eventRows(EVT_FROM + w + " ORDER BY e.start_ts DESC LIMIT ?", a, money);
    }

    private List<Map<String, Object>> eventRows(String tail, List<Object> a, boolean money) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT e.id, s.code server, r.code rack, rm.name room, u.code unit, e.start_ts, e.end_ts, e.duration_min, e.reduction_pct,"
                + " e.peak_temp_c, e.power_kw, e.extra_kwh, u.tariff, e.extra_kwh*u.tariff brl" + tail, a.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", row.get("ID"));
            m.put("unit", row.get("UNIT"));
            m.put("room", row.get("ROOM"));
            m.put("rack", row.get("RACK"));
            m.put("server", row.get("SERVER"));
            m.put("start", String.valueOf(row.get("START_TS")).replace(' ', 'T'));
            m.put("end", String.valueOf(row.get("END_TS")).replace(' ', 'T'));
            m.put("durationMin", row.get("DURATION_MIN"));
            m.put("reductionPct", row.get("REDUCTION_PCT"));
            m.put("peakTemp", row.get("PEAK_TEMP_C"));
            m.put("powerKw", row.get("POWER_KW"));
            m.put("extraKwh", row.get("EXTRA_KWH"));
            m.put("lossBrl", money ? r(d(row.get("BRL")), 2) : null);
            out.add(m);
        }
        return out;
    }

    // ---- Financeiro (RF-04/RF-05) ----
    Map<String, Object> financial(Filter f) {
        List<Map<String, Object>> units = byUnit(f, true);
        List<Object> a = new ArrayList<>();
        List<Map<String, Object>> daily = new ArrayList<>();
        String dbucket = dateBucket("e.start_ts", false);
        for (Map<String, Object> row : jdbc.queryForList("SELECT " + dbucket + " d, COUNT(*) n, SUM(e.extra_kwh) k, SUM(e.extra_kwh*u.tariff) c" + EVT_FROM
                + where(f, "e.start_ts", true, a) + " GROUP BY " + dbucket + " ORDER BY d", a.toArray())) {
            String b = (String) row.get("D");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", b.substring(8, 10) + "/" + b.substring(5, 7));
            m.put("events", ((Number) row.get("N")).longValue());
            m.put("extraKwh", r(d(row.get("K")), 2));
            m.put("lossBrl", r(d(row.get("C")), 2));
            daily.add(m);
        }
        double totalBrl = units.stream().mapToDouble(u -> d(u.get("lossBrl"))).sum();
        double totalKwh = units.stream().mapToDouble(u -> d(u.get("extraKwh"))).sum();
        double days = Math.max(1, Duration.between(f.from(), f.to()).toMinutes() / 1440.0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalBrl", r(totalBrl, 2));
        out.put("totalKwh", r(totalKwh, 1));
        out.put("monthlyProjectionBrl", r(totalBrl / days * 30, 2));
        out.put("byUnit", units);
        out.put("daily", daily);
        return out;
    }

    // ---- Tarifas ----
    List<Map<String, Object>> tariffs() {
        return jdbc.query("SELECT code, name, tariff FROM units ORDER BY code", (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", rs.getString("code"));
            m.put("name", rs.getString("name"));
            m.put("tariff", rs.getDouble("tariff"));
            return m;
        });
    }

    boolean updateTariff(String code, double tariff) {
        return jdbc.update("UPDATE units SET tariff=? WHERE code=?", tariff, code) > 0;
    }
}
