# Hospital Management System V2

This repository now contains a performance-oriented monorepo bootstrap for the hospital management system v1:

- `backend/`: Spring Boot modular monolith
- `frontend/`: React + Vite staff UI
- `infra/`: local infrastructure for development

## Local development

1. Start PostgreSQL:
   `docker compose -f infra/docker-compose.yml up -d`
2. Start the backend:
   `mvn -f backend/pom.xml spring-boot:run`
3. Start the frontend:
   `npm --prefix frontend install`
   `npm --prefix frontend run dev`

## Current implementation scope

The repository includes the foundation layer and the first vertical slice:

- patient registration and search
- encounter creation and the phase-1 state flow through treatment start
- projection tables for fast read APIs
- transactional outbox and audit ledger persistence
- optimistic concurrency and idempotency plumbing
- frontend worklist, patient intake, and encounter detail flows

Later-phase modules are scaffolded but intentionally lightweight in this initial pass.

