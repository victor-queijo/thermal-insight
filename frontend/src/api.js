import { useEffect, useRef, useState } from "react"

let token = sessionStorage.getItem("ti_token")

export const getToken = () => token
export function setToken(t) {
  token = t
  if (t) sessionStorage.setItem("ti_token", t)
  else sessionStorage.removeItem("ti_token")
}

export async function api(path, { method = "GET", body } = {}) {
  const res = await fetch("/api" + path, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: "Bearer " + token } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (res.status === 401 && path !== "/auth/login") {
    setToken(null)
    window.dispatchEvent(new Event("ti-logout"))
  }
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.error || "Erro " + res.status)
  return data
}

export function qs(params) {
  const p = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== "") p.set(k, v)
  })
  const s = p.toString()
  return s ? "?" + s : ""
}

export const downloadUrl = (params) => "/api/reports/export" + qs({ ...params, token })

/** Busca dados e refaz a busca quando os parametros mudam ou a cada refresh (LIVE). */
export function useData(path, params, refreshKey = 0) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const key = path + qs(params)
  const last = useRef(key)

  useEffect(() => {
    let alive = true
    if (last.current !== key) {
      setData(null)
      last.current = key
    }
    api(path + qs(params))
      .then((d) => { if (alive) { setData(d); setError(null) } })
      .catch((e) => { if (alive) setError(e.message) })
    return () => { alive = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, refreshKey])

  return { data, error }
}

export const brl = (v) =>
  v == null ? "—" : Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })
export const num = (v, d = 1) =>
  v == null ? "—" : Number(v).toLocaleString("pt-BR", { minimumFractionDigits: d, maximumFractionDigits: d })
