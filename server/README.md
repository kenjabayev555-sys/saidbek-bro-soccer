# SAIDBEK BRO SOCCER — Authoritative WebSocket Multiplayer Server

This directory contains the real-time authoritative WebSocket server for **SAIDBEK BRO SOCCER**.
It requires **zero external npm dependencies** (built purely on Node.js `http`, `crypto`, and `node:test`) and implements:

- Unique 6-character room codes (`CREATE ROOM` / `JOIN ROOM`)
- Quick 1v1 matchmaking queue (`PLAY ONLINE`)
- Waiting lobby with Ready / Not Ready synchronization
- 30Hz authoritative physics loop (movement, sprinting, passing, shooting, player switching)
- Server-side goal validation and match timer (clients cannot modify scores)
- 25-second reconnection grace period with `playerToken` + `roomCode`

## Local Testing (Android Emulator + Server)

1. Start the server:
   ```bash
   cd server
   node server.js
   ```
   The server listens on port `8080` (`ws://localhost:8080`).
2. Run automated server tests:
   ```bash
   node --test server.test.js
   ```
3. In the Android emulator, the app defaults to `ws://10.0.2.2:8080`, which maps directly to `localhost:8080` on your host machine. On two physical Android phones on the same Wi-Fi, open **Settings -> Multiplayer Server URL** and set `ws://<YOUR_PC_LAN_IP>:8080`.

## Free-Tier Cloud Deployment

### Option 1: Render (Free Web Service)
1. Push the `/server` folder to a GitHub repository.
2. Create a new **Web Service** on [Render](https://render.com) pointing to `/server`:
   - **Runtime**: Node
   - **Build Command**: *(leave empty)*
   - **Start Command**: `node server.js`
3. Copy your `https://your-service.onrender.com` URL and enter `wss://your-service.onrender.com` in the game's **Settings -> Multiplayer Server URL**.
- **Hosting limits**: Render's free tier spins down after 15 minutes of inactivity (first connection takes ~30-50s to wake up) and includes 750 free instance hours/month. No credit card required.

### Option 2: Fly.io / Railway
- **Fly.io**: Supports persistent WebSockets via `fly launch` (`node server.js`). Requires a credit card on file for verification; small hobby usage stays within free allowances, or ~$1.94/month for dedicated always-on micro VMs.
- **Railway**: Offers a free trial credit ($5) and then usage-based Hobby plan ($5/month).
