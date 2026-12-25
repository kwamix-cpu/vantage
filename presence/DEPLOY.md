# Vantage check-in server

Lets every Vantage player see the grey Vantage logo on other Vantage players. Runs free on Cloudflare Workers.

## One-time setup

1. Make a free account at https://dash.cloudflare.com/sign-up
2. Install Node.js (https://nodejs.org) if you don't have it.
3. In this `presence` folder, run:

       npx wrangler login
       npx wrangler deploy

   The last line it prints is your server's address, like `https://vantage-presence.<your-name>.workers.dev`.
4. Put that address in `roles.json` at the top of the repo, under `"presence"`, and push it to main.
   Every Vantage client picks it up within 10 minutes; no new jar needed.

## What it keeps

Only Minecraft UUIDs of players who run Vantage, in memory, for 6 minutes after their last check-in.
Nothing is written to disk. The free plan allows 100,000 check-ins a day (one per player every 3 minutes).

## Staff tools (1.3.11)

Since Vantage 1.3.11 this server also runs the staff tools: sign-in with Minecraft accounts, private messages,
staff chat, popups, blocks, reports, live view, shared replays, the leaderboard, events, role permissions and the
audit log. After updating the code, deploy it again:

       cd presence
       npx wrangler deploy

Or deploy it automatically: add a repo secret called `CLOUDFLARE_API_TOKEN` (Cloudflare > My Profile > API Tokens >
Create Token > "Edit Cloudflare Workers") and the `presence` workflow deploys every change to `presence/` on main.

Sign-in uses Mojang's session server, the same check a Minecraft server makes, so no password or secret is needed.
Who is staff still comes from `roles.json`; what each staff role can do is set in game on Staff > Owner.

What it keeps, besides who's online: reports and feedback (newest 300), crash reports (newest 200), shared replays
(newest 150), staff chat (last 200 lines), the audit log (last 500 actions), blocks, the leaderboard per season, and
daily player counts. Messages wait for their player for up to 30 per player.

## Betas (1.3.15)

The newest beta's jars are kept here too (about 50 MB), and only given to signed-in owners, managers, devs and testers in
`roles.json` and the names under `"betas"` in `client.json`. Run the `release` workflow on a beta version to send one.
