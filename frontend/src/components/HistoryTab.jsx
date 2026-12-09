import { useEffect, useState } from "react"
import { useData, num, brl } from "../api"
import { Card, CardTitle, Loading, Th, selectStyle } from "./ui"

const fmt = (iso) => {
  const d = new Date(iso)
  return d.toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })
}

/** RF-03: historico de eventos de throttling (data, hora, duracao, equipamento). */
export default function HistoryTab({ filters, user, refreshKey }) {
  const [server, setServer] = useState("")
  const [from, setFrom] = useState("")
  const [to, setTo] = useState("")
  const [page, setPage] = useState(0)
  const size = 15
  const money = user.canSeeFinancial

  useEffect(() => setPage(0), [filters.period, filters.unit, filters.room, server, from, to])
  const { data } = useData("/throttling", { ...filters, server, from, to: from ? to : "", page, size }, refreshKey)
  const pages = data ? Math.max(1, Math.ceil(data.total / size)) : 1

  return (
    <>
      <Card className="mb-4">
        <div className="flex flex-wrap items-end gap-3">
          <label className="text-xs" style={{ color: "var(--muted-foreground)" }}>Equipamento / servidor<br />
            <input style={{ ...selectStyle, marginTop: 4 }} placeholder="ex.: DC3-A-01" value={server} onChange={(e) => setServer(e.target.value)} />
          </label>
          <label className="text-xs" style={{ color: "var(--muted-foreground)" }}>De<br />
            <input type="date" style={{ ...selectStyle, marginTop: 4 }} value={from} onChange={(e) => setFrom(e.target.value)} />
          </label>
          <label className="text-xs" style={{ color: "var(--muted-foreground)" }}>Até<br />
            <input type="date" style={{ ...selectStyle, marginTop: 4 }} value={to} onChange={(e) => setTo(e.target.value)} disabled={!from} />
          </label>
          {(server || from) && (
            <button onClick={() => { setServer(""); setFrom(""); setTo("") }} className="text-xs px-3 py-1.5" style={{ ...selectStyle, cursor: "pointer" }}>Limpar</button>
          )}
          <span className="text-xs ml-auto" style={{ color: "var(--muted-foreground)" }}>
            {from ? "Usando datas escolhidas" : `Usando o período do topo (${filters.period})`}
          </span>
        </div>
      </Card>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-4">
        {[
          ["Eventos", data ? data.total : "…"],
          ["Tempo total", data ? `${num(data.minutes / 60, 1)} h` : "…"],
          ["kWh extra", data ? num(data.extraKwh, 1) : "…"],
          ...(money ? [["Perda estimada", data ? brl(data.lossBrl) : "…"]] : []),
        ].map(([l, v]) => (
          <Card key={l}>
            <div className="text-xs uppercase tracking-widest mb-2" style={{ color: "var(--muted-foreground)" }}>{l}</div>
            <div className="font-mono text-xl font-bold">{v}</div>
          </Card>
        ))}
      </div>

      <Card>
        <CardTitle title="Eventos de throttling" subtitle="Mais recentes primeiro" />
        {!data ? <Loading /> : data.items.length === 0 ? (
          <p className="text-xs py-10 text-center" style={{ color: "var(--muted-foreground)" }}>Nenhum evento para o filtro selecionado.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr style={{ borderBottom: "1px solid var(--border)" }}>
                  {["Início", "Fim", "Servidor", "Sala", "Duração", "Redução freq.", "Temp. pico", "kWh extra", ...(money ? ["Perda (R$)"] : [])].map((h) => <Th key={h}>{h}</Th>)}
                </tr>
              </thead>
              <tbody>
                {data.items.map((e, i) => (
                  <tr key={e.id} className="row-hover" style={{ borderBottom: i < data.items.length - 1 ? "1px solid rgba(26,37,64,0.6)" : "none" }}>
                    <td className="py-2 pr-3 font-mono text-xs whitespace-nowrap">{fmt(e.start)}</td>
                    <td className="py-2 pr-3 font-mono text-xs whitespace-nowrap" style={{ color: "var(--muted-foreground)" }}>{fmt(e.end)}</td>
                    <td className="py-2 pr-3 font-mono text-xs font-semibold whitespace-nowrap">{e.server}</td>
                    <td className="py-2 pr-3 text-xs" style={{ color: "var(--muted-foreground)" }}>{e.unit} · {e.room}</td>
                    <td className="py-2 pr-3 font-mono text-xs">{e.durationMin} min</td>
                    <td className="py-2 pr-3 font-mono text-xs" style={{ color: e.reductionPct > 20 ? "#f87171" : "#fbbf24" }}>{num(e.reductionPct, 1)}%</td>
                    <td className="py-2 pr-3 font-mono text-xs" style={{ color: "#f87171" }}>{num(e.peakTemp, 1)} °C</td>
                    <td className="py-2 pr-3 font-mono text-xs font-bold">{num(e.extraKwh, 3)}</td>
                    {money && <td className="py-2 pr-3 font-mono text-xs">{brl(e.lossBrl)}</td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="flex items-center justify-between mt-4 text-xs" style={{ color: "var(--muted-foreground)" }}>
          <span>Página {page + 1} de {pages}</span>
          <div className="flex gap-2">
            <button disabled={page === 0} onClick={() => setPage(page - 1)} style={{ ...selectStyle, cursor: page === 0 ? "not-allowed" : "pointer", opacity: page === 0 ? 0.4 : 1 }}>Anterior</button>
            <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)} style={{ ...selectStyle, cursor: page + 1 >= pages ? "not-allowed" : "pointer", opacity: page + 1 >= pages ? 0.4 : 1 }}>Próxima</button>
          </div>
        </div>
      </Card>
    </>
  )
}
