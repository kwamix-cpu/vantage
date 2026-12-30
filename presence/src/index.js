// Vantage check-in and staff server.
//
// Check-in (every Vantage client, every 2 minutes):
// POST /sync  {"me": "<uuid>", "see": ["<uuid>", ...], "rank": {"o": "HT3", "k": {...}}, "mod": true,
//              "tok": "<session from /auth>", "name": "Steve", "v": "1.3.11", "mc": "26.2",
//              "vanish": true, "st": {"f": 12, "w": 7, "l": 5}, "fw": 1, "fl": 0, "bseen": "<id>"}
//   -> {"online": [...], "tiers": {...}, "mods": [...],
//       "self": {"tier": "HT3"|null, "hidetier": bool}, "ban": {...}|null, "inbox": [...], "bc": [...],
//       "chat": n (staff only: unread staff chat lines)}
//   Old clients send only me/see/rank/mod and get online/tiers/mods back, the same as before.
//
// Sign-in (proves you own the Minecraft account, the way a Minecraft server does, so staff tools and private
// messages can't be used by someone pretending to be you):
// POST /auth/start {"name"} -> {"sid"}; the client calls Mojang's joinServer with sid, then
// POST /auth/finish {"name", "sid"} -> {"tok", "role", "perms", "exp"}. The server asks Mojang's hasJoined.
//
// Staff tools: POST /staff {"tok", "do": "<action>", ...}. Who's staff comes from roles.json on GitHub (by the
// Mojang-checked name), and what each role can do from "perms" set by the owner here. See ACTIONS below.
//
// Players: POST /report, /reply, /replay/share, /replay/board, /chat/file (see social.js), /spectate/push (all need "tok"); POST /crash; POST /board.
//
// GET /push (a WebSocket, with the session in the "x-tok" header): the server says "now" on it when something is waiting for
// this player, like a gift or a message, and "all" when it's for everyone. The client then checks in right away.
//
// Betas: POST /beta/latest {"tok", "mc"} -> {"v", "size", "sha", "parts"} or {"none": true}, and
// POST /beta/part {"tok", "mc", "v", "i"} -> that piece of the jar. Only for signed-in staff and testers in
// roles.json and the names under "betas" in client.json. The release workflow puts them here (POST /beta/up and
// /beta/publish), proving itself with GitHub's own signed token. Only the newest beta is kept.
//
// Everything but the beta jars is kept in one Durable Object so every request sees the same data.

import { makeMore } from "./more.js";
import { makeSocial } from "./social.js";
import { OWNER_PAGE } from "./page.js";

const ONLINE_MS = 6 * 60 * 1000; // a client checks in every 2 minutes; a few missed check-ins and you drop off
const MAX_SEE = 300;
const UUID = /^[0-9a-f]{32}$/;
const TIER = /^(LT|MT|HT)[1-5]$/;
const KIT = /^[A-Z_]{1,24}$/;
const NAME = /^[A-Za-z0-9_]{1,16}$/;
const VER = /^[0-9A-Za-z.+\-]{1,40}$/;
const MAX_KITS = 24;
const TOKEN_MS = 12 * 60 * 60 * 1000;
const ROLES_URL = "https://raw.githubusercontent.com/kwamix-cpu/vantage/main/roles.json";
const CLIENT_URL = "https://raw.githubusercontent.com/kwamix-cpu/vantage/main/client.json";
const BETA_ROLES = new Set(["owner", "manager", "dev", "admin", "mod", "tester"]);
const BETA_PART = 1024 * 1024; // a stored value can be 2 MB at most
const BETA_PARTS = 60;
const GITHUB_ISS = "https://token.actions.githubusercontent.com";
const BETA_REPO = "kwamix-cpu/vantage";
const ROLE_ORDER = ["owner", "manager", "dev", "admin", "mod", "creator", "tester", "partner", "member"];
const STAFF = new Set(["owner", "manager", "dev", "admin", "mod"]);

// Every permission a role can be given. The owner always has all of them.
const PERMS = ["players", "dm", "chat", "announce", "moderate", "reports", "spectate", "replays", "push", "tiers",
  "vanish", "dashboard", "audit", "events", "board", "stats", "design", "fights"];
// Permissions added after an owner could have saved a role's list (1.3.17: the designer; 2.0.1: leaderboard fights). A list saved before has no say in them yet.
const LATER_PERMS = ["design", "fights"];
const DEFAULT_PERMS = {
  manager: PERMS.slice(),
  dev: ["players", "chat", "reports", "spectate", "replays", "vanish", "dashboard", "audit", "fights"],
  admin: ["players", "dm", "chat", "announce", "moderate", "reports", "spectate", "replays", "vanish", "dashboard", "audit", "fights"],
  mod: ["players", "dm", "chat", "moderate", "reports", "replays", "vanish", "fights"],
};

function cleanRank(r) {
  if (!r || typeof r !== "object") return null;
  const out = { k: {} };
  if (typeof r.o === "string" && TIER.test(r.o)) out.o = r.o;
  let n = 0;
  if (r.k && typeof r.k === "object") {
    for (const [kit, tier] of Object.entries(r.k)) {
      if (n >= MAX_KITS) break;
      if (KIT.test(kit) && typeof tier === "string" && TIER.test(tier)) {
        out.k[kit] = tier;
        n++;
      }
    }
  }
  return out.o || n > 0 ? out : null;
}

function clean(id) {
  if (typeof id !== "string") return null;
  const s = id.toLowerCase().replace(/-/g, "");
  return UUID.test(s) ? s : null;
}

function text(s, max) {
  if (typeof s !== "string") return "";
  return s.replace(/[\u0000-\u001f\u00a7]/g, " ").trim().slice(0, max);
}

function int(n, lo, hi) {
  n = Math.floor(Number(n));
  return Number.isFinite(n) ? Math.max(lo, Math.min(hi, n)) : lo;
}

function b64(s) {
  if (typeof s !== "string") throw new Error("not base64");
  const bin = atob(s);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

// Mojang's player certificate keys (api.minecraftservices.com/publickeys), used when that can't be fetched.
const MOJANG_PLAYER_KEYS = ["MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAylB4B6m5lz7jwrcFz6Fd/fnfUhcvlxsTSn5kIK/2aGG1C3kMy4VjhwlxF6BFUSnfxhNswPjh3ZitkBxEAFY25uzkJFRwHwVA9mdwjashXILtR6OqdLXXFVyUPIURLOSWqGNBtb08EN5fMnG8iFLgEJIBMxs9BvF3s3/FhuHyPKiVTZmXY0WY4ZyYqvoKR+XjaTRPPvBsDa4WI2u1zxXMeHlodT3lnCzVvyOYBLXL6CJgByuOxccJ8hnXfF9yY4F0aeL080Jz/3+EBNG8RO4ByhtBf4Ny8NQ6stWsjfeUIvH7bU/4zCYcYOq4WrInXHqS8qruDmIl7P5XXGcabuzQstPf/h2CRAUpP/PlHXcMlvewjmGU6MfDK+lifScNYwjPxRo4nKTGFZf/0aqHCh/EAsQyLKrOIYRE0lDG3bzBh8ogIMLAugsAfBb6M3mqCqKaTMAf/VAjh5FFJnjS+7bE+bZEV0qwax1CEoPPJL1fIQjOS8zj086gjpGRCtSy9+bTPTfTR/SJ+VUB5G2IeCItkNHpJX2ygojFZ9n5Fnj7R9ZnOM+L8nyIjPu3aePvtcrXlyLhH/hvOfIOjPxOlqW+O5QwSFP4OEcyLAUgDdUgyW36Z5mB285uKW/ighzZsOTevVUG2QwDItObIV6i8RCxFbN2oDHyPaO5j1tTaBNyVt8CAwEAAQ==", "MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAt4t9NPuu7cktclnaH7eZj0omkLcJHeLz5MKsyJEntHZ0INtuBjSSul3Pp3pBeJN8k3ADdcdBLUN90bcAi7WsQqTx3Ft363q3W7TbM8j2iTEdp/0uVspoRt/DP1tkaWFs/w2WwUv9jbVoBUzfUc4pSTIxRwdjmqjZQfvjwKNDbOx3IhP2H0WXodbISejPi1wBZqNW4m1rnZAXp/EpUguxA8mobCa4vUCBkyFDyXdl69/wUSJHyCPmgcMJ364OlAhIqtwVPShBZObvrK/f0BYk6ShJD3N7TFDatSYsIIdcTKRknaIm91s+EsMrdB9U4Yw+ZJ/pyCB4S3vk8zfDCnb0DWIxYH3/EMzaxl77djmTmMzi/JDITup5z3jfWtRZmrAhU2/+W5IO5hEpo3/bCS9PXIY5xb41Lmp2ZO8dXKtyD66Chchy0W129n8vPl2GIruOdrxsjZAHnneyAb9jm0uaGaphwnEnuecX/qgHY6ZMtayvLLsPst8PO6R1vufMy8WqjK+j7LnC1krL7CPDg0NEhyQTmw5l+NCNjSlvB1juM9V4PARg0bYCOkGXm7ydRCjSSH8CJXZpwnd5cBB5WKAX3KPzutRgMi/LFwNSMZzFuUyXaYOZPpD259yqph1LmGqegEdDriACVU+dVEONFMm8eIuBofe7ljmsAFKW9BINwK0CAwEAAQ=="];

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store" },
  });
}

function jarKeys(b) {
  return Object.entries(b.jars).flatMap(([mc, j]) => Array.from({ length: j.parts }, (_, i) => "jar:" + b.v + ":" + mc + ":" + i));
}

function rid() {
  const b = new Uint8Array(16);
  crypto.getRandomValues(b);
  return [...b].map((x) => x.toString(16).padStart(2, "0")).join("");
}

function day(t) {
  return new Date(t).toISOString().slice(0, 10);
}

function b64url(s) {
  return b64(s.replace(/-/g, "+").replace(/_/g, "/"));
}

