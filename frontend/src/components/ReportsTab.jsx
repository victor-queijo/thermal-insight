import { useState } from "react"
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Cell, AreaChart, Area } from "recharts"
import { api, useData, downloadUrl, num, brl } from "../api"
import { Card, CardTitle, KpiCard, Loading, CustomTooltip, axisTick, selectStyle, Th, UNIT_COLORS } from "./ui"

const btn = {
  background: "var(--primary)", color: "var(--primary-foreground)", border: "none", borderRadius: "var(--radius)",
  padding: "7px 14px", fontSize: 12, fontWeight: 600, cursor: "pointer", fontFamily: "'Outfit', sans-serif",
}

/** RF-04/RF-05/RF-06: relatorio financeiro, tarifas e exportacao. */
export default function ReportsTab({ filters, user, refreshKey }) {
  const [from, setFrom] = useState("")
  const [to, setTo] = useState("")
  const [version, setVersion] = useState(0)
  const [msg, setMsg] = useState("")
  const money = user.canSeeFinancial
  const params = { ...filters, from, to: from ? to : "" }
  const { data: fin } = useData(money ? "/financial/summary" : "/meta", params, refreshKey + version)
  const { data: tariffs } = useData(money ? "/tariffs" : "/meta", {}, version)
  const exportParams = { ...params, format: "" }

  const exp = (format) => window.open(downloadUrl({ ...exportParams, format }), "_blank")

  const saveTariff = async (code, value) => {
    try {
      await api(`/tariffs/${code}`, { method: "PUT", body: { tariff: value } })
      setMsg(`Tarifa de ${code} atualizada. Os valores em R$ foram recalculados.`)
      setVersion((v) => v + 1)
    } catch (e) { setMsg(e.message) }
  }

  const reset = async () => {
    if (!window.confirm("Apagar os dados simulados e gerar o histórico novamente?")) return
    setMsg("Gerando dados simulados...")
    try { await api("/admin/simulator/reset", { method: "POST" }); setMsg("Dados simulados regenerados."); setVersion((v) => v + 1) }
    catch (e) { setMsg(e.message) }
  }

  return (
    <>
      <Card className="mb-4">
        <CardTitle title="Exportar relatório" subtitle="Usa os filtros do topo (data center, sala e período) ou as datas abaixo" />
        <div className="flex flex-wrap items-end gap-3">
          <label className="text-xs" style={{ color: "var(--muted-foreground)" }}>De<br />
            <input type="date" style={{ ...selectStyle, marginTop: 4 }} value={from} onChange={(e) => setFrom(e.target.value)} />
          </label>
          <label className="text-xs" style={{ color: "var(--muted-foreground)" }}>Até<br />
            <input type="date" style={{ ...selectStyle, marginTop: 4 }} value={to} onChange={(e) => setTo(e.target.value)} disabled={!from} />
          </label>
          <button style={btn} onClick={() => exp("pdf")}>Exportar PDF</button>
          <button style={{ ...btn, background: "#34d399" }} onClick={() => exp("xlsx")}>Exportar Excel</button>
          {user.isAdmin && <button style={{ ...btn, background: "transparent", color: "#f87171", border: "1px solid #f87171", marginLeft: "auto" }} onClick={reset}>Regenerar dados simulados</button>}
        </div>
        {!money && <p className="text-xs mt-3" style={{ color: "var(--muted-foreground)" }}>Seu perfil não inclui valores financeiros; o relatório exportado traz apenas dados térmicos e de energia.</p>}
        {msg && <p className="text-xs mt-3" style={{ color: "var(--primary)" }}>{msg}</p>}
      </Card>

      {!money ? (
        <Card><p className="text-sm text-center py-8" style={{ color: "var(--muted-foreground)" }}>O relatório financeiro (R$) é restrito a Gerentes e Diretoria.</p></Card>
      ) : !fin || !tariffs ? <Loading /> : (
        <>
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-4">
            <KpiCard label="Perda total estimada" value={brl(fin.totalBrl)} accent neutral />
            <KpiCard label="kWh extra" value={num(fin.totalKwh, 1)} unit="kWh" neutral />
            <KpiCard label="Projeção mensal" value={brl(fin.monthlyProjectionBrl)} neutral />
            <KpiCard label="Tarifa média" value={num(tariffs.reduce((a, t) => a + t.tariff, 0) / tariffs.length, 2)} unit="R$/kWh" neutral />
          </div>

          <div className="grid lg:grid-cols-5 gap-4 mb-4">
            <Card className="lg:col-span-3">
              <CardTitle title="Perda financeira por dia" subtitle="R$ estimados com a tarifa cadastrada" />
              <ResponsiveContainer width="100%" height={220}>
                <AreaChart data={fin.daily}>
                  <defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#00c8ff" stopOpacity={0.3} /><stop offset="100%" stopColor="#00c8ff" stopOpacity={0} /></linearGradient></defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.04)" />
                  <XAxis dataKey="label" tick={axisTick} axisLine={false} tickLine={false} interval="preserveStartEnd" />
                  <YAxis tick={axisTick} axisLine={false} tickLine={false} width={45} />
                  <Tooltip content={<CustomTooltip />} />
                  <Area type="monotone" dataKey="lossBrl" name="R$" stroke="#00c8ff" strokeWidth={2} fill="url(#g)" />
                </AreaChart>
              </ResponsiveContainer>
            </Card>
            <Card className="lg:col-span-2">
              <CardTitle title="Perda por data center" subtitle="R$ no período" />
              <ResponsiveContainer width="100%" height={220}>
                <BarChart data={fin.byUnit} barSize={36}>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.04)" vertical={false} />
                  <XAxis dataKey="code" tick={axisTick} axisLine={false} tickLine={false} />
                  <YAxis tick={axisTick} axisLine={false} tickLine={false} width={45} />
                  <Tooltip content={<CustomTooltip />} />
                  <Bar dataKey="lossBrl" name="R$" radius={[2, 2, 0, 0]}>
                    {fin.byUnit.map((u) => <Cell key={u.code} fill={UNIT_COLORS[u.code]} />)}
                  </Bar>
                </BarChart>
              </ResponsiveContainer>
            </Card>
          </div>

          <div className="grid lg:grid-cols-2 gap-4">
            <Card>
              <CardTitle title="Detalhamento por data center" subtitle="kWh extra × tarifa = perda em R$" />
              <table className="w-full">
                <thead><tr style={{ borderBottom: "1px solid var(--border)" }}>{["Unidade", "Eventos", "Horas", "kWh extra", "Perda"].map((h) => <Th key={h}>{h}</Th>)}</tr></thead>
                <tbody>
                  {fin.byUnit.map((u) => (
                    <tr key={u.code} style={{ borderBottom: "1px solid rgba(26,37,64,0.6)" }}>
                      <td className="py-2 font-mono text-xs font-semibold" style={{ color: UNIT_COLORS[u.code] }}>{u.name}</td>
                      <td className="py-2 font-mono text-xs">{u.events}</td>
                      <td className="py-2 font-mono text-xs">{num(u.minutes / 60, 1)}</td>
                      <td className="py-2 font-mono text-xs">{num(u.extraKwh, 1)}</td>
                      <td className="py-2 font-mono text-xs font-bold">{brl(u.lossBrl)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </Card>
            <Card>
              <CardTitle title="Tarifa de energia cadastrada" subtitle={user.isAdmin ? "Edite e pressione Enter ou saia do campo para salvar" : "Somente administradores podem alterar"} />
              <div className="space-y-3">
                {tariffs.map((t) => (
                  <div key={t.code} className="flex items-center justify-between">
                    <span className="text-xs" style={{ color: "var(--muted-foreground)" }}>{t.name}</span>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-mono" style={{ color: "var(--muted-foreground)" }}>R$/kWh</span>
                      <input
                        key={t.code + t.tariff}
                        defaultValue={t.tariff.toFixed(2)}
                        disabled={!user.isAdmin}
                        style={{ ...selectStyle, width: 80, textAlign: "right", fontFamily: "JetBrains Mono, monospace" }}
                        onBlur={(e) => { const v = parseFloat(e.target.value.replace(",", ".")); if (v && v !== t.tariff) saveTariff(t.code, v) }}
                        onKeyDown={(e) => e.key === "Enter" && e.currentTarget.blur()}
                      />
                    </div>
                  </div>
                ))}
              </div>
              <p className="text-xs mt-4" style={{ color: "var(--muted-foreground)" }}>
                Fórmula: kWh extra = P(kW) × horas × r/(1−r) × PUE, onde r é a redução de frequência durante o throttling.
              </p>
            </Card>
          </div>
        </>
      )}
    </>
  )
}
