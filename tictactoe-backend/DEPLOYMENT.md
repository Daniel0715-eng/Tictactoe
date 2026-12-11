# Run and deploy Little Squares

## Run locally with Docker

1. Install Docker Desktop. From the project root, copy `.env.example` to `.env`.
2. Set `JWT_SECRET` to a Base64-encoded random key of at least 32 bytes. Keep the same key for both backend services.
3. Optional Google SSO setup:
   - In Google Cloud Console, create a Web application OAuth client and add your app origin (`http://localhost:5173` for local Docker) to its authorized JavaScript origins. Set its client ID as `GOOGLE_CLIENT_ID`.
   - SSO automatically creates an account the first time a user signs in. It does not automatically link an existing account with the same email.
4. From the project root, run or rebuild the stack after changing OAuth settings:

   ```powershell
   docker compose --env-file .env -f tictactoe-backend/docker-compose.yml up --build
   ```

5. Open `http://localhost:5173` (or the port selected by `PORT`). To stop the stack, run `docker compose --env-file .env -f tictactoe-backend/docker-compose.yml down`.

The Compose stack contains the React frontend, separate Java authentication and game services, MySQL, and Kafka. The auth service publishes `users.registered`; the game service consumes it to create a player profile. MySQL data is stored in the `mysql_data` volume.

## Publish on the internet

This repository provides a containerized stack, but does not deploy itself to a hosting account. To make it public, use a Linux VM or container host that can run Docker Compose:

1. Point a DNS name to the host and allow inbound ports 80 and 443 in its firewall.
2. Copy the project to the host, create the root `.env` from the root `.env.example`, and set unique strong database passwords. Generate a Base64 JWT key with `node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"` and use it for `JWT_SECRET`.
3. Set `PORT=8080` and `FRONTEND_HOST=127.0.0.1` in `.env` so the app is only reachable through the local HTTPS proxy.
4. Add `https://your-domain` as an authorized JavaScript origin for the Google OAuth client. Set the Google client ID in `.env`.
5. Install Caddy on the host and configure `your-domain` to `reverse_proxy 127.0.0.1:8080`. Caddy obtains and renews the HTTPS certificate when the DNS record and firewall are correct.
6. From the project root, start the stack with `docker compose --env-file .env -f tictactoe-backend/docker-compose.yml up --build -d`. Back up the `mysql_data` volume, and keep `.env` private.

Do not expose MySQL or Kafka ports publicly. For a production deployment, use managed database/broker services or add resource limits, monitoring, and a TLS reverse proxy appropriate to your host.

## Frontend development

From `../tictactoe-frontend`, run `npm install` and `npm run dev`. The Vite dev server proxies API calls to the local auth (`8081`) and game (`8082`) services. Set `VITE_GOOGLE_CLIENT_ID` in `.env.local` and configure the matching `GOOGLE_CLIENT_ID` for the auth service.

## API summary

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/signup` | Create an email/password account |
| POST | `/api/auth/signin` | Sign in and receive a JWT |
| POST | `/api/auth/sso/google` | Validate a Google ID token and receive a JWT |
| POST | `/api/games` | Start a game (Bearer token required) |
| GET | `/api/games` | List recent games (Bearer token required) |
| POST | `/api/games/{gameId}/moves` | Play a square, numbered 0–8 from left to right and top to bottom |

Game boards are nine-character strings: `.` is empty, `X` is the player, and `O` is the computer. Game statuses are `ACTIVE`, `X_WON`, `O_WON`, and `DRAW`.