// Is this request from the repo's own release workflow, started by hand? GitHub signs a short-lived token for the run
// that says which repo and workflow it is; nobody else can make one.
async function fromReleaseWorkflow(request) {
  try {
    const jwt = (request.headers.get("authorization") || "").replace(/^Bearer /, "").split(".");
    if (jwt.length !== 3) return false;
    const read = (s) => JSON.parse(new TextDecoder().decode(b64url(s)));
    const head = read(jwt[0]), c = read(jwt[1]), now = Date.now() / 1000;
    if (head.alg !== "RS256" || c.iss !== GITHUB_ISS || c.aud !== "vantage-presence" || !(c.exp > now) || c.nbf > now + 60) return false;
    if (String(c.repository).toLowerCase() !== BETA_REPO || c.event_name !== "workflow_dispatch") return false;
    if (!String(c.workflow_ref).toLowerCase().startsWith(BETA_REPO + "/.github/workflows/release.yml@")) return false;
    const res = await fetch(GITHUB_ISS + "/.well-known/jwks", { headers: { "User-Agent": "Vantage" } });
    const jwk = (await res.json()).keys.find((k) => k.kid === head.kid);
    if (!jwk) return false;
    const key = await crypto.subtle.importKey("jwk", { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256" },
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
    return await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64url(jwt[2]), new TextEncoder().encode(jwt[0] + "." + jwt[1]));
  } catch {
    return false;
  }
}

// The id a server without Mojang accounts gives this name: Java's UUID.nameUUIDFromBytes("OfflinePlayer:" + name)
async function offlineId(name) {
  const h = [...new Uint8Array(await crypto.subtle.digest("MD5", new TextEncoder().encode("OfflinePlayer:" + name)))];
  h[6] = (h[6] & 0x0f) | 0x30;
  h[8] = (h[8] & 0x3f) | 0x80;
  return h.map((b) => b.toString(16).padStart(2, "0")).join("");
}

// The beta jars live in a Durable Object of their own, so a download never slows check-ins down.
async function beta(request, env, url) {
  if (request.method !== "POST") return json({ error: "POST only" }, 405);
  const len = Number(request.headers.get("content-length") || 0);
  const jars = env.PRESENCE.get(env.PRESENCE.idFromName("betas"));
  if (url.pathname === "/beta/up" || url.pathname === "/beta/publish") {
    if (!(await fromReleaseWorkflow(request))) return json({ error: "only the release workflow can do this" }, 403);
    if (!len || len > BETA_PART) return json({ error: "bad size" }, 413);
    return jars.fetch(new Request(url, { method: "POST", body: await request.arrayBuffer() }));
  }
  if (len > 4000) return json({ error: "too big" }, 413);
  const body = await request.text();
  const send = { method: "POST", headers: { "content-type": "application/json" }, body };
  const ok = await env.PRESENCE.get(env.PRESENCE.idFromName("global")).fetch("https://presence/beta/allowed", send);
  if (!ok.ok) return ok;
  return jars.fetch(url.toString(), send);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === "/owner") return new Response(OWNER_PAGE, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store",
      "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'", "referrer-policy": "no-referrer" } });
    if (url.pathname === "/") return new Response("Vantage check-in server", { status: 200 });
    if (["/beta/latest", "/beta/part", "/beta/up", "/beta/publish"].includes(url.pathname)) return beta(request, env, url);
    if (url.pathname === "/push") {
      if (request.headers.get("upgrade") !== "websocket" || !request.headers.get("x-tok")) return json({ error: "not a push connection" }, 426);
      return env.PRESENCE.get(env.PRESENCE.idFromName("global")).fetch(request);
    }
    const paths = ["/sync", "/auth/start", "/auth/finish", "/auth/key", "/staff", "/report", "/reply", "/crash", "/board",
      "/replay/share", "/replay/board", "/chat/file", "/spectate/push", "/live", "/do", "/web/login"];
    if (!paths.includes(url.pathname)) return json({ error: "not found" }, 404);
    if (request.method !== "POST") return json({ error: "POST only" }, 405);
    const len = Number(request.headers.get("content-length") || 0);
    const cap = ["/replay/share", "/replay/board", "/chat/file"].includes(url.pathname) ? 1_500_000 : url.pathname === "/staff" ? 1_700_000 : 40_000;
    if (len > cap) return json({ error: "too big" }, 413);
    const stub = env.PRESENCE.get(env.PRESENCE.idFromName("global"));
    return stub.fetch(request);
  },
};

// Cloudflare unloads a Durable Object after a minute or two with no requests. Who's online is also kept in the
// object's storage (written at most once a minute per player) and read back when it starts up again.
const PERSIST_MS = 60 * 1000;

export class Presence {
  constructor(state, env) {
    this.state = state;
    this.storage = state.storage;
    this.env = env;
    this.seen = new Map(); // uuid -> last check-in time
    this.ranks = new Map(); // uuid -> shared tiers
    this.mods = new Set(); // uuids with Mod Mode on
    this.info = new Map(); // uuid -> {n, v, mc, st, van}
    this.alias = new Map(); // uuid on a server without Mojang accounts -> the player's real one, from their last check-in
    this.saved = new Map(); // uuid -> value as last written to storage
    this.lastSweep = 0;
    this.ready = null;
    this.tokens = new Map(); // token -> {u, n, exp}
    this.challenges = new Map(); // sid -> {n, exp}
    this.roles = { at: 0, byName: new Map() };
    this.boardCache = new Map(); // key -> {at, rows}
    this.todaySeen = new Set();
    this.today = "";
  }

  load() {
    if (!this.ready) {
      this.ready = (async () => {
        const now = Date.now();
        const all = await this.storage.list({ prefix: "p:" });
        const stale = [];
        for (const [key, v] of all) {
          const id = key.slice(2);
          if (!v || typeof v.t !== "number" || now - v.t > ONLINE_MS) {
            stale.push(key);
            if (v) await this.lastSeen(id, v.t, v.i);
            continue;
          }
          this.seen.set(id, v.t);
          if (v.r) this.ranks.set(id, v.r);
          if (v.m) this.mods.add(id);
          if (v.i) this.info.set(id, v.i);
          this.saved.set(id, v);
        }
        for (let i = 0; i < stale.length; i += 128) await this.storage.delete(stale.slice(i, i + 128));
        const toks = await this.storage.list({ prefix: "tok:" });
        const old = [];
        for (const [key, v] of toks) {
          if (!v || v.exp < now) old.push(key);
          else this.tokens.set(key.slice(4), v);
        }
        for (let i = 0; i < old.length; i += 128) await this.storage.delete(old.slice(i, i + 128));
        this.cfg = (await this.storage.get("cfg")) || {};
        await this.loadMore();
        this.bans = new Map(Object.entries((await this.storage.get("bans")) || {}));
      })();
    }
    return this.ready;
  }

  // ------------------------------------------------------------------ roles and permissions

  async rolesNow() {
    const now = Date.now();
    if (now - this.roles.at < 60_000 && this.roles.byName.size) return this.roles.byName;
    try {
      const res = await fetch(ROLES_URL + "?t=" + Math.floor(now / 60000), { headers: { "User-Agent": "Vantage" } });
      if (res.ok) {
        const j = await res.json();
        const m = new Map();
        for (let i = ROLE_ORDER.length - 1; i >= 0; i--) {
          const list = j[ROLE_ORDER[i]];
          if (Array.isArray(list)) for (const n of list) if (typeof n === "string") m.set(n.trim().toLowerCase(), ROLE_ORDER[i]);
        }
        this.roles = { at: now, byName: m };
      }
    } catch {}
    return this.roles.byName;
  }

  async roleOf(name) {
    if (!name) return "member";
    return (await this.rolesNow()).get(name.toLowerCase()) || "member";
  }

  permsFor(role) {
    if (role === "owner") return PERMS.concat(["owner"]);
    if (!STAFF.has(role)) return [];
    let set = (this.cfg.perms && this.cfg.perms[role]) || DEFAULT_PERMS[role] || [];
    if (this.cfg.perms && this.cfg.perms[role]) {
      const seen = (this.cfg.permSeen && this.cfg.permSeen[role]) || [];
      set = set.concat(LATER_PERMS.filter((p) => !seen.includes(p) && !set.includes(p) && (DEFAULT_PERMS[role] || []).includes(p)));
    }
    return set.filter((p) => PERMS.includes(p));
  }

  async saveCfg() {
    await this.storage.put("cfg", this.cfg);
  }

  async saveBans() {
    await this.storage.put("bans", Object.fromEntries(this.bans));
  }

  async who(tok) {
    if (typeof tok !== "string") return null;
    const t = this.tokens.get(tok);
    if (!t || t.exp < Date.now()) return null;
    if (t.member) return { u: t.u, n: t.n, role: "member", perms: [], staff: false };
    return Object.assign({ u: t.u, n: t.n }, this.applyRole(t.u, t.n, await this.roleOf(t.n)));
  }

  banOf(u) {
    const b = this.bans.get(u);
    if (!b) return null;
    if (b.until && b.until < Date.now()) return null;
    return b;
  }

  // ------------------------------------------------------------------ requests

  async fetch(request) {
    const at = new URL(request.url);
    if (at.pathname === "/beta/up") return this.betaUp(at.searchParams, await request.arrayBuffer());
    if (at.pathname === "/push") return this.push(request);
    let body;
    try {
      body = await request.json();
    } catch {
      return json({ error: "bad json" }, 400);
    }
    if (!body || typeof body !== "object") return json({ error: "bad json" }, 400);
    const path = at.pathname;
    if (path === "/beta/publish") return this.betaPublish(body);
    if (path === "/beta/latest") return this.betaLatest(body);
    if (path === "/beta/part") return this.betaPart(body);
    if (path === "/beta/info") return this.betaInfo();
    if (path === "/beta/pull") return this.betaPull(body);
    await this.load();
    await this.countHit(false);
    try {
      switch (path) {
        case "/sync": return await this.sync(body);
        case "/beta/allowed": return await this.betaAllowed(body);
        case "/auth/start": return await this.authStart(body);
        case "/auth/finish": return await this.authFinish(body);
        case "/auth/key": return await this.authKey(body);
        case "/staff": return await this.staff(body);
        case "/report": return await this.report(body);
        case "/reply": return await this.reply(body);
        case "/crash": return await this.crash(body);
        case "/board": return await this.board(body);
        case "/replay/share": return await this.shareReplay(body);
        case "/replay/board": return await this.boardFight(body);
        case "/chat/file": return await this.chatFile(body);
        case "/spectate/push": return await this.spectatePush(body);
        case "/live": return await this.live(body);
        case "/do": return await this.doPlayer(body);
        case "/web/login": return await this.webLogin(body);
      }
    } catch (e) {
      await this.countHit(true);
      return json({ error: "server error: " + (e && e.message ? e.message : e) }, 500);
    }
    return json({ error: "not found" }, 404);
  }

