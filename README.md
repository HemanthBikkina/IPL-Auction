# GreatBidder — IPL 2027 Mock Auction & Season Simulator (Spring Boot + Thymeleaf)

## Run Locally
```bash
mvn spring-boot:run
```
Or build and run the JAR:
```bash
mvn package -DskipTests
java -jar target/ipl-auction-1.0.0.jar
```
Open `http://localhost:8080/` or `http://localhost:8080/#join/PNBSE`.

## Deploy to Cloud (Railway / Render / Fly.io)
A multi-stage `Dockerfile` is included and binds automatically to `${PORT:-8080}` with `server.forward-headers-strategy=framework` and SSE proxy keep-alives (`/api/health` for health checks).

### Railway
1. Push this folder to a GitHub repository.
2. Create a new Railway project → **Deploy from GitHub repo**.
3. Railway detects `Dockerfile`, builds the JAR, and exposes it on HTTPS automatically.

### Render (Web Service - Docker)
1. Connect your GitHub repo on Render as a **Web Service** (`Docker` runtime).
2. Set Health Check Path to `/api/health`.

