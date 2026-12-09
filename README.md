# Thermal Insight — NimbusCore Data Centers

Plataforma de monitoramento térmico e energético para data centers (UniSENAI SP — Turma ADSTB).

## Arquitetura

- **Front-end (`frontend/`)**: SPA em React 19 + Vite 6 + Tailwind CSS 4 + Recharts 3, servida em produção por Nginx com proxy reverso para `/api/`.
- **Back-end (`backend/`)**: API REST em Java 21 + Spring Boot 3.3.5 + Spring Data JPA + Apache POI (Excel) + OpenPDF (PDF), com suporte a **MySQL / AWS RDS MySQL** (perfil `mysql`) e **H2** (perfil padrão de desenvolvimento).
- **Containerização (`docker-compose.yml`)**: builds multi-stage para back-end e front-end + serviço MySQL 8.0 para testes locais.
- **CI/CD (`.github/workflows/deploy.yml`)**: validação de build (Maven + Vite), build das imagens Docker e deploy automatizado via SSH na AWS EC2.

## Execução Local com Docker Compose

```bash
cp .env.example .env
# Ajuste as senhas e variáveis no arquivo .env
docker compose up --build -d
```

- Aplicação web: `http://localhost:3000/`
- API Healthcheck: `http://localhost:8000/api/health`

## Credenciais de Demonstração (RBAC)

| Persona | Perfil | E-mail | Senha | Permissões |
|---|---|---|---|---|
| **Marcos Ferreira** | Gerente de Data Center (`ADMIN`) | `admin@datacenter.io` | `dc2026` | Acesso completo, edita tarifas de energia (R$/kWh) e regenera simulação |
| **Rodrigo Almeida** | Diretor de Operações (`DIRETOR`) | `diretor@datacenter.io` | `diretor1` | Dashboards e relatórios financeiros (R$), somente leitura nas tarifas |
| **Camila Rocha** | Analista de Infraestrutura (`ANALISTA`) | `analyst@datacenter.io` | `energy1` | Dashboards térmicos, racks, eventos de throttling e exportação técnica |
