# Thermal Insight — NimbusCore Data Centers

Plataforma de monitoramento térmico e energético para data centers (UniSENAI SP — Turma ADSTB).

## Arquitetura

- **Front-end (`frontend/`)**: SPA em React + Vite + Recharts, servida em produção por Nginx com proxy reverso para `/api/`.
- **Back-end (`backend/`)**: API REST em Java + Spring Boot + Spring Data JPA + Apache POI (Excel) + OpenPDF (PDF), com suporte a **MySQL / AWS RDS MySQL** (perfil `mysql`).
- **Containerização (`docker-compose.yml`)**: builds multi-stage para back-end e front-end + serviço MySQL para testes locais.
- **CI/CD (`.github/workflows/deploy.yml`)**: validação de build (Maven + Vite), build das imagens Docker e deploy automatizado via SSH na AWS EC2.

## Credenciais de Demonstração (RBAC)

| Persona | Perfil | E-mail | Senha | Permissões |
|---|---|---|---|---|
| **Marcos Ferreira** | Gerente de Data Center (`ADMIN`) | `admin@datacenter.io` | `dc2026` | Acesso completo, edita tarifas de energia (R$/kWh) e regenera simulação |