  // ------------------------------------------------------------------ betas

  async betaNames() {
    const now = Date.now();
    if (this.betas && now - this.betas.at < 60_000) return this.betas.names;
    try {
      const res = await fetch(CLIENT_URL + "?b=" + Math.floor(now / 60000), { headers: { "User-Agent": "Vantage" } });
      if (res.ok) {
        const all = await res.json(), list = all.betas;
        await this.keepGifts(all);
        this.betas = { at: now, names: new Set((Array.isArray(list) ? list : []).filter((n) => typeof n === "string").map((n) => n.trim().toLowerCase())) };
      }
    } catch {}
    return this.betas ? this.betas.names : new Set();
  }

  /** Cosmetics given out in client.json ("cosmetics" by name, and the "giveaway"): the owner's capes and themes are handed out here. */
  async keepGifts(all) {
    const items = (l) => (Array.isArray(l) ? l : []).filter((x) => typeof x === "string").map((x) => x.toLowerCase());
    const names = {}, g = all.giveaway && typeof all.giveaway === "object" ? all.giveaway : null;
    for (const [n, l] of Object.entries(all.cosmetics && typeof all.cosmetics === "object" ? all.cosmetics : {})) names[n.toLowerCase()] = items(l);
    const gifts = { names, everyone: g ? items(g.items) : [], until: g && Number(g.until) || 0 };
    if (JSON.stringify(gifts) === JSON.stringify(this.cfg.gifts || { names: {}, everyone: [], until: 0 })) return;
    this.cfg.gifts = gifts;
    await this.changed();   // everyone asks again for what they have
  }

  async betaAllowed(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in first" }, 401);
    if (this.tokens.get(body.tok).member) return json({ error: "your account's name couldn't be checked, try again later" }, 403);
    const ok = !this.banOf(a.u) && (BETA_ROLES.has(a.role) || (await this.betaNames()).has(a.n.toLowerCase()));
    return ok ? json({ ok: true }) : json({ error: "betas are only for Vantage testers" }, 403);
  }

  async betaUp(q, data) {
    const v = q.get("v") || "", mc = q.get("mc") || "", i = Number(q.get("i"));
    if (!VER.test(v) || !VER.test(mc) || !Number.isInteger(i) || i < 0 || i >= BETA_PARTS) return json({ error: "bad part" }, 400);
    await this.storage.put("jar:" + v + ":" + mc + ":" + i, new Uint8Array(data));
    return json({ ok: true });
  }

  // {"v", "notes", "jars": {"26.2": {"size", "sha", "parts"}}}: from now on this is the beta; the one before it is kept, older ones deleted
  async betaPublish(body) {
    if (typeof body.v !== "string" || !VER.test(body.v) || !body.jars || typeof body.jars !== "object") return json({ error: "bad beta" }, 400);
    const keep = new Set();
    for (const [mc, j] of Object.entries(body.jars)) {
      for (let i = 0; i < j.parts; i++) {
        const k = "jar:" + body.v + ":" + mc + ":" + i;
        if (!(await this.storage.get(k))) return json({ error: "missing part " + i + " for " + mc }, 400);
        keep.add(k);
      }
    }
    if (!keep.size) return json({ error: "no jars" }, 400);
    // the beta before this one stays too, so the owner can pull a bad one back
    const now = await this.storage.get("beta");
    const prev = now && now.v !== body.v ? now : (await this.storage.get("betaprev")) || null;
    if (prev) for (const [mc, j] of Object.entries(prev.jars)) for (let i = 0; i < j.parts; i++) keep.add("jar:" + prev.v + ":" + mc + ":" + i);
    const was = (await this.storage.get("betas")) || (now ? jarKeys(now) : []);
    await this.storage.put("beta", { v: body.v, jars: body.jars, notes: typeof body.notes === "string" ? body.notes.slice(0, 4000) : "" });
    if (prev) await this.storage.put("betaprev", prev);
    await this.storage.put("betapulled", ((await this.storage.get("betapulled")) || []).filter((v) => v !== body.v));
    await this.storage.put("betas", [...keep]);
    const old = was.filter((k) => !keep.has(k));
    for (let i = 0; i < old.length; i += 128) await this.storage.delete(old.slice(i, i + 128));
    return json({ ok: true, v: body.v });
  }

  async betaLatest(body) {
    const b = await this.storage.get("beta");
    const j = b && Object.hasOwn(b.jars, body.mc) ? b.jars[body.mc] : null;
    const pulled = (await this.storage.get("betapulled")) || [];
    return json(j ? { v: b.v, size: j.size, sha: j.sha, parts: j.parts, notes: b.notes || "", pulled } : { none: true, pulled });
  }

  async betaInfo() {
    const b = await this.storage.get("beta"), p = await this.storage.get("betaprev");
    return json({ v: b ? b.v : null, prev: p ? p.v : null, pulled: (await this.storage.get("betapulled")) || [] });
  }

  // The owner takes the newest beta back: testers get the one before it again, or the last full release
  async betaPull(body) {
    const b = await this.storage.get("beta"), p = await this.storage.get("betaprev");
    if (!b || b.v !== body.v) return json({ error: "that isn't the newest beta" });
    if (p) await this.storage.put("beta", p); else await this.storage.delete("beta");
    await this.storage.delete("betaprev");
    await this.storage.put("betapulled", ((await this.storage.get("betapulled")) || []).concat([b.v]).slice(-20));
    await this.storage.delete(jarKeys(b));
    await this.storage.put("betas", p ? jarKeys(p) : []);
    return json({ ok: true, now: p ? p.v : null });
  }

  async betaPart(body) {
    const b = await this.storage.get("beta");
    const data = b && b.v === body.v && Number.isInteger(body.i) ? await this.storage.get("jar:" + b.v + ":" + body.mc + ":" + body.i) : null;
    if (!data) return json({ error: "that beta isn't here any more, check again" }, 404);
    return new Response(data, { headers: { "content-type": "application/octet-stream", "cache-control": "no-store" } });
  }

  // ------------------------------------------------------------------ sign-in

  async authStart(body) {
    const name = typeof body.name === "string" && NAME.test(body.name) ? body.name : null;
    if (!name) return json({ error: "bad name" }, 400);
    const now = Date.now();
    for (const [k, v] of this.challenges) if (v.exp < now) this.challenges.delete(k);
    if (this.challenges.size > 5000) return json({ error: "busy" }, 429);
    const sid = rid().slice(0, 30);
    this.challenges.set(sid, { n: name, exp: now + 2 * 60 * 1000 });
    return json({ sid });
  }

  async authFinish(body) {
    const sid = typeof body.sid === "string" ? body.sid : "";
    const c = this.challenges.get(sid);
    this.challenges.delete(sid);
    if (!c || c.exp < Date.now() || c.n !== body.name) return json({ error: "expired, try again" }, 400);
    const res = await fetch("https://sessionserver.mojang.com/session/minecraft/hasJoined?username="
      + encodeURIComponent(c.n) + "&serverId=" + encodeURIComponent(sid), { headers: { "User-Agent": "Vantage" } });
    if (res.status !== 200) {
      const why = res.status === 204 ? "Mojang has no record of this game joining (is the account signed in to Minecraft?)"
        : "Mojang's session server answered " + res.status + " to the check-in server";
      return json({ error: why }, 403);
    }
    const p = await res.json();
    const u = clean(p && p.id);
    if (!u || typeof p.name !== "string") return json({ error: "Mojang didn't confirm the account" }, 403);
    return this.issue(u, p.name, false, body.pc);
  }

  // Sign-in with the game's chat signing key (Mojang blocks Cloudflare from its hasJoined check, so this is the
  // main way). Every signed-in Minecraft client has a key pair; Mojang signs its public key together with the
  // account's UUID. The client signs our code with the private key, and we check both signatures here, with
  // Mojang's published keys. The account's current name then comes from Mojang's profile API, or from "ids" in
  // roles.json ({"Name": "uuid"}) when that can't be reached.
  async mojangKeys() {
    const now = Date.now();
    if (this.pk && now - this.pk.at < 6 * 3600 * 1000) return this.pk.keys;
    let keys = null;
    try {
      const res = await fetch("https://api.minecraftservices.com/publickeys", { headers: { "User-Agent": "Vantage" } });
      if (res.ok) {
        const j = await res.json();
        keys = (j.playerCertificateKeys || []).map((k) => k.publicKey).filter((k) => typeof k === "string");
      }
    } catch {}
    if (!keys || !keys.length) keys = MOJANG_PLAYER_KEYS;
    this.pk = { at: now, keys };
    return keys;
  }

  async nameOf(u) {
    const tries = [
      "https://api.minecraftservices.com/minecraft/profile/lookup/" + u,
      "https://sessionserver.mojang.com/session/minecraft/profile/" + u,
    ];
    for (const url of tries) {
      try {
        const res = await fetch(url, { headers: { "User-Agent": "Vantage" } });
        if (res.status === 200) {
          const p = await res.json();
          if (p && typeof p.name === "string" && clean(p.id) === u) {
            await this.storage.put("nmu:" + u, p.name);
            return p.name;
          }
        }
      } catch {}
    }
    return (await this.storage.get("nmu:" + u)) || null;
  }

  async idsInRoles() {
    const now = Date.now();
    if (this.ids && now - this.ids.at < 60_000) return this.ids.m;
    const m = new Map();
    try {
      const res = await fetch(ROLES_URL + "?i=" + Math.floor(now / 60000), { headers: { "User-Agent": "Vantage" } });
      if (res.ok) {
        const j = await res.json();
        if (j.ids && typeof j.ids === "object") for (const [n, id] of Object.entries(j.ids)) { const c = clean(id); if (c) m.set(c, n); }
      }
    } catch {}
    this.ids = { at: now, m };
    return m;
  }

