package br.com.thermalinsight;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Entidades do modelo: DC -> Sala -> Rack -> Servidor, leituras e eventos de throttling. */
@Entity
@Table(name = "units")
class UnitDc {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, length = 64) public String code;
    public String name;
    public String city;
    public String profile;
    public double pue;
    /** Tarifa de energia cadastrada (R$/kWh). */
    public double tariff;
    /** Temperatura (C) a partir da qual ha risco de thermal throttling. */
    @Column(name = "threshold_c")
    public double thresholdC;
}

@Entity
@Table(name = "rooms")
class Room {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    @ManyToOne(fetch = FetchType.EAGER) public UnitDc unit;
}

@Entity
@Table(name = "racks")
class Rack {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String code;
    public double capacityKw;
    @ManyToOne(fetch = FetchType.EAGER) public Room room;
}

@Entity
@Table(name = "servers")
class ServerNode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String code;
    public double nominalKw;
    @ManyToOne(fetch = FetchType.EAGER) public Rack rack;
}

@Entity
@Table(name = "readings", indexes = {@Index(name = "ix_reading_ts", columnList = "ts")})
class Reading {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY) public Rack rack;
    public LocalDateTime ts;
    @Column(name = "temp_c")
    public double tempC;
    public double humidity;
    public double powerKw;
}

@Entity
@Table(name = "throttling_events", indexes = {@Index(name = "ix_event_start", columnList = "start_ts")})
class ThrottlingEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY) public ServerNode server;
    @Column(name = "start_ts")
    public LocalDateTime startTs;
    public LocalDateTime endTs;
    public int durationMin;
    public double reductionPct;
    public double powerKw;
    @Column(name = "peak_temp_c")
    public double peakTempC;
    /** kWh extra estimado = P * horas * r/(1-r) * PUE. */
    public double extraKwh;
}

@Entity
@Table(name = "users")
class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, length = 190) public String email;
    public String passwordHash;
    public String name;
    /** ADMIN, DIRETOR ou ANALISTA. */
    public String role;
    public String roleLabel;
}
