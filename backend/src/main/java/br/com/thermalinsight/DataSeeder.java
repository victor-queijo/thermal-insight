package br.com.thermalinsight;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gerador de dados simulados (a equipe nao tem acesso a um data center real - ver Documento de Visao, secao 11).
 * Cria a estrutura (3 DCs, salas, racks, servidores, usuarios), gera 30 dias de historico e
 * continua gerando leituras a cada minuto enquanto a aplicacao estiver aberta (indicador LIVE).
 */
@Service
class DataSeeder implements ApplicationRunner {
    static final int HISTORY_DAYS = 30;

    private final UnitRepo units;
    private final RoomRepo rooms;
    private final RackRepo racks;
    private final ServerRepo servers;
    private final ReadingRepo readings;
    private final EventRepo events;
    private final UserRepo users;
    private final JdbcTemplate jdbc;

    private List<Rack> rackList = new ArrayList<>();
    private final Map<Long, List<ServerNode>> serversByRack = new HashMap<>();

    DataSeeder(UnitRepo units, RoomRepo rooms, RackRepo racks, ServerRepo servers, ReadingRepo readings,
               EventRepo events, UserRepo users, JdbcTemplate jdbc) {
        this.units = units;
        this.rooms = rooms;
        this.racks = racks;
        this.servers = servers;
        this.readings = readings;
        this.events = events;
        this.users = users;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedStructure();
        seedUsers();
        loadCache();
        backfill();
    }

    @Transactional
    void seedStructure() {
        if (units.count() > 0) return;
        // codigo, nome, cidade, perfil, PUE, tarifa R$/kWh, limiar C, servidores/rack, kW/servidor
        Object[][] defs = {
            {"DC1", "DC1 - São Paulo", "São Paulo", "Enterprise / Colocation (6-10 kW/rack)", 1.45, 0.78, 31.0, 6, 1.35},
            {"DC2", "DC2 - Barueri", "Barueri", "Cloud / SaaS (10-15 kW/rack)", 1.35, 0.74, 31.0, 6, 2.05},
            {"DC3", "DC3 - Campinas", "Campinas", "Alta densidade / IA (25+ kW/rack)", 1.55, 0.69, 31.0, 6, 4.6},
        };
        for (Object[] d : defs) {
            UnitDc u = new UnitDc();
            u.code = (String) d[0];
            u.name = (String) d[1];
            u.city = (String) d[2];
            u.profile = (String) d[3];
            u.pue = (double) d[4];
            u.tariff = (double) d[5];
            u.thresholdC = (double) d[6];
            u = units.save(u);
            int perRack = (int) d[7];
            double kw = (double) d[8];
            for (String roomName : new String[]{"Sala A", "Sala B"}) {
                Room room = new Room();
                room.name = roomName;
                room.unit = u;
                room = rooms.save(room);
                for (int i = 1; i <= 4; i++) {
                    Rack rack = new Rack();
                    rack.code = u.code + "-" + roomName.substring(5) + "-0" + i;
                    rack.capacityKw = Math.round(perRack * kw * 1.1 * 10) / 10.0;
                    rack.room = room;
                    rack = racks.save(rack);
                    for (int s = 1; s <= perRack; s++) {
                        ServerNode sv = new ServerNode();
                        sv.code = "SRV-" + rack.code.replace(u.code + "-", u.code + "-") + "-" + s;
                        sv.nominalKw = kw;
                        sv.rack = rack;
                        servers.save(sv);
                    }
                }
            }
        }
    }

    @Transactional
    void seedUsers() {
        if (users.count() > 0) return;
        BCryptPasswordEncoder enc = new BCryptPasswordEncoder();
        addUser(enc, "admin@datacenter.io", "dc2026", "Marcos Ferreira", "ADMIN", "Gerente de Data Center");
        addUser(enc, "diretor@datacenter.io", "diretor1", "Rodrigo Almeida", "DIRETOR", "Diretor de Operações");
        addUser(enc, "analyst@datacenter.io", "energy1", "Camila Rocha", "ANALISTA", "Analista de Infraestrutura");
    }

    private void addUser(BCryptPasswordEncoder enc, String email, String pwd, String name, String role, String label) {
        AppUser u = new AppUser();
        u.email = email;
        u.passwordHash = enc.encode(pwd);
        u.name = name;
        u.role = role;
        u.roleLabel = label;
        users.save(u);
    }

    @Transactional(readOnly = true)
    void loadCache() {
        rackList = racks.findAll();
        serversByRack.clear();
        for (ServerNode s : servers.findAll()) {
            serversByRack.computeIfAbsent(s.rack.id, k -> new ArrayList<>()).add(s);
        }
    }