  async authKey(body) {
    const sid = typeof body.sid === "string" ? body.sid : "";
    const c = this.challenges.get(sid);
    this.challenges.delete(sid);
    if (!c || c.exp < Date.now()) return json({ error: "expired, try again" }, 400);
    const u = clean(body.uuid);
    const exp = Number(body.exp);
    if (!u || !Number.isFinite(exp) || exp < Date.now()) return json({ error: "your game's signing key ran out: restart Minecraft" }, 400);
    let pub, ksig, sig;
    try {
      pub = b64(body.pub);
      ksig = b64(body.ksig);
      sig = b64(body.sig);
    } catch {
      return json({ error: "bad key" }, 400);
    }
    // 1. Mojang signed: uuid (16 bytes) + expiry (8 bytes, ms) + the public key, SHA1withRSA
    const payload = new Uint8Array(24 + pub.length);
    const dv = new DataView(payload.buffer);
    for (let i = 0; i < 16; i++) payload[i] = parseInt(u.substr(i * 2, 2), 16);
    dv.setBigInt64(16, BigInt(Math.floor(exp)));
    payload.set(pub, 24);
    let mojangOk = false;
    for (const k of await this.mojangKeys()) {
      try {
        const key = await crypto.subtle.importKey("spki", b64(k), { name: "RSASSA-PKCS1-v1_5", hash: "SHA-1" }, false, ["verify"]);
        if (await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, ksig, payload)) { mojangOk = true; break; }
      } catch {}
    }
    if (!mojangOk) return json({ error: "Mojang's signature on your game key didn't check out" }, 403);
    // 2. the client signed our code with the matching private key, SHA256withRSA
    try {
      const key = await crypto.subtle.importKey("spki", pub, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
      if (!(await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, sig, new TextEncoder().encode("vantage-sign-in:" + sid)))) {
        return json({ error: "the sign-in signature didn't check out" }, 403);
      }
    } catch {
      return json({ error: "bad key" }, 400);
    }
    // 3. the account's name
    let name = await this.nameOf(u);
    if (!name) name = (await this.idsInRoles()).get(u) || null;
    if (!name) {
      // the account is real, but its name can't be confirmed: a plain member, no staff tools
      name = c.n;
      return this.issue(u, name, true, body.pc);
    }
    return this.issue(u, name, false, body.pc);
  }

  async issue(u, name, unverifiedName, pc) {
    const tok = rid() + rid();
    const exp = Date.now() + TOKEN_MS;
    const v = { u, n: name, exp };
    if (unverifiedName) v.member = true;
    this.tokens.set(tok, v);
    await this.storage.put("tok:" + tok, v);
    if (!unverifiedName) await this.storage.put("nm:" + name.toLowerCase(), u);
    if (!(await this.storage.get("first:" + u))) await this.storage.put("first:" + u, Date.now());
    const listed = unverifiedName ? "member" : await this.roleOf(name);
    if (!unverifiedName) await this.signedIn(u, name, listed, pc);
    const now = unverifiedName ? { role: "member", perms: [], staff: false } : this.applyRole(u, name, listed);
    return json({ tok, exp, role: now.role, perms: now.perms, staff: now.staff, name, uuid: u,
      note: unverifiedName ? "signed in, but Mojang's name lookup couldn't be reached, so staff tools are off" : undefined });
  }

  // ------------------------------------------------------------------ check-in

  /** Verified players have a check mark on their logo and a cape that waves. */
  isVerified(name) { return !!name && this.cols.verified.some((v) => v.name.toLowerCase() === name.toLowerCase()); }

  async sync(body) {
    const now = Date.now();
    const auth = await this.who(body.tok);
    const me = auth ? auth.u : clean(body.me);
    if (!me) return json({ error: "bad uuid" }, 400);
    const ban = this.banOf(me);
    this.seen.set(me, now);
    this.betaNames().catch(() => {});   // looks at client.json once a minute, beside this
    const rank = cleanRank(body.rank);
    if (rank) this.ranks.set(me, rank);
    else this.ranks.delete(me);
    // Mod Mode and vanish need a signed-in staff account once the client can sign in; old clients still send "mod"
    const staffOk = auth ? auth.staff : true;
    const mod = body.mod === true && staffOk;
    if (mod) this.mods.add(me);
    else this.mods.delete(me);
    const info = {};
    if (auth) info.n = auth.n;
    else if (typeof body.name === "string" && NAME.test(body.name)) info.n = body.name;
    if (typeof body.v === "string" && VER.test(body.v)) info.v = body.v;
    if (typeof body.mc === "string" && VER.test(body.mc)) info.mc = body.mc;
    if (auth && body.vanish === true && auth.perms.includes("vanish")) info.van = true;
    if (auth) info.ok = true;
    if (body.st && typeof body.st === "object") info.st = { f: int(body.st.f, 0, 1e6), w: int(body.st.w, 0, 1e6), l: int(body.st.l, 0, 1e6) };
    // what friends may see: 0 nothing, 1 that you're online, 2 your server too
    if (auth) {
      info.fs = int(body.fs, 0, 2);
      if (info.fs === 2) info.srv = text(body.srv, 80);
      await this.noteVersion(auth, info);
    }
    const viewer = await this.viewer(auth, info.mc);
    // without signing in (some mods take away the key it needs) you can still wear what's open to everyone
    if (typeof body.cape === "string" && body.cape && (await this.wearable(auth, viewer)).has(body.cape)) info.cape = body.cape;
    if (auth && body.wave === true && info.cape) info.wave = true;   // it only counts while they're verified
    if (typeof body.wings === "string" && body.wings && (await this.wearable(auth, viewer, "wings")).has(body.wings)) info.wings = body.wings;
    this.info.set(me, info);
    // a server without Mojang accounts gives everyone another id (version 3, made from the name): that's the one players there ask about
    const there = auth ? clean(body.me) : null;
    // only their own: anyone can work out the one of another player and would show up as them
    if (there && there !== me && there[12] === "3" && there === (await offlineId(auth.n))) this.alias.set(there, me);

    const was = this.saved.get(me);
    const rankJson = rank ? JSON.stringify(rank) : null;
    const infoJson = JSON.stringify(info);
    if (!was || now - was.t > PERSIST_MS || (was.r ? JSON.stringify(was.r) : null) !== rankJson || !!was.m !== mod
        || JSON.stringify(was.i || {}) !== infoJson) {
      const v = rank ? { t: now, r: rank } : { t: now };
      if (mod) v.m = true;
      v.i = info;
      this.saved.set(me, v);
      await this.storage.put("p:" + me, v);
    }
    await this.countDay(me, info, now);

    // wins and losses since the last check-in, for the leaderboard (signed-in players only)
    if (auth && !ban && !info.van && (body.fw || body.fl)) await this.addScore(auth, int(body.fw, 0, 20), int(body.fl, 0, 20), rank, now);

    if (now - this.lastSweep > 60000) await this.sweep(now);

    const online = [];
    const tiers = {};
    const mods = [];
    const clans = {}, capes = {}, wings = {}, looks = {}, waves = [];
    const see = Array.isArray(body.see) ? body.see.slice(0, MAX_SEE) : [];
    const ov = this.cfg.overrides || {};
    const hide = this.cfg.hidetier || {};
    for (const raw of see) {
      const asked = clean(raw);
      if (!asked) continue;
      const id = this.alias.get(asked) || asked;
      const t = this.seen.get(id);
      if (t === undefined || now - t > ONLINE_MS) continue;
      const inf = this.info.get(id);
      if (inf && inf.van) continue; // vanished staff: no logo, no tier, no tag
      const b = this.banOf(id);
      if (b && b.scope !== "board") continue; // blocked from online features
      online.push(asked);
      let r = this.ranks.get(id);
      if (hide[id]) r = null;
      if (ov[id]) r = Object.assign({ k: {} }, r || {}, { o: ov[id].tier });
      if (r) tiers[asked] = r;
      if (this.mods.has(id)) mods.push(asked);
      if (inf && inf.cape) {
        capes[asked] = inf.cape;
        if (inf.wave && this.isVerified(inf.n)) waves.push(asked);
        // an unreleased cape isn't in what players get from /live, so how it looks goes along while someone near them wears it
        const c = this.cols.capes.find((x) => x.id === inf.cape);
        if (c && c.hid) looks[c.id] = c;
      }
      if (inf && inf.wings) {
        wings[asked] = inf.wings;
        const w = this.cols.wings.find((x) => x.id === inf.wings);
        if (w && w.hid) looks[w.id] = w;
      }
      if (this.clanTags.has(id)) clans[asked] = this.clanTags.get(id);
    }
    const out = { online, tiers, mods, clans, capes, wings, looks, waves, lv: this.cfg.lv || 0 };
    out.self = { tier: ov[me] ? ov[me].tier : null, hidetier: !!hide[me] };
    if (ban) out.ban = { scope: ban.scope, reason: ban.reason || "", until: ban.until || 0 };
    // broadcasts (popups to everyone) the client hasn't shown yet
    const bc = (this.cfg.bc || []).filter((b) => (!b.until || b.until > now) && (!b.from || b.from <= now) && this.fits(b.who, viewer));
    if (bc.length) out.bc = bc.slice(-5);
    // config pushed to everyone
    if (this.cfg.pushAll && this.fits(this.cfg.pushAll.who, viewer)) out.pushAll = this.cfg.pushAll;
    if (auth) {
      const inbox = (await this.storage.get("in:" + me)) || [];
      if (inbox.length) {
        out.inbox = inbox;
        await this.storage.delete("in:" + me);
      }
      if (await this.storage.get("fresh:" + me)) {   // what they own changed
        out.fresh = true;
        await this.storage.delete("fresh:" + me);
      }
      if (await this.storage.get("pm:" + me)) out.party = true;
      if (await this.storage.get("cn:" + me)) out.msg = true;   // new chat lines while their game had no open line
      if (body.fw > 0 && !ban && !info.van && (await this.reviewed(me))) out.keep = true;   // staff may want to watch the wins just sent
      out.staff = auth.staff;
      if (auth.out) out.out = auth.out;
      if (auth.staff && auth.perms.includes("chat")) {
        const chat = (await this.storage.get("chat")) || [];
        out.chat = chat.length ? chat[chat.length - 1].id : 0;
      }
      out.role = auth.role;
      out.perms = auth.perms;
    }
    return json(out);
  }

  async sweep(now) {
    const gone = [];
    for (const [id, t] of this.seen) if (now - t > ONLINE_MS) {
      await this.lastSeen(id, t, this.info.get(id));
      this.seen.delete(id);
      this.ranks.delete(id);
      this.mods.delete(id);
      this.info.delete(id);
      if (this.saved.delete(id)) gone.push("p:" + id);
    }
    for (const [there, id] of this.alias) if (!this.seen.has(id)) this.alias.delete(there);
    for (let i = 0; i < gone.length; i += 128) await this.storage.delete(gone.slice(i, i + 128));
    for (const [k, v] of this.tokens) if (v.exp < now) {
      this.tokens.delete(k);
      await this.storage.delete("tok:" + k);
    }
    this.lastSweep = now;
    await this.chores(now);
  }

  /** Which beta each tester runs (for the owner), and each player's stats kept for the versus page. */
  async noteVersion(a, info) {
    if (info.v && await this.tester(a)) {
      const k = "bv:" + a.u, was = await this.storage.get(k);
      if (!was || was.v !== info.v || was.n !== a.n) await this.storage.put(k, { n: a.n, v: info.v, mc: info.mc || "", at: Date.now() });
    }
    if (info.st) {
      const k = "pf:" + a.u, was = await this.storage.get(k);
      if (!was || Date.now() - was.at > 3600000 && JSON.stringify(was.st) !== JSON.stringify(info.st)) await this.storage.put(k, { st: info.st, at: Date.now() });
    }
  }

  async countDay(me, info, now) {
    const d = day(now);
    if (d !== this.today) {
      this.today = d;
      this.todaySeen = new Set();
      this.dayStats = (await this.storage.get("day:" + d)) || { d, uniq: 0, peak: 0, v: {}, mc: {} };
    }
    let dirty = false;
    if (!this.todaySeen.has(me)) {
      this.todaySeen.add(me);
      const k = "du:" + d + ":" + me;
      if (!(await this.storage.get(k))) {
        await this.storage.put(k, 1);
        this.dayStats.uniq++;
        if (!(await this.storage.get("known:" + me))) {
          await this.storage.put("known:" + me, now);
          this.dayStats.fresh = (this.dayStats.fresh || 0) + 1;
        }
        if (info.v) this.dayStats.v[info.v] = (this.dayStats.v[info.v] || 0) + 1;
        if (info.mc) this.dayStats.mc[info.mc] = (this.dayStats.mc[info.mc] || 0) + 1;
        dirty = true;
      }
    }
    let online = 0;
    for (const t of this.seen.values()) if (now - t <= ONLINE_MS) online++;
    if (online > this.dayStats.peak) { this.dayStats.peak = online; dirty = true; }
    if (dirty) await this.storage.put("day:" + d, this.dayStats);
  }

  // ------------------------------------------------------------------ leaderboard

  season() {
    const s = this.cfg.season;
    if (s && s.id) return s;
    return { id: "s1", name: "Season 1", start: 0, end: 0 };
  }

  async addScore(auth, w, l, rank, now) {
    const s = this.season();
    const boards = [];
    if ((!s.start || now >= s.start) && (!s.end || now < s.end)) boards.push(["lb:" + s.id + ":", 1]);
    let mult = 1;
    for (const e of this.cfg.events || []) {
      if (now < e.start || now >= e.end) continue;
      if (e.kind === "double") mult = Math.max(mult, 2);
      if (e.kind === "tournament") boards.push(["ev:" + e.id + ":", 1]);
    }
    const clan = await this.clan(auth.u);
    if (clan) {
      clan.w += w;
      clan.l += l;
      clan.pts += w * 3;
      await this.storage.put("clan:" + clan.id, clan);
    }
    const hide = this.cfg.hidetier || {};
    const ov = this.cfg.overrides || {};
    const pt = this.points();
    for (const [prefix] of boards) {
      const k = prefix + auth.u;
      const row = (await this.storage.get(k)) || { n: auth.n, pts: 0, w: 0, l: 0 };
      row.n = auth.n;
      row.w += w;
      row.l += l;
      let pts = w * pt.win * (prefix.startsWith("lb:") ? mult : 1) - l * pt.loss;
      if (l) row.run = 0;
      if (w && pt.streak) {   // every few wins in a row give extra
        const run = (row.run || 0) + w;
        pts += (Math.floor(run / pt.every) - Math.floor((row.run || 0) / pt.every)) * pt.streak;
        row.run = run;
      }
      row.pts = Math.max(0, row.pts + pts);
      // odd stats wait for staff: far too many wins in an hour, or almost no losses in a lot of fights
      if (prefix.startsWith("lb:")) {
        if (!row.h || now - row.h.t > 3600000) row.h = { t: now, w: 0 };
        row.h.w += w;
        const odd = row.h.w > 45 || (row.w - (row.okay || 0) >= 60 && row.l * 40 < row.w);
        if (odd && !row.held) {
          row.held = true;
          await this.alert("stats", auth.n + "'s wins look odd (" + row.w + " wins, " + row.l + " losses). They're off the leaderboard until you check them.");
        }
      }
      row.tier = ov[auth.u] ? ov[auth.u].tier : hide[auth.u] ? null : rank && rank.o ? rank.o : row.tier || null;
      row.at = now;
      await this.storage.put(k, row);
      this.rowMoved(prefix, auth.u, row);
    }
  }

  sortBoard(rows) {
    const pinned = this.cfg.pinned || [];
    return rows.sort((a, b) => (pinned.includes(b.u) - pinned.includes(a.u)) || b.pts - a.pts || b.w - a.w);
  }

  async top(prefix, n, age = 60_000) {
    const now = Date.now();
    const c = this.boardCache.get(prefix);
    if (c && now - c.at < age) return c.rows.slice(0, n);
    const rows = [];
    let start;
    for (;;) {
      const page = await this.storage.list({ prefix, startAfter: start, limit: 1000 });
      if (page.size === 0) break;
      for (const [k, v] of page) {
        start = k;
        const u = k.slice(prefix.length);
        const b = this.banOf(u);
        if (b || v.held) continue;
        rows.push(Object.assign({ u }, v));
      }
      if (page.size < 1000) break;
    }
    this.sortBoard(rows);
    this.boardCache.set(prefix, { at: now, rows });
    return rows.slice(0, n);
  }

  async board(body) { return json(await this.boardFor(body, this.cfg.boardHidden && (await this.has(body.tok, "board")))); }

  async boardFor(body, may) {
    const cfg = this.cfg;
    if (cfg.boardHidden && !may) return { hidden: true };
    const now = Date.now();
    const s = this.season();
    let show = s;
    if (typeof body.season === "string") show = (cfg.seasons || []).concat([s]).find((x) => x.id === body.season) || s;
    else if (cfg.shownSeason) show = (cfg.seasons || []).concat([s]).find((x) => x.id === cfg.shownSeason) || s;
    const events = (cfg.events || []).filter((e) => e.end > now - 7 * 86400000);
    let prefix = "lb:" + show.id + ":";
    let ev = null;
    if (typeof body.event === "string") {
      ev = events.find((e) => e.id === body.event && e.kind === "tournament");
      if (ev) prefix = "ev:" + ev.id + ":";
    }
    const rows = (await this.top(prefix, 50)).map((r) => ({ n: r.n, pts: r.pts, w: r.w, l: r.l, tier: r.tier || null,
      pin: (cfg.pinned || []).includes(r.u) }));
    return { season: show, current: s.id, seasons: (cfg.seasons || []).concat([s]), events, event: ev, rows,
      hidden: !!cfg.boardHidden };
  }

  async has(tok, perm) {
    const a = await this.who(tok);
    return !!a && a.perms.includes(perm);
  }

  // ------------------------------------------------------------------ players: reports, replies, crashes

  async limited(key, max, windowMs) {
    const now = Date.now();
    const r = (await this.storage.get("rl:" + key)) || { t: now, n: 0 };
    if (now - r.t > windowMs) { r.t = now; r.n = 0; }
    r.n++;
    await this.storage.put("rl:" + key, r);
    return r.n > max;
  }

  async report(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in first" }, 401);
    const kind = ["cheat", "bug", "player", "feedback"].includes(body.kind) ? body.kind : "bug";
    const t = text(body.text, 500);
    if (!t) return json({ error: "write what happened" }, 400);
    const trusted = this.inGroup(a.n, "Trusted");
    if (await this.limited("rep:" + a.u, trusted ? 40 : 8, 86400000)) return json({ error: "too many reports today" }, 429);
    const id = Date.now().toString(36) + rid().slice(0, 4);
    const r = { id, kind, by: a.n, bu: a.u, target: text(body.target, 16), text: t, at: Date.now(), open: true,
      v: text(body.v, 40), mc: text(body.mc, 20), server: text(body.server, 80) };
    if (trusted) r.trusted = true;
    if (typeof body.replay === "string" && /^[0-9a-z]{6,20}$/.test(body.replay)) {   // the reporter's own shared replay, as evidence
      const m = await this.storage.get("rp:" + body.replay);
      if (m && m.bu === a.u) r.replay = body.replay;
    }
    await this.storage.put("rep:" + id, r);
    await this.trim("rep:", 300);
    if (kind !== "feedback") await this.alert("report", a.n + " reported " + (r.target || "a bug") + ": " + t.slice(0, 120));
    return json({ ok: true, id });
  }

  async reply(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in first" }, 401);
    const to = clean(body.to);
    const t = text(body.text, 256);
    if (!to || !t) return json({ error: "nothing to send" }, 400);
    // players can only answer staff who wrote to them
    const ok = (await this.storage.get("dmok:" + a.u + ":" + to)) || (a.staff && a.perms.includes("dm"));
    if (!ok) return json({ error: "you can only reply to staff who messaged you" }, 403);
    const no = await this.cantSay(a, t);
    if (no) return json({ error: no }, 403);
    if (await this.limited("dm:" + a.u, 60, 3600000)) return json({ error: "slow down" }, 429);
    await this.deliver(to, { k: "dm", from: a.n, fu: a.u, text: t, at: Date.now() });
    return json({ ok: true });
  }

  async crash(body) {
    const t = text(typeof body.text === "string" ? body.text.replace(/\n/g, "\u2028") : "", 6000).replace(/\u2028/g, "\n");
    if (!t) return json({ error: "empty" }, 400);
    const first = t.split("\n").slice(0, 6).join("\n");
    const key = "crash:" + (await this.hash(first));
    const old = await this.storage.get(key);
    const c = old || { text: t, v: text(body.v, 40), mc: text(body.mc, 20), n: 0, first: Date.now() };
    c.n++;
    c.at = Date.now();
    await this.storage.put(key, c);
    await this.trim("crash:", 200);
    const now = Date.now();
    this.crashTimes = this.crashTimes.filter((x) => now - x < 600000).concat([now]);
    if (this.crashTimes.length >= 5 && now - (this.crashTold || 0) > 3600000) {
      this.crashTold = now;
      await this.alert("crash", this.crashTimes.length + " crashes in 10 minutes. Newest: " + first.split("\n")[0].slice(0, 100));
    }
    const fix = this.cols.fixes.find((f) => f.match && t.toLowerCase().includes(f.match.toLowerCase()));
    return json(fix ? { ok: true, fix: fix.text } : { ok: true });
  }

  async hash(s) {
    const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s));
    return [...new Uint8Array(d)].slice(0, 8).map((x) => x.toString(16).padStart(2, "0")).join("");
  }

  async trim(prefix, keep) {
    const all = await this.storage.list({ prefix });
    if (all.size <= keep) return;
    const items = [...all].sort((a, b) => (a[1].at || 0) - (b[1].at || 0));
    const drop = items.slice(0, items.length - keep).map((x) => x[0]);
    for (let i = 0; i < drop.length; i += 128) await this.storage.delete(drop.slice(i, i + 128));
  }

  // One open connection per signed-in player. Cloudflare holds it while this object sleeps, so waiting costs nothing.
  async push(request) {
    await this.load();
    await this.countHit(false);
    const a = await this.who(request.headers.get("x-tok"));
    if (!a) return json({ error: "sign in first" }, 401);
    for (const old of this.state.getWebSockets(a.u)) try { old.close(1000, "opened again"); } catch {}
    const [client, server] = Object.values(new WebSocketPair());
    this.state.acceptWebSocket(server, [a.u]);
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(ws, said) {
    await this.load();
    this.lineSaid(ws, said);
  }

  webSocketClose(ws) { try { ws.close(); } catch {} }

  webSocketError() {}

  /** Has this player's game check in right away, or everyone's (they spread it over a few seconds). Older versions wait for their next check-in. */
  poke(u) {
    if (!this.state.getWebSockets) return;
    for (const ws of u ? this.state.getWebSockets(u) : this.state.getWebSockets()) try { ws.send(u ? "now" : "all"); } catch {}
  }

  async deliver(u, msg) {
    const box = (await this.storage.get("in:" + u)) || [];
    box.push(msg);
    while (box.length > 30) box.shift();
    await this.storage.put("in:" + u, box);
    this.poke(u);
  }

  // ------------------------------------------------------------------ replays and spectating

  async shareReplay(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in first" }, 401);
    const data = typeof body.data === "string" ? body.data : "";
    if (!data || data.length > 1_400_000) return json({ error: "replay too big" }, 413);
    if (await this.limited("rp:" + a.u, 10, 86400000)) return json({ error: "too many replays today" }, 429);
    const id = Date.now().toString(36) + rid().slice(0, 4);
    const parts = [];
    for (let i = 0; i < data.length; i += 100_000) parts.push(data.slice(i, i + 100_000));
    for (let i = 0; i < parts.length; i++) await this.storage.put("rpc:" + id + ":" + i, parts[i]);
    const meta = { id, by: a.n, bu: a.u, opp: text(body.opp, 16), result: text(body.result, 8), note: text(body.note, 200),
      at: Date.now(), parts: parts.length, size: data.length };
    await this.storage.put("rp:" + id, meta);
    // keep the newest 150 replays
    const all = await this.storage.list({ prefix: "rp:" });
    if (all.size > 150) {
      const old = [...all].sort((x, y) => x[1].at - y[1].at).slice(0, all.size - 150);
      for (const [k, m] of old) {
        await this.storage.delete(k);
        for (let i = 0; i < m.parts; i++) await this.storage.delete("rpc:" + m.id + ":" + i);
      }
    }
    return json({ ok: true, id });
  }

  async spectatePush(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in first" }, 401);
    const s = await this.storage.get("spec:" + a.u);
    if (!s || s.id !== body.id || s.until < Date.now()) return json({ stop: true });
    if (body.deny === true) {
      s.state = "denied";
      s.until = Date.now() + 60000;
      await this.storage.put("spec:" + a.u, s);
      return json({ stop: true });
    }
    s.state = "live";
    s.data = body.data && typeof body.data === "object" ? body.data : {};
    s.at = Date.now();
    if (JSON.stringify(s.data).length > 8000) s.data = { error: "too big" };
    await this.storage.put("spec:" + a.u, s);
    return json({ ok: true, until: s.until });
  }

  // ------------------------------------------------------------------ staff tools

  async audit(a, action, target, detail, undo) {
    const id = Date.now().toString(36) + rid().slice(0, 4);
    const e = { id, at: Date.now(), by: a.n, role: a.role, action, target: target || "", detail: detail || "" };
    if (undo) e.undo = undo;
    await this.storage.put("aud:" + id, e);
    await this.trim("aud:", 500);
    await this.activity(a.n.split(" ")[0], action);
    return id;
  }

  /** Counts a staff action toward the role's daily limit; true when over it. */
  async overLimit(a) {
    if (a.role === "owner") return false;
    const lim = this.cfg.limits && this.cfg.limits[a.role];
    if (!lim || !lim.perDay) return false;
    const k = "lim:" + a.u + ":" + day(Date.now());
    const n = ((await this.storage.get(k)) || 0) + 1;
    await this.storage.put(k, n);
    return n > lim.perDay;
  }

  needsApproval(a) {
    if (a.role === "owner") return false;
    const lim = this.cfg.limits && this.cfg.limits[a.role];
    return !!(lim && lim.approval);
  }

  async findPlayer(q) {
    if (typeof q !== "string") return null;
    const u = clean(q);
    if (u) {
      const inf = this.info.get(u);
      return { u, n: (inf && inf.n) || q };
    }
    if (!NAME.test(q)) return null;
    for (const [id, inf] of this.info) if (inf.n && inf.n.toLowerCase() === q.toLowerCase()) return { u: id, n: inf.n };
    const saved = await this.storage.get("nm:" + q.toLowerCase());
    if (saved) return { u: saved, n: q };
    // never seen: ask Mojang for the UUID
    try {
      const res = await fetch("https://api.mojang.com/users/profiles/minecraft/" + encodeURIComponent(q), { headers: { "User-Agent": "Vantage" } });
      if (res.status === 200) {
        const p = await res.json();
        const id = clean(p.id);
        if (id) {
          await this.storage.put("nm:" + p.name.toLowerCase(), id);
          return { u: id, n: p.name };
        }
      }
    } catch {}
    return null;
  }

  async staff(body) {
    const a = await this.who(body.tok);
    if (!a) return json({ error: "sign in again" }, 401);
    if (!a.staff) return json({ error: a.out || "staff only" }, 403);
    const r = await this.staffAction(a, body);
    return json(r, r.status || 200);
  }

  async staffAction(a, body) {
    const act = Object.hasOwn(ACTIONS, body.do) ? ACTIONS[body.do] : null;
    if (!act) return { error: "unknown action", status: 400 };
    if (act.perm && !a.perms.includes(act.perm)) return { error: "your role can't do that", status: 403 };
    if (await this.spamming(a, body.do)) return { error: "you're paused: too many actions in a minute", status: 429 };
    if (act.counts && await this.overLimit(a)) return { error: "you've used your actions for today", status: 429 };
    return act.run.call(this, a, body);
  }

  online() {
    const now = Date.now();
    const out = [];
    for (const [id, t] of this.seen) if (now - t <= ONLINE_MS) out.push(id);
    return out;
  }

  async doBan(a, target, ban) {
    const prev = this.bans.get(target.u) || null;
    if (ban) this.bans.set(target.u, ban);
    else this.bans.delete(target.u);
    await this.saveBans();
    this.boardCache.clear();
    this.boardsMoved();
    await this.audit(a, ban ? "block" : "unblock", target.n, ban ? ban.scope + (ban.reason ? ": " + ban.reason : "") : "",
      { kind: "ban", u: target.u, n: target.n, prev });
    if (a.role !== "owner") await this.alert("block", a.n + (ban ? " blocked " : " unblocked ") + target.n + (ban && ban.reason ? ": " + ban.reason : ""));
  }
}

