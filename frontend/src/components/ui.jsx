import { num } from "../api"

export const statusConfig = {
  critical: { label: "Crítico", color: "#f87171", bg: "rgba(239,68,68,0.1)" },
  warning: { label: "Atenção", color: "#fbbf24", bg: "rgba(251,191,36,0.1)" },
  normal: { label: "Normal", color: "#34d399", bg: "rgba(52,211,153,0.1)" },
}

export const UNIT_COLORS = { DC1: "#00c8ff", DC2: "#34d399", DC3: "#f59e0b" }

export function Card({ children, className = "", style = {} }) {
  return (
    <div
      className={"p-5 " + className}
      style={{ background: "var(--card)", border: "1px solid var(--border)", borderRadius: "var(--radius)", ...style }}
    >
      {children}
    </div>
  )
}

export function CardTitle({ title, subtitle, right }) {
  return (
    <div className="flex items-center justify-between mb-4">
      <div>
        <h3 className="font-display text-sm font-semibold">{title}</h3>
        {subtitle && <p className="text-xs mt-0.5" style={{ color: "var(--muted-foreground)" }}>{subtitle}</p>}
      </div>
      {right}
    </div>
  )
}

export function Loading() {
  return (
    <div className="text-xs font-mono py-8 text-center" style={{ color: "var(--muted-foreground)" }}>
      Carregando...
    </div>
  )
}

export function KpiCard({ label, value, unit, delta, deltaLabel, deltaSuffix = "%", accent = false, neutral = false, restricted = false }) {
  const hasDelta = delta !== null && delta !== undefined && !restricted
  const color = neutral ? "var(--muted-foreground)" : delta > 0 ? "#f87171" : "#34d399"
  return (
    <div
      className="p-5 flex flex-col gap-3"
      style={{
        background: "var(--card)",
        border: `1px solid ${accent ? "rgba(0,200,255,0.25)" : "var(--border)"}`,
        borderRadius: "var(--radius)",
        boxShadow: accent ? "0 0 20px rgba(0,200,255,0.06)" : "none",
      }}
    >
      <span className="text-xs uppercase tracking-widest" style={{ color: "var(--muted-foreground)" }}>{label}</span>
      {restricted ? (
        <span className="font-mono text-sm" style={{ color: "var(--muted-foreground)" }}>Restrito ao perfil</span>
      ) : (
        <div className="flex items-baseline gap-1">
          <span className="font-mono text-3xl font-bold leading-none" style={{ color: accent ? "var(--primary)" : "var(--foreground)" }}>
            {value}
          </span>
          {unit && <span className="text-sm font-mono" style={{ color: "var(--muted-foreground)" }}>{unit}</span>}
        </div>
      )}
      {hasDelta && (
        <div className="flex items-center gap-1">
          <span className="text-xs font-mono" style={{ color }}>
            {delta > 0 ? "+" : ""}{num(delta, 1)}{deltaSuffix}
          </span>
          {deltaLabel && <span className="text-xs" style={{ color: "var(--muted-foreground)" }}>{deltaLabel}</span>}
        </div>
      )}
    </div>
  )
}

export const CustomTooltip = ({ active, payload, label }) => {
  if (!active || !payload?.length) return null
  return (
    <div className="px-3 py-2 text-xs" style={{ background: "#0e1420", border: "1px solid var(--border)", borderRadius: "var(--radius)" }}>
      <div style={{ color: "var(--muted-foreground)", marginBottom: 4 }}>{label ?? payload[0]?.payload?.rack}</div>
      {payload.map((p) => (
        <div key={p.dataKey} className="flex items-center gap-2">
          <span style={{ color: p.color || p.fill }}>●</span>
          <span className="font-mono font-bold">{typeof p.value === "number" ? num(p.value, 1) : p.value} {p.name}</span>
        </div>
      ))}
    </div>
  )
}

export const axisTick = { fontSize: 10, fill: "#64748b", fontFamily: "JetBrains Mono" }

export function Badge({ status }) {
  const s = statusConfig[status] || statusConfig.normal
  return (
    <span className="text-xs px-2 py-0.5 font-medium" style={{ background: s.bg, color: s.color, borderRadius: "var(--radius)" }}>
      {s.label}
    </span>
  )
}

export const selectStyle = {
  background: "var(--card)",
  border: "1px solid var(--border)",
  color: "var(--foreground)",
  borderRadius: "var(--radius)",
  padding: "5px 8px",
  fontSize: 12,
}

export function Th({ children }) {
  return (
    <th className="text-left pb-2 pr-3 text-xs uppercase tracking-widest font-medium whitespace-nowrap" style={{ color: "var(--muted-foreground)" }}>
      {children}
    </th>
  )
}