    /** Gera leituras horarias de onde parou (ou dos ultimos 30 dias) ate a hora anterior. */
    void backfill() {
        LocalDateTime nowHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        LocalDateTime min = nowHour.minusDays(HISTORY_DAYS);
        Timestamp0 last = new Timestamp0(jdbc.queryForObject("SELECT MAX(ts) FROM readings", java.sql.Timestamp.class));
        LocalDateTime start = last.value == null ? min : last.value.truncatedTo(ChronoUnit.HOURS).plusHours(1);
        if (start.isBefore(min)) start = min;
        List<Reading> rb = new ArrayList<>();
        List<ThrottlingEvent> eb = new ArrayList<>();
        for (LocalDateTime h = start; h.isBefore(nowHour); h = h.plusHours(1)) {
            for (Rack r : rackList) {
                double hourFrac = h.getHour();
                Random rnd = new Random(r.id * 100003L + h.toEpochSecond(java.time.ZoneOffset.UTC) / 3600);
                Reading rd = reading(r, h, hourFrac, rnd);
                rb.add(rd);
                UnitDc u = r.room.unit;
                if (rd.tempC >= u.thresholdC) {
                    for (ServerNode s : serversByRack.getOrDefault(r.id, List.of())) {
                        if (rnd.nextDouble() < 0.6) {
                            int dur = 6 + rnd.nextInt(45);
                            eb.add(event(s, h.plusMinutes(rnd.nextInt(55)), dur, rd, u, rnd));
                        }
                    }
                }
            }
            if (rb.size() >= 2000) flush(rb, eb);
        }
        flush(rb, eb);
        System.out.println("[ThermalInsight] Historico simulado pronto (" + readings.count() + " leituras, "
                + events.count() + " eventos de throttling).");
    }

    private void flush(List<Reading> rb, List<ThrottlingEvent> eb) {
        readings.saveAll(rb);
        events.saveAll(eb);
        rb.clear();
        eb.clear();
    }

    private Reading reading(Rack r, LocalDateTime ts, double hourFrac, Random rnd) {
        UnitDc u = r.room.unit;
        double base = switch (u.code) {
            case "DC1" -> 23.5;
            case "DC2" -> 24.5;
            default -> 26.5;
        };
        double day = Math.sin((hourFrac - 9) / 24.0 * 2 * Math.PI);
        double rackOffset = ((r.id * 7) % 5) * 0.5 - 0.5;
        double t = base + 2.2 * day + rackOffset + rnd.nextGaussian() * 0.9;
        double spike = u.code.equals("DC3") ? 0.06 : 0.025;
        if (rnd.nextDouble() < spike) t += 4 + rnd.nextDouble() * 5;
        double sum = serversByRack.getOrDefault(r.id, List.of()).stream().mapToDouble(s -> s.nominalKw).sum();
        double load = 0.55 + 0.25 * day + (u.code.equals("DC3") ? 0.15 : 0) + rnd.nextGaussian() * 0.04;
        load = Math.max(0.3, Math.min(1.0, load));
        Reading rd = new Reading();
        rd.rack = r;
        rd.ts = ts;
        rd.tempC = round(t, 1);
        rd.humidity = round(Math.max(25, Math.min(70, 45 + rnd.nextGaussian() * 5)), 1);
        rd.powerKw = round(sum * load, 2);
        return rd;
    }

    private ThrottlingEvent event(ServerNode s, LocalDateTime start, int dur, Reading rd, UnitDc u, Random rnd) {
        double red = Math.min(45, 5 + (rd.tempC - u.thresholdC) * 5 + rnd.nextDouble() * 8);
        double r = red / 100.0;
        double p = rd.powerKw / Math.max(1, serversByRack.get(s.rack.id).size());
        ThrottlingEvent e = new ThrottlingEvent();
        e.server = s;
        e.startTs = start;
        e.endTs = start.plusMinutes(dur);
        e.durationMin = dur;
        e.reductionPct = round(red, 1);
        e.powerKw = round(p, 2);
        e.peakTempC = rd.tempC;
        e.extraKwh = round(p * (dur / 60.0) * (r / (1 - r)) * u.pue, 3);
        return e;
    }

    /** Indicador LIVE: uma nova leitura por rack a cada minuto. */
    @Scheduled(fixedRate = 60000, initialDelay = 60000)
    void tick() {
        if (rackList.isEmpty()) return;
        LocalDateTime now = LocalDateTime.now().withNano(0);
        double hf = now.getHour() + now.getMinute() / 60.0;
        Random rnd = new Random();
        List<Reading> rb = new ArrayList<>();
        List<ThrottlingEvent> eb = new ArrayList<>();
        for (Rack r : rackList) {
            Reading rd = reading(r, now, hf, rnd);
            rb.add(rd);
            UnitDc u = r.room.unit;
            if (rd.tempC >= u.thresholdC) {
                for (ServerNode s : serversByRack.getOrDefault(r.id, List.of())) {
                    if (rnd.nextDouble() < 0.05) eb.add(event(s, now, 6 + rnd.nextInt(30), rd, u, rnd));
                }
            }
        }
        readings.saveAll(rb);
        events.saveAll(eb);
    }

    /** Apaga os dados simulados e gera tudo de novo. */
    public void reset() {
        jdbc.update("DELETE FROM throttling_events");
        jdbc.update("DELETE FROM readings");
        backfill();
    }

    private static double round(double v, int d) {
        double m = Math.pow(10, d);
        return Math.round(v * m) / m;
    }

    private static final class Timestamp0 {
        final LocalDateTime value;

        Timestamp0(java.sql.Timestamp t) {
            this.value = t == null ? null : t.toLocalDateTime();
        }
    }
}