/** Staff actions: "perm" is what the role needs, "counts" toward the role's daily limit. */
const ACTIONS = {
  me: { run(a) { return { role: a.role, perms: a.perms, all: PERMS }; } },

  // ---- dashboard
  dash: {
    perm: "dashboard",
    async run(a) {
      const now = Date.now();
      const v = {}, mc = {};
      let signed = 0, vanished = 0;
      const ids = this.online();
      for (const id of ids) {
        const inf = this.info.get(id) || {};
        v[inf.v || "older"] = (v[inf.v || "older"] || 0) + 1;
        mc[inf.mc || "?"] = (mc[inf.mc || "?"] || 0) + 1;
        if (inf.ok) signed++;
        if (inf.van) vanished++;
      }
      const crashes = [...(await this.storage.list({ prefix: "crash:" })).values()].sort((x, y) => y.at - x.at).slice(0, 15);
      const reps = [...(await this.storage.list({ prefix: "rep:" })).values()];
      const feedback = reps.filter((r) => r.kind === "feedback").sort((x, y) => y.at - x.at).slice(0, 15);
      const pending = [...(await this.storage.list({ prefix: "pend:" })).values()];
      const today = (await this.storage.get("day:" + day(now))) || { uniq: 0, peak: 0 };
      return { online: ids.length, signed, vanished, versions: v, mcs: mc, today, crashes, feedback,
        openReports: reps.filter((r) => r.open && r.kind !== "feedback").length, pending: pending.length };
    },
  },

  stats: {
    perm: "stats",
    async run() {
      const days = [...(await this.storage.list({ prefix: "day:" })).values()].sort((x, y) => (x.d < y.d ? -1 : 1));
      return { days };
    },
  },

  // ---- players
  players: {
    perm: "players",
    async run(a) {
      const seeVanished = a.role === "owner" || a.role === "manager";
      const rows = [];
      for (const id of this.online()) {
        const inf = this.info.get(id) || {};
        if (inf.van && !seeVanished && id !== a.u) continue;
        const ov = (this.cfg.overrides || {})[id];
        const r = this.ranks.get(id);
        rows.push({ u: id, n: inf.n || null, v: inf.v || null, mc: inf.mc || null, st: inf.st || null,
          tier: ov ? ov.tier : r && r.o ? r.o : null, ovr: !!ov, mod: this.mods.has(id), van: !!inf.van,
          ban: this.banOf(id), signed: !!inf.ok });
      }
      rows.sort((x, y) => String(x.n || "~").localeCompare(String(y.n || "~")));
      return { rows: rows.slice(0, 500), total: rows.length };
    },
  },

  lookup: {
    perm: "players",
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const inf = this.info.get(p.u) || null;
      const t = this.seen.get(p.u);
      const ov = (this.cfg.overrides || {})[p.u] || null;
      const r = this.ranks.get(p.u) || null;
      const s = this.season();
      const score = await this.storage.get("lb:" + s.id + ":" + p.u);
      return { u: p.u, n: p.n, online: !!t && Date.now() - t <= ONLINE_MS && !(inf && inf.van && a.role !== "owner"),
        info: inf, rank: r, override: ov, hidden: !!(this.cfg.hidetier || {})[p.u], ban: this.banOf(p.u), score };
    },
  },

  dm: {
    perm: "dm", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      const t = text(b.text, 256);
      if (!p || !t) return { error: "no such player, or nothing to send" };
      await this.deliver(p.u, { k: "dm", from: a.n, fu: a.u, staff: true, text: t, at: Date.now() });
      await this.storage.put("dmok:" + p.u + ":" + a.u, Date.now());
      await this.audit(a, "message", p.n, t);
      return { ok: true, to: p.n };
    },
  },

  // ---- staff chat
  chat_send: {
    perm: "chat",
    async run(a, b) {
      const t = text(b.text, 256);
      if (!t) return { error: "empty" };
      const chat = (await this.storage.get("chat")) || [];
      const id = (chat.length ? chat[chat.length - 1].id : 0) + 1;
      chat.push({ id, n: a.n, role: a.role, text: t, at: Date.now() });
      while (chat.length > 200) chat.shift();
      await this.storage.put("chat", chat);
      return { ok: true, id };
    },
  },
  chat_read: {
    perm: "chat",
    async run(a, b) {
      const since = int(b.since, 0, 1e12);
      const chat = (await this.storage.get("chat")) || [];
      return { lines: chat.filter((c) => c.id > since).slice(-100) };
    },
  },

  // ---- announcements (instant popups, alongside the News tab's GitHub ones)
  announce: {
    perm: "announce", counts: true,
    async run(a, b) {
      const t = text(b.text, 240);
      if (!t) return { error: "empty" };
      const from = b.from > Date.now() ? int(b.from, 0, Date.now() + 90 * 86400000) : 0, who = text(b.who, 40);
      const id = await this.say(t, b.style === "screen" ? "screen" : "chat", int(b.hours, 1, 720), a.n, who === "everyone" ? "" : who, from);
      if (!who && !from) await this.discord("announce", t);
      await this.audit(a, "announce", who || "everyone", t, { kind: "bc", id });
      return { ok: true };
    },
  },
  announce_clear: {
    perm: "announce",
    async run(a) {
      this.cfg.bc = [];
      await this.saveCfg();
      await this.audit(a, "clear announcements", "everyone", "");
      return { ok: true };
    },
  },

  // ---- moderation
  block: {
    perm: "moderate", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      if (await this.roleOf(p.n) === "owner") return { error: "can't block the owner" };
      const scope = ["online", "all", "board"].includes(b.scope) ? b.scope : "online";
      const hours = int(b.hours, 0, 24 * 365);
      const ban = { n: p.n, scope, reason: text(b.reason, 160), by: a.n, at: Date.now(), until: hours ? Date.now() + hours * 3600000 : 0 };
      if (this.needsApproval(a)) {
        const id = Date.now().toString(36) + rid().slice(0, 4);
        await this.storage.put("pend:" + id, { id, kind: "block", u: p.u, ban, by: a.n, at: Date.now() });
        await this.audit(a, "asked to block", p.n, scope + (ban.reason ? ": " + ban.reason : ""));
        return { ok: true, pending: true };
      }
      await this.doBan(a, p, ban);
      return { ok: true };
    },
  },
  unblock: {
    perm: "moderate", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p || !this.bans.has(p.u)) return { error: "that player isn't blocked" };
      await this.doBan(a, p, null);
      return { ok: true };
    },
  },
  blocks: {
    perm: "moderate",
    async run() {
      const rows = [];
      for (const [u, ban] of this.bans) rows.push(Object.assign({ u, active: !!this.banOf(u) }, ban));
      rows.sort((x, y) => y.at - x.at);
      const pending = [...(await this.storage.list({ prefix: "pend:" })).values()].sort((x, y) => y.at - x.at);
      return { rows, pending };
    },
  },
  approve: {
    perm: "owner",
    async run(a, b) {
      const p = await this.storage.get("pend:" + b.id);
      if (!p) return { error: "already handled" };
      await this.storage.delete("pend:" + b.id);
      if (b.yes === true) await this.doBan(Object.assign({}, a, { n: a.n + " (approved " + p.by + ")" }), { u: p.u, n: p.ban.n }, p.ban);
      else await this.audit(a, "denied block", p.ban.n, "asked by " + p.by);
      return { ok: true };
    },
  },
  tier_reset: {
    perm: "moderate", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const hide = this.cfg.hidetier || {};
      const prev = { hide: !!hide[p.u], score: await this.storage.get("lb:" + this.season().id + ":" + p.u) || null };
      if (b.undo === true) delete hide[p.u];
      else hide[p.u] = { by: a.n, at: Date.now() };
      this.cfg.hidetier = hide;
      await this.saveCfg();
      if (b.undo !== true) await this.storage.delete("lb:" + this.season().id + ":" + p.u);
      this.boardCache.clear();
      this.boardsMoved();
      await this.audit(a, b.undo === true ? "showed tier again" : "reset tier", p.n, "", { kind: "tier", u: p.u, prev });
      return { ok: true };
    },
  },

  // ---- reports
  reports: {
    perm: "reports",
    async run(a, b) {
      const all = [...(await this.storage.list({ prefix: "rep:" })).values()].filter((r) => r.kind !== "feedback");
      all.sort((x, y) => (y.open - x.open) || y.at - x.at);
      return { rows: all.slice(0, 100) };
    },
  },
  report_close: {
    perm: "reports",
    async run(a, b) {
      const r = await this.storage.get("rep:" + b.id);
      if (!r) return { error: "no such report" };
      r.open = b.reopen === true;
      r.closedBy = a.n;
      r.note = text(b.note, 200);
      await this.storage.put("rep:" + b.id, r);
      await this.audit(a, r.open ? "reopened report" : "resolved report", r.target || r.by, r.text.slice(0, 80), { kind: "report", id: r.id });
      if (!r.open && r.bu) await this.deliver(r.bu, { k: "sys", text: "Your " + r.kind + " report was looked at by Vantage staff" + (r.note ? ": " + r.note : ".") , at: Date.now() });
      return { ok: true };
    },
  },
  feedback_clear: {
    perm: "dashboard",
    async run(a, b) {
      if (typeof b.id === "string") await this.storage.delete("rep:" + b.id);
      return { ok: true };
    },
  },
  crash_clear: {
    perm: "dashboard",
    async run(a, b) {
      const all = await this.storage.list({ prefix: "crash:" });
      for (let i = 0, ks = [...all.keys()]; i < ks.length; i += 128) await this.storage.delete(ks.slice(i, i + 128));
      return { ok: true };
    },
  },

  // ---- spectate (the player is asked first, and can stop it)
  spectate: {
    perm: "spectate", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const id = rid().slice(0, 12);
      await this.storage.put("spec:" + p.u, { id, by: a.n, bu: a.u, state: "asked", until: Date.now() + 5 * 60000, at: Date.now() });
      await this.deliver(p.u, { k: "spec", id, from: a.n, at: Date.now() });
      await this.audit(a, "asked to view live", p.n, "");
      return { ok: true, u: p.u };
    },
  },
  spectate_get: {
    perm: "spectate",
    async run(a, b) {
      const u = clean(b.u);
      const s = u ? await this.storage.get("spec:" + u) : null;
      if (!s || s.bu !== a.u) return { state: "none" };
      if (s.until < Date.now()) return { state: "ended" };
      return { state: s.state, data: s.data || null, at: s.at || 0, until: s.until };
    },
  },
  spectate_stop: {
    perm: "spectate",
    async run(a, b) {
      const u = clean(b.u);
      if (u) await this.storage.delete("spec:" + u);
      return { ok: true };
    },
  },

  // ---- replays
  replays: {
    perm: "replays",
    async run() {
      const rows = [...(await this.storage.list({ prefix: "rp:" })).values()].sort((x, y) => y.at - x.at).slice(0, 100);
      return { rows };
    },
  },
  replay_get: {
    perm: "replays",
    async run(a, b) {
      const m = await this.storage.get("rp:" + b.id);
      if (!m) return { error: "that replay is gone" };
      let data = "";
      for (let i = 0; i < m.parts; i++) data += (await this.storage.get("rpc:" + m.id + ":" + i)) || "";
      return { meta: m, data };
    },
  },

  // ---- config push
  push: {
    perm: "push", counts: true,
    async run(a, b) {
      const settings = b.settings && typeof b.settings === "object" ? b.settings : null;
      if (!settings || JSON.stringify(settings).length > 60000) return { error: "nothing to push" };
      const label = text(b.label, 80) || "Recommended settings";
      const msg = { k: "push", id: Date.now().toString(36), from: a.n, label, settings, at: Date.now() };
      if (b.player === "*") {
        if (b.who) msg.who = text(b.who, 40);
        const no = await this.pinWrong(a, b);
        if (no) return no;
        const prev = this.cfg.pushAll || null;
        this.cfg.pushAll = msg;
        await this.saveCfg();
        await this.audit(a, "pushed settings", "everyone", label + " (" + Object.keys(settings).length + " settings)", { kind: "cfg", key: "pushAll", prev });
        return { ok: true };
      }
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      await this.deliver(p.u, msg);
      await this.audit(a, "pushed settings", p.n, label + " (" + Object.keys(settings).length + " settings)");
      return { ok: true };
    },
  },
  push_clear: {
    perm: "push",
    async run(a) {
      const prev = this.cfg.pushAll || null;
      delete this.cfg.pushAll;
      await this.saveCfg();
      await this.audit(a, "stopped settings push", "everyone", "", { kind: "cfg", key: "pushAll", prev });
      return { ok: true };
    },
  },

  // ---- tiers
  tier_set: {
    perm: "tiers", counts: true,
    async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const ov = this.cfg.overrides || {};
      const prev = ov[p.u] || null;
      if (b.tier === null || b.tier === "") delete ov[p.u];
      else if (typeof b.tier === "string" && TIER.test(b.tier)) ov[p.u] = { tier: b.tier, n: p.n, label: text(b.label, 40), by: a.n };
      else return { error: "pick a tier like HT3" };
      this.cfg.overrides = ov;
      await this.saveCfg();
      this.boardCache.clear();
      this.boardsMoved();
      await this.audit(a, ov[p.u] ? "set tier" : "cleared tier", p.n, ov[p.u] ? b.tier + (ov[p.u].label ? " (" + ov[p.u].label + ")" : "") : "",
        { kind: "override", u: p.u, prev });
      return { ok: true };
    },
  },
  tiers: {
    perm: "tiers",
    async run() {
      return { overrides: this.cfg.overrides || {}, hidden: this.cfg.hidetier || {} };
    },
  },

  // ---- events and leaderboard
  events: {
    perm: "events",
    async run() { return { events: this.cfg.events || [] }; },
  },
  event_set: {
    perm: "events",
    async run(a, b) {
      const prev = this.cfg.events || [];
      const ev = (this.cfg.events || []).filter((e) => e.end > Date.now() - 30 * 86400000);
      if (b.remove) {
        this.cfg.events = ev.filter((e) => e.id !== b.remove);
      } else {
        const start = int(b.start, 0, 1e15) || Date.now();
        const end = int(b.end, 0, 1e15);
        if (end <= start) return { error: "the end has to be after the start" };
        const kind = b.kind === "tournament" ? "tournament" : "double";
        const every = int(b.every, 0, 30);
        if (every && every * 86400000 < end - start) return { error: "it has to end before it starts again" };
        ev.push({ ...(every ? { every } : {}), id: Date.now().toString(36), name: text(b.name, 40) || (kind === "double" ? "Double points" : "Tournament"), kind, start, end, by: a.n });
        this.cfg.events = ev.slice(-20);
      }
      await this.saveCfg();
      await this.audit(a, b.remove ? "removed event" : "started event", "everyone", b.remove ? "" : text(b.name, 40), { kind: "cfg", key: "events", prev });
      return { ok: true, events: this.cfg.events };
    },
  },
  board_set: {
    perm: "board",
    async run(a, b) {
      const prev = { season: this.cfg.season || null, seasons: this.cfg.seasons || [], boardHidden: !!this.cfg.boardHidden,
        shownSeason: this.cfg.shownSeason || null, pinned: this.cfg.pinned || [] };
      let what = "";
      if (b.newSeason) {
        const cur = this.season();
        this.cfg.seasons = (this.cfg.seasons || []).concat([Object.assign({}, cur, { end: cur.end || Date.now() })]).slice(-20);
        const n = (this.cfg.seasons.length + 1);
        this.cfg.season = { id: "s" + Date.now().toString(36), name: text(b.name, 40) || "Season " + n, start: int(b.start, 0, 1e15) || Date.now(), end: int(b.end, 0, 1e15) };
        delete this.cfg.shownSeason;
        what = "new season " + this.cfg.season.name;
      }
      if (b.dates) {
        const s = this.season();
        this.cfg.season = Object.assign({}, s, { start: int(b.start, 0, 1e15), end: int(b.end, 0, 1e15), name: text(b.name, 40) || s.name });
        what = "season dates";
      }
      if (typeof b.hidden === "boolean") { this.cfg.boardHidden = b.hidden; what = b.hidden ? "hid leaderboard" : "showed leaderboard"; }
      if (b.show !== undefined) {
        if (b.show) this.cfg.shownSeason = String(b.show); else delete this.cfg.shownSeason;
        what = "pinned season " + (b.show || "current");
      }
      if (b.pin) {
        const p = await this.findPlayer(b.pin);
        if (!p) return { error: "no such player" };
        const pinned = this.cfg.pinned || [];
        this.cfg.pinned = pinned.includes(p.u) ? pinned.filter((x) => x !== p.u) : pinned.concat([p.u]).slice(-10);
        what = (pinned.includes(p.u) ? "unpinned " : "pinned ") + p.n;
      }
      await this.saveCfg();
      this.boardCache.clear();
      this.boardsMoved();
      await this.audit(a, "leaderboard", "everyone", what, { kind: "board", prev });
      return { ok: true };
    },
  },

  // ---- owner: permissions, limits, audit log
  perms_get: {
    perm: "owner",
    async run() {
      const out = {};
      for (const r of ["manager", "dev", "admin", "mod"]) out[r] = this.permsFor(r);
      return { perms: out, all: PERMS, limits: this.cfg.limits || {} };
    },
  },
  perms_set: {
    perm: "owner",
    async run(a, b) {
      if (!["manager", "dev", "admin", "mod"].includes(b.role)) return { error: "pick a staff role" };
      const no = await this.pinWrong(a, b);
      if (no) return no;
      const prev = { perms: JSON.parse(JSON.stringify(this.cfg.perms || {})), limits: JSON.parse(JSON.stringify(this.cfg.limits || {})), seen: Object.assign({}, this.cfg.permSeen) };
      if (Array.isArray(b.perms)) {
        this.cfg.perms = this.cfg.perms || {};
        this.cfg.perms[b.role] = b.perms.filter((p) => PERMS.includes(p));
        this.cfg.permSeen = Object.assign({}, this.cfg.permSeen, { [b.role]: LATER_PERMS.slice() });
      }
      if (b.limits && typeof b.limits === "object") {
        this.cfg.limits = this.cfg.limits || {};
        this.cfg.limits[b.role] = { perDay: int(b.limits.perDay, 0, 10000), approval: b.limits.approval === true };
      }
      await this.changed();   // who gets unreleased capes may be different now
      await this.audit(a, "changed role", b.role, Array.isArray(b.perms) ? b.perms.join(", ") : "limits", { kind: "perms", prev });
      return { ok: true };
    },
  },
  audit: {
    perm: "audit",
    async run() {
      const rows = [...(await this.storage.list({ prefix: "aud:" })).values()].sort((x, y) => y.at - x.at).slice(0, 150);
      return { rows };
    },
  },
  undo: {
    perm: "owner",
    async run(a, b) {
      const e = await this.storage.get("aud:" + b.id);
      if (!e || !e.undo) return { error: "that can't be undone" };
      if (e.undone) return { error: "already undone" };
      const u = e.undo;
      switch (u.kind) {
        case "ban":
          if (u.prev) this.bans.set(u.u, u.prev); else this.bans.delete(u.u);
          await this.saveBans();
          break;
        case "bc":
          this.cfg.bc = (this.cfg.bc || []).filter((x) => x.id !== u.id);
          break;
        case "cfg":
          if (u.prev) this.cfg[u.key] = u.prev; else delete this.cfg[u.key];
          break;
        case "override": {
          const ov = this.cfg.overrides || {};
          if (u.prev) ov[u.u] = u.prev; else delete ov[u.u];
          this.cfg.overrides = ov;
          break;
        }
        case "tier": {
          const hide = this.cfg.hidetier || {};
          if (u.prev && u.prev.hide) hide[u.u] = { by: a.n, at: Date.now() }; else delete hide[u.u];
          this.cfg.hidetier = hide;
          if (u.prev && u.prev.score) await this.storage.put("lb:" + this.season().id + ":" + u.u, u.prev.score);
          break;
        }
        case "board":
          for (const k of ["season", "seasons", "boardHidden", "shownSeason", "pinned"]) {
            if (u.prev[k] === null || u.prev[k] === undefined) delete this.cfg[k]; else this.cfg[k] = u.prev[k];
          }
          break;
        case "perms":
          this.cfg.perms = u.prev.perms;
          this.cfg.limits = u.prev.limits;
          this.cfg.permSeen = u.prev.seen || {};
          break;
        case "col":
          this.cols[u.c] = u.prev;
          await this.saveCol(u.c);
          break;
        case "score":
          if (u.prev) await this.storage.put(u.k, u.prev); else await this.storage.delete(u.k);
          break;
        case "report": {
          const r = await this.storage.get("rep:" + u.id);
          if (r) { r.open = !r.open; await this.storage.put("rep:" + u.id, r); }
          break;
        }
        default:
          return { error: "that can't be undone" };
      }
      await this.changed();
      this.boardCache.clear();
      this.boardsMoved();
      e.undone = a.n;
      await this.storage.put("aud:" + e.id, e);
      await this.audit(a, "undid", e.by, e.action + (e.target ? " " + e.target : ""));
      return { ok: true };
    },
  },
};

const social = makeSocial({ json, text, int, clean, rid });
const more = makeMore({ json, text, int, clean, rid, day, TIER, PERMS, STAFF, ONLINE_MS, ROLE_ORDER });
Object.assign(more.DO, social.DO);
Object.assign(Presence.prototype, more.methods, social.methods);
Object.assign(ACTIONS, more.STAFF_DO, social.STAFF_DO);
