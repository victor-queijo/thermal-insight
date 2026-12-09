import {
  ComposedChart, Line, Bar, BarChart, PieChart, Pie, Cell, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
} from "recharts"
import { useData, num, brl } from "../api"
import { Card, CardTitle, KpiCard, CustomTooltip, axisTick, Loading, Badge, Th, UNIT_COLORS } from "./ui"

export default function Overview({ filters, user, refreshKey }) {
  const { data: s } = useData("/dashboard/summary", filters, refreshKey)
  const { data: timeline } = useData("/dashboard/timeline", filters, refreshKey)
  const { data: byUnit } = useData("/dashboard/by-unit", filters, refreshKey)
  const { data: racks } = useData("/dashboard/racks", filters, refreshKey)
  const { data: servers } = useData("/dashboard/servers", { ...filters, limit: 6 }, refreshKey)
  const money = user.canSeeFinancial
  const vsLabel = filters.period === "24h" ? "vs. 24h anteriores" : filters.period === "7d" ? "vs. 7d anteriores" : "vs. 30d anteriores"
  const hotRacks = racks ? [...racks].sort((a, b) => b.avgTemp - a.avgTemp).slice(0, 10) : []
  const alerts = servers ? servers.filter((x) => x.status === "critical").length : 0

  return (
    <>
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-4">
        <KpiCard label="Perda financeira (throttling)" value={s ? brl(s.lossBrl) : "…"} delta={s?.deltas.lossBrl} deltaLabel={vsLabel} accent restricted={!money} />
        <KpiCard label="kWh extra estimado" value={s ? num(s.extraKwh, 1) : "…"} unit="kWh" delta={s?.deltas.extraKwh} deltaLabel={vsLabel} />
        <KpiCard label="Eventos de throttling" value={s ? s.events : "…"} delta={s?.deltas.events} deltaLabel={vsLabel} />
        <KpiCard label="Temperatura média" value={s ? num(s.avgTemp, 1) : "…"} unit="°C" delta={s?.deltas.avgTemp} deltaSuffix=" °C" deltaLabel={vsLabel} />
      </div>
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
        <KpiCard label="Potência média" value={s ? num(s.powerKw, 1) : "…"} unit="kW" delta={s?.deltas.powerKw} deltaLabel={vsLabel} neutral />
        <KpiCard label="PUE estimado" value={s ? num(s.pue, 2) : "…"} delta={s ? s.pue - 1.3 : null} deltaSuffix="" deltaLabel="vs. meta 1,30" />
        <KpiCard label="Servidores afetados" value={s ? s.serversAffected : "…"} unit="/ 144" neutral />
        <KpiCard label="Tempo em throttling" value={s ? num(s.throttlingMinutes / 60, 1) : "…"} unit="h" neutral />
      </div>

      <div className="grid lg:grid-cols-3 gap-4 mb-4">
        <Card className="lg:col-span-2">
          <CardTitle
            title="Temperatura e eventos de throttling"
            subtitle={`Temperatura média (°C) e eventos por ${filters.period === "24h" ? "hora" : "dia"}`}
            right={<span className="font-mono text-xs px-2 py-1" style={{ background: "rgba(0,200,255,0.08)", color: "var(--primary)", border: "1px solid rgba(0,200,255,0.2)", borderRadius: "var(--radius)" }}>°C</span>}
          />
          {!timeline ? <Loading /> : (
            <ResponsiveContainer width="100%" height={230}>
              <ComposedChart data={timeline}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.04)" />
                <XAxis dataKey="label" tick={axisTick} axisLine={false} tickLine={false} interval="preserveStartEnd" />
                <YAxis yAxisId="t" tick={axisTick} axisLine={false} tickLine={false} width={35} domain={["dataMin - 1", "dataMax + 1"]} tickFormatter={(v) => Math.round(v)} />
                <YAxis yAxisId="e" orientation="right" tick={axisTick} axisLine={false} tickLine={false} width={30} />
                <Tooltip content={<CustomTooltip />} />
                <Bar yAxisId="e" dataKey="events" name="eventos" fill="#f59e0b" fillOpacity={0.55} radius={[2, 2, 0, 0]} />
                <Line yAxisId="t" type="monotone" dataKey="avgTemp" name="°C" stroke="#00c8ff" strokeWidth={2} dot={false} activeDot={{ r: 4, fill: "#00c8ff", stroke: "#080b11", strokeWidth: 2 }} />
              </ComposedChart>
            </ResponsiveContainer>
          )}
        </Card>

        <Card>
          <CardTitle title="kWh extra por unidade" subtitle="Distribuição do consumo extra por throttling" />
          {!byUnit ? <Loading /> : byUnit.length === 0 ? (
            <p className="text-xs py-10 text-center" style={{ color: "var(--muted-foreground)" }}>Sem eventos no período.</p>
          ) : (
            <>
              <ResponsiveContainer width="100%" height={140}>
                <PieChart>
                  <Pie data={byUnit} dataKey="extraKwh" nameKey="code" innerRadius={45} outerRadius={65} stroke="none" paddingAngle={2}>
                    {byUnit.map((u) => <Cell key={u.code} fill={UNIT_COLORS[u.code] || "#38bdf8"} />)}
                  </Pie>
                  <Tooltip formatter={(v) => [`${num(v, 1)} kWh`, ""]} contentStyle={{ background: "#0e1420", border: "1px solid var(--border)", borderRadius: 4, fontSize: 11 }} itemStyle={{ color: "var(--foreground)" }} labelStyle={{ display: "none" }} />
                </PieChart>
              </ResponsiveContainer>
              <div className="space-y-2 mt-3">
                {byUnit.map((u) => (
                  <div key={u.code} className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <span className="w-2 h-2 rounded-full shrink-0" style={{ background: UNIT_COLORS[u.code] }} />
                      <span className="text-xs" style={{ color: "var(--muted-foreground)" }}>{u.name}</span>
                    </div>
                    <span className="font-mono text-xs font-bold">{num(u.extraKwh, 1)} kWh{money ? ` · ${brl(u.lossBrl)}` : ""}</span>
                  </div>
                ))}
              </div>
            </>
          )}
        </Card>
      </div>

      <div className="grid lg:grid-cols-5 gap-4">
        <Card className="lg:col-span-2">
          <CardTitle title="Racks mais quentes" subtitle="Temperatura média no período (°C)" />
          {!racks ? <Loading /> : (
            <ResponsiveContainer width="100%" height={260}>
              <BarChart data={hotRacks} layout="vertical" barSize={9}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.04)" horizontal={false} />
                <XAxis type="number" domain={["dataMin - 2", "dataMax + 1"]} tick={axisTick} axisLine={false} tickLine={false} tickFormatter={(v) => Math.round(v)} />
                <YAxis type="category" dataKey="rack" tick={axisTick} axisLine={false} tickLine={false} width={70} />
                <Tooltip content={<CustomTooltip />} />
                <Bar dataKey="avgTemp" name="°C" radius={[0, 2, 2, 0]}>
                  {hotRacks.map((r) => (
                    <Cell key={r.rack} fill={r.avgTemp >= r.thresholdC ? "#f87171" : r.avgTemp >= r.thresholdC - 3 ? "#fbbf24" : "#00c8ff"} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          )}
        </Card>

        <Card className="lg:col-span-3">
          <CardTitle
            title="Servidores com mais throttling"
            subtitle="Top 6 por tempo em throttling no período"
            right={<span className="text-xs px-2 py-1" style={{ background: "rgba(239,68,68,0.08)", color: "#f87171", border: "1px solid rgba(239,68,68,0.2)", borderRadius: "var(--radius)" }}>{alerts} em throttling agora</span>}
          />
          {!servers ? <Loading /> : servers.length === 0 ? (
            <p className="text-xs py-10 text-center" style={{ color: "var(--muted-foreground)" }}>Sem eventos no período.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full">
                <thead>
                  <tr style={{ borderBottom: "1px solid var(--border)" }}>
                    {["Servidor", "Rack", "Eventos", "Minutos", "Redução", "kWh extra", ...(money ? ["Perda"] : []), "Status"].map((h) => <Th key={h}>{h}</Th>)}
                  </tr>
                </thead>
                <tbody>
                  {servers.map((x, i) => (
                    <tr key={x.server} className="row-hover" style={{ borderBottom: i < servers.length - 1 ? "1px solid rgba(26,37,64,0.6)" : "none" }}>
                      <td className="py-2.5 pr-3 font-mono text-xs font-semibold whitespace-nowrap">{x.server}</td>
                      <td className="py-2.5 pr-3 font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>{x.rack}</td>
                      <td className="py-2.5 pr-3 font-mono text-xs">{x.events}</td>
                      <td className="py-2.5 pr-3 font-mono text-xs">{x.minutes}</td>
                      <td className="py-2.5 pr-3">
                        <div className="flex items-center gap-2">
                          <div className="h-1 w-12 rounded-full overflow-hidden" style={{ background: "var(--muted)" }}>
                            <div className="h-full rounded-full" style={{ width: `${Math.min(100, x.avgReduction * 2)}%`, background: x.avgReduction > 20 ? "#f87171" : x.avgReduction > 14 ? "#fbbf24" : "#34d399" }} />
                          </div>
                          <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>{num(x.avgReduction, 1)}%</span>
                        </div>
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-xs font-bold">{num(x.extraKwh, 2)}</td>
                      {money && <td className="py-2.5 pr-3 font-mono text-xs">{brl(x.lossBrl)}</td>}
                      <td className="py-2.5"><Badge status={x.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      </div>
    </>
  )
}
