# Run Guide

## Prerequisites
- Java 21+, Maven 3.9+, Node.js 20+, npm 10+.
- Docker Desktop or Docker Engine + Compose v2 for the full stack.

## Repository layout
The application lives in the `Insure-TechX/` folder.

## Backend (dev, H2)
```powershell
cd Insure-TechX/backend
mvn spring-boot:run
```
Swagger: http://localhost:8080/swagger-ui.html

## Frontend (dev)
```powershell
cd Insure-TechX/frontend
npm install
npm run dev
```
Open http://localhost:5173 (proxies `/api` to 8080).

## Build
- Backend: `mvn -DskipTests package` -> `Insure-TechX/backend/target/*.jar`
- Frontend: `npm run build` -> `Insure-TechX/frontend/dist`

## Docker (all-in-one)
```powershell
cd Insure-TechX
copy .env.example .env
docker compose -f docker/docker-compose.yml --env-file .env up -d --build
```
Requires Docker Desktop or Docker Engine running.

## Demo credentials
Password: `Password123!`  
Users: `superadmin, admin, manager, agent, underwriter, claims, finance, auditor, customer`
