import { useState } from "react"
import { api, setToken } from "../api"

const Logo = ({ size = 18 }) => (
  <svg width={size} height={size} viewBox="0 0 18 18" fill="none">
    <rect x="2" y="2" width="6" height="6" fill="#080b11" />
    <rect x="10" y="2" width="6" height="6" fill="#080b11" opacity=".6" />
    <rect x="2" y="10" width="6" height="6" fill="#080b11" opacity=".6" />
    <rect x="10" y="10" width="6" height="6" fill="#080b11" />
  </svg>
)

const inputStyle = {
  background: "var(--card)",
  border: "1px solid var(--border)",
  color: "var(--foreground)",
  borderRadius: "var(--radius)",
  fontFamily: "inherit",
}

export default function LoginPage({ onLogin }) {
  const [email, setEmail] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError("")
    setLoading(true)
    try {
      const r = await api("/auth/login", { method: "POST", body: { email, password } })
      setToken(r.token)
      onLogin(r.user)
    } catch (err) {
      setError(err.message || "Não foi possível conectar ao servidor.")
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen flex" style={{ background: "var(--background)" }}>
      {/* Painel de marca */}
      <div
        className="hidden lg:flex flex-col justify-between w-[480px] shrink-0 p-12 relative overflow-hidden"
        style={{ background: "var(--card)", borderRight: "1px solid var(--border)" }}
      >
        <div
          className="absolute inset-0 opacity-[0.035]"
          style={{
            backgroundImage:
              "linear-gradient(var(--primary) 1px, transparent 1px), linear-gradient(90deg, var(--primary) 1px, transparent 1px)",
            backgroundSize: "40px 40px",
          }}
        />
        <div className="absolute -bottom-32 -left-32 w-96 h-96 rounded-full opacity-10 blur-3xl" style={{ background: "var(--primary)" }} />

        <div className="relative z-10">
          <div className="flex items-center gap-3 mb-16">
            <div className="w-8 h-8 rounded-sm flex items-center justify-center" style={{ background: "var(--primary)" }}>
              <Logo />
            </div>
            <span className="font-display text-sm font-semibold tracking-widest uppercase">Thermal Insight</span>
          </div>
          <h1 className="font-display text-4xl leading-tight mb-4" style={{ fontWeight: 700 }}>
            Monitoramento
            <br />
            <span style={{ color: "var(--primary)" }}>Térmico e Energético</span>
          </h1>
          <p className="text-sm leading-relaxed" style={{ color: "var(--muted-foreground)" }}>
            Plataforma restrita para identificar thermal throttling em data centers e converter a perda de desempenho
            e o consumo extra de energia em valores financeiros (R$).
          </p>
        </div>

        <div className="relative z-10 space-y-4">
          {[
            { label: "Data centers", value: "3" },
            { label: "Racks monitorados", value: "24" },
            { label: "Servidores", value: "144" },
          ].map((s) => (
            <div key={s.label} className="flex justify-between items-center py-3" style={{ borderBottom: "1px solid var(--border)" }}>
              <span className="text-xs uppercase tracking-widest" style={{ color: "var(--muted-foreground)" }}>{s.label}</span>
              <span className="font-mono text-sm font-bold" style={{ color: "var(--primary)" }}>{s.value}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Formulário */}
      <div className="flex-1 flex items-center justify-center p-8">
        <div className="w-full max-w-sm">
          <div className="flex items-center gap-3 mb-12 lg:hidden">
            <div className="w-7 h-7 rounded-sm flex items-center justify-center" style={{ background: "var(--primary)" }}>
              <Logo size={15} />
            </div>
            <span className="font-display text-sm font-semibold tracking-widest uppercase">Thermal Insight</span>
          </div>

          <div className="mb-10">
            <h2 className="font-display text-2xl font-semibold mb-2">Acesso restrito</h2>
            <p className="text-sm" style={{ color: "var(--muted-foreground)" }}>
              Insira suas credenciais corporativas para continuar.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-5">
            <div>
              <label className="block text-xs font-medium uppercase tracking-widest mb-2" style={{ color: "var(--muted-foreground)" }}>
                E-mail corporativo
              </label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="usuario@datacenter.io"
                required
                className="w-full px-4 py-3 text-sm outline-none transition-all"
                style={inputStyle}
              />
            </div>
            <div>
              <label className="block text-xs font-medium uppercase tracking-widest mb-2" style={{ color: "var(--muted-foreground)" }}>
                Senha
              </label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                required
                className="w-full px-4 py-3 text-sm outline-none transition-all"
                style={inputStyle}
              />
            </div>

            {error && (
              <div
                className="px-4 py-3 text-xs"
                style={{ background: "rgba(239,68,68,0.08)", border: "1px solid rgba(239,68,68,0.3)", color: "#f87171", borderRadius: "var(--radius)" }}
              >
                {error}
              </div>
            )}

            <button
              type="submit"
              disabled={loading}
              className="w-full py-3 text-sm font-semibold tracking-wide transition-all mt-2"
              style={{
                background: loading ? "rgba(0,200,255,0.6)" : "var(--primary)",
                color: "var(--primary-foreground)",
                borderRadius: "var(--radius)",
                border: "none",
                cursor: loading ? "not-allowed" : "pointer",
                fontFamily: "'Outfit', sans-serif",
                letterSpacing: "0.05em",
              }}
            >
              {loading ? "Autenticando..." : "Entrar"}
            </button>
          </form>

          <div className="mt-10 pt-6" style={{ borderTop: "1px solid var(--border)" }}>
            <p className="text-xs text-center" style={{ color: "var(--muted-foreground)" }}>
              Problemas de acesso? Contate <span style={{ color: "var(--primary)" }}>ti@datacenter.io</span>
            </p>
          </div>
          <div className="mt-4 text-center">
            <p className="text-xs" style={{ color: "#2a3a5c" }}>Acesso monitorado · Sessão auditada</p>
          </div>
        </div>
      </div>
    </div>
  )
}
