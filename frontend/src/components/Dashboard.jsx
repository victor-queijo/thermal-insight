import { useEffect, useState } from "react"
import { api, useData } from "../api"
import { selectStyle } from "./ui"
import Overview from "./Overview"
import RacksTab from "./RacksTab"
import HistoryTab from "./HistoryTab"
import ReportsTab from "./ReportsTab"

const tabs = ["Visão Geral", "Racks", "Histórico", "Relatórios"]
const REFRESH_MS = 30000

export default function Dashboard({ user, onLogout }) {
  const [activeTab, setActiveTab] = useState("Visão Geral")
  const [period, setPeriod] = useState("24h")
  const [unit, setUnit] = useState("")
  const [room, setRoom] = useState("")
  const [refreshKey, setRefreshKey] = useState(0)
  const [updated, setUpdated] = useState(new Date())
  const [sessionStart] = useState(new Date())
  const { data: meta } = useData("/meta", {})

  // RF-02: atualizacao periodica dos indicadores
  useEffect(() => {
    const t = setInterval(() => {
      setRefreshKey((k) => k + 1)
      setUpdated(new Date())
    }, REFRESH_MS)
    return () => clearInterval(t)
  }, [])

  const rooms = unit && meta ? meta.find((u) => u.code === unit)?.rooms || [] : ["Sala A", "Sala B"]
  const filters = { period, unit, room }
  const fmtTime = (d) => d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit", second: "2-digit" })
  const unitInfo = meta?.find((u) => u.code === unit)

  return (
    <div className="flex flex-col min-h-screen" style={{ background: "var(--background)" }}>
      <header className="flex items-center justify-between px-6 py-3 shrink-0 flex-wrap gap-2" style={{ background: "var(--card)", borderBottom: "1px solid var(--border)" }}>
        <div className="flex items-center gap-4 flex-wrap">
          <div className="flex items-center gap-2.5">
            <div className="w-6 h-6 rounded-sm flex items-center justify-center" style={{ background: "var(--primary)" }}>
              <svg width="13" height="13" viewBox="0 0 18 18" fill="none">
                <rect x="2" y="2" width="6" height="6" fill="#080b11" />
                <rect x="10" y="2" width="6" height="6" fill="#080b11" opacity=".6" />
                <rect x="2" y="10" width="6" height="6" fill="#080b11" opacity=".6" />
                <rect x="10" y="10" width="6" height="6" fill="#080b11" />
              </svg>
            </div>
            <span className="font-display text-xs font-semibold tracking-widest uppercase">Thermal Insight</span>
          </div>
          <div style={{ width: 1, height: 20, background: "var(--border)" }} />
          <nav className="flex items-center gap-1">
            {tabs.map((tab) => (
              <button
                key={tab}
                onClick={() => setActiveTab(tab)}
                className="px-3 py-1.5 text-xs font-medium transition-all"
                style={{
                  background: activeTab === tab ? "rgba(0,200,255,0.1)" : "transparent",
                  color: activeTab === tab ? "var(--primary)" : "var(--muted-foreground)",
                  borderRadius: "var(--radius)",
                  border: "none",
                  cursor: "pointer",
                }}
              >
                {tab}
              </button>
            ))}
          </nav>
        </div>

        <div className="flex items-center gap-4">
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full animate-pulse" style={{ background: "#34d399" }} />
            <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>LIVE</span>
          </div>
          <div style={{ width: 1, height: 20, background: "var(--border)" }} />
          <div className="text-right hidden sm:block">
            <p className="text-xs font-medium">{user.name}</p>
            <p className="text-xs" style={{ color: "var(--muted-foreground)" }}>{user.roleLabel}</p>
          </div>
          <button
            onClick={onLogout}
            className="px-3 py-1.5 text-xs font-medium transition-all"
            style={{ background: "transparent", border: "1px solid var(--border)", color: "var(--muted-foreground)", borderRadius: "var(--radius)", cursor: "pointer" }}
            onMouseEnter={(e) => { e.currentTarget.style.borderColor = "#f87171"; e.currentTarget.style.color = "#f87171" }}
            onMouseLeave={(e) => { e.currentTarget.style.borderColor = "var(--border)"; e.currentTarget.style.color = "var(--muted-foreground)" }}
          >
            Sair
          </button>
        </div>
      </header>

      <div className="px-6 py-3 flex items-center justify-between flex-wrap gap-3" style={{ borderBottom: "1px solid var(--border)" }}>
        <div>
          <h1 className="font-display text-lg font-semibold">
            {activeTab === "Visão Geral" ? "Painel Térmico e Energético" : activeTab}
          </h1>
          <p className="text-xs mt-0.5" style={{ color: "var(--muted-foreground)" }}>
            {unitInfo ? `${unitInfo.name} · ${unitInfo.profile}` : "NimbusCore Data Centers · DC1, DC2 e DC3"} · Atualizado às {fmtTime(updated)}
          </p>
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          <select style={selectStyle} value={unit} onChange={(e) => { setUnit(e.target.value); setRoom("") }} title="Data center">
            <option value="">Todos os data centers</option>
            {meta?.map((u) => <option key={u.code} value={u.code}>{u.name}</option>)}
          </select>
          <select style={selectStyle} value={room} onChange={(e) => setRoom(e.target.value)} title="Sala">
            <option value="">Todas as salas</option>
            {rooms.map((r) => <option key={r} value={r}>{r}</option>)}
          </select>
          {["24h", "7d", "30d"].map((p) => (
            <button
              key={p}
              onClick={() => setPeriod(p)}
              className="px-3 py-1 text-xs font-mono font-medium transition-all"
              style={{
                background: period === p ? "var(--primary)" : "var(--card)",
                color: period === p ? "var(--primary-foreground)" : "var(--muted-foreground)",
                border: `1px solid ${period === p ? "var(--primary)" : "var(--border)"}`,
                borderRadius: "var(--radius)",
                cursor: "pointer",
              }}
            >
              {p}
            </button>
          ))}
        </div>
      </div>

      <main className="flex-1 p-6 overflow-y-auto">
        {activeTab === "Visão Geral" && <Overview filters={filters} user={user} refreshKey={refreshKey} />}
        {activeTab === "Racks" && <RacksTab filters={filters} refreshKey={refreshKey} />}
        {activeTab === "Histórico" && <HistoryTab filters={filters} user={user} refreshKey={refreshKey} meta={meta} />}
        {activeTab === "Relatórios" && <ReportsTab filters={filters} user={user} refreshKey={refreshKey} />}
      </main>

      <footer className="px-6 py-3 flex items-center justify-between" style={{ borderTop: "1px solid var(--border)" }}>
        <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>Thermal Insight v1.0.0</span>
        <div className="flex items-center gap-4">
          <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>
            Sessão iniciada às {sessionStart.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}
          </span>
          <span className="font-mono text-xs" style={{ color: "var(--muted-foreground)" }}>Operador: {user.name}</span>
        </div>
      </footer>
    </div>
  )
}
