import { useData, num } from "../api"
import { Card, CardTitle, Loading, statusConfig, UNIT_COLORS } from "./ui"

/** RF-02: temperatura em tempo real por data center, sala e rack. */
export default function RacksTab({ filters, refreshKey }) {
  const { data: racks } = useData("/dashboard/racks", filters, refreshKey)
  if (!racks) return <Loading />
  if (racks.length === 0) return <p className="text-xs text-center py-10" style={{ color: "var(--muted-foreground)" }}>Sem dados para o filtro selecionado.</p>

  const groups = {}
  racks.forEach((r) => {
    const k = `${r.unit}|${r.room}`
    ;(groups[k] = groups[k] || []).push(r)
  })

  return (
    <>
      <div className="flex items-center gap-4 mb-4 text-xs" style={{ color: "var(--muted-foreground)" }}>
        {Object.entries(statusConfig).map(([k, v]) => (
          <span key={k} className="flex items-center gap-1.5"><span className="w-2 h-2 rounded-full" style={{ background: v.color }} />{v.label}{k === "critical" ? " (≥ limiar de throttling)" : k === "warning" ? " (até 2,5 °C do limiar)" : ""}</span>
        ))}
      </div>
      <div className="space-y-4">
        {Object.entries(groups).map(([key, list]) => {
          const [unit, room] = key.split("|")
          return (
            <Card key={key}>
              <CardTitle
                title={<span><span style={{ color: UNIT_COLORS[unit] }}>{unit}</span> · {room}</span>}
                subtitle={`Limiar de throttling: ${list[0].thresholdC} °C`}
              />
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                {list.map((r) => {
                  const s = statusConfig[r.status]
                  const pct = Math.min(100, (r.powerKw / r.capacityKw) * 100)
                  return (
                    <div key={r.rack} className="p-4" style={{ background: s.bg, border: `1px solid ${s.color}33`, borderRadius: "var(--radius)" }}>
                      <div className="flex items-center justify-between mb-2">
                        <span className="font-mono text-xs font-semibold">{r.rack}</span>
                        <span className="text-xs" style={{ color: s.color }}>{s.label}</span>
                      </div>
                      <div className="flex items-baseline gap-1 mb-1">
                        <span className="font-mono text-2xl font-bold" style={{ color: s.color }}>{num(r.latestTemp, 1)}</span>
                        <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>°C agora</span>
                      </div>
                      <div className="text-xs mb-3 font-mono" style={{ color: "var(--muted-foreground)" }}>
                        média {num(r.avgTemp, 1)} · máx {num(r.maxTemp, 1)} °C
                      </div>
                      <div className="flex justify-between text-xs mb-1" style={{ color: "var(--muted-foreground)" }}>
                        <span>Carga</span><span className="font-mono">{num(r.powerKw, 1)} / {num(r.capacityKw, 1)} kW</span>
                      </div>
                      <div className="h-1 rounded-full overflow-hidden mb-2" style={{ background: "var(--muted)" }}>
                        <div className="h-full" style={{ width: `${pct}%`, background: "var(--primary)" }} />
                      </div>
                      <div className="text-xs" style={{ color: "var(--muted-foreground)" }}>
                        {r.events} evento(s) de throttling
                      </div>
                    </div>
                  )
                })}
              </div>
            </Card>
          )
        })}
      </div>
    </>
  )
}
