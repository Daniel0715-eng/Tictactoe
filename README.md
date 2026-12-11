# Little Squares

## Run locally with Docker Desktop

From the project root in PowerShell, start the full application:

```powershell
docker compose -f .\tictactoe-backend\docker-compose.yml up --build -d
```

Open [http://localhost:5173](http://localhost:5173). To stop the application:

```powershell
docker compose -f .\tictactoe-backend\docker-compose.yml down
```

The local Compose configuration reads the root `.env` file for database,
OAuth, port, and host settings. Keep Google sign-in configured there and follow
the [deployment guide](tictactoe-backend/DEPLOYMENT.md).

## Run the frontend separately

With the backend services available on ports 8081 and 8082, run:

```powershell
Set-Location .\tictactoe-frontend
npm.cmd install
npm.cmd run dev
```

The Vite development server proxies API requests to the local backend services.
