// What 2.0.1 added to the check-in server: chats between friends and in groups, blocking, when a friend was last here,
// the party going along with its leader, leaderboard fights staff can watch, and leaderboards that move while you look.
// index.js mixes the methods into the Presence object; the player actions join the ones in more.js.
//
// What's kept for chats:
//   cr:<room>        {id, m: {uuid: name}, name, lead (groups only), last: newest line's id, at, by, t: how it starts, k}
//   cl:<room>        its newest 60 lines [{id, u, n, t, at, k, d}]; k is "pic", "hud", "cross", "replay", "where" or "sys"
//   cu:<uuid>        the rooms this player is in {room: {r: read up to, m: muted, h: [lines hidden after a report]}}
//   cf:<id>, cfd:<id>:<i>   a picture or something else sent along, and its data
//   bl:<uuid>        who this player blocked {uuid: name}
// Lines and what's sent along go after 30 days.
//
// POST /chat/file {"tok", "id" or "to", "kind", "data", "w", "h", "name"} sends a picture, a HUD profile or a replay.
// POST /replay/board {"tok", "opp", "start", "dur", "data"}: the 3D replay of a win that counts for the leaderboard, from
//   players in its top 50. Their newest 20 stay for 30 days, for staff with the "fights" permission.
//
// On the open line (GET /push) the server also says "chat" (new lines), "party" (something changed there) and
// "board:<the answer of POST /board>" to games that said "board <season or -> <tournament or ->" and not yet "board off".

const DAY = 86400000;
const LINES = 60;
const KEEP = 30 * DAY;
const PEOPLE = 10;               // in one group
const PART = 1_000_000;          // characters of a stored piece
const FILES_MAX = 2_000_000_000; // everything sent along, together: the free plan holds 5 GB in all
const SIZE = { pic: 280_000, hud: 60_000, replay: 1_400_000 };
const PER_DAY = { pic: 40, hud: 30, replay: 10 };
const FIGHTS = 20, TOP = 50;
const WATCH_MS = 20 * 60_000;
const HOST = /^[A-Za-z0-9_][A-Za-z0-9._-]{1,118}(:\d{1,5})?$/;
const HOME = /^(localhost|127\.|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|169\.254\.|0\.)/i;

export function makeSocial({ json, text, int, clean, rid }) {
  const ok = { ok: true };
  const id = () => Date.now().toString(36) + rid().slice(0, 6);
  const dm = (a, b) => "d" + (a < b ? a + b : b + a);
  const roomId = (s) => (typeof s === "string" && /^(d[0-9a-f]{64}|g[0-9a-z]{8,30})$/.test(s) ? s : null);

  const methods = {
    /** Says a word on this player's open line. False when they have none. */
    tell(u, word) {
      let got = false;
      if (this.state.getWebSockets) for (const ws of this.state.getWebSockets(u)) try { ws.send(word); got = true; } catch {}
      return got;
    },

    /** A limit that's only remembered while the server is awake, for things that happen often: nothing is written. */
    fast(key, max, ms) {
      const now = Date.now(), m = this.fastMap || (this.fastMap = new Map());
      if (m.size > 5000) for (const [k, v] of m) if (now - v.t > v.ms) m.delete(k);
      let r = m.get(key);
      if (!r || now - r.t > ms) m.set(key, r = { t: now, n: 0, ms });
      return ++r.n > max;
    },

    // ---------------------------------------------------------------- blocking and last seen

    async blocks(u) { return (await this.storage.get("bl:" + u)) || {}; },

    /** Did u block by? */
    async hasBlocked(u, by) { return Object.hasOwn(await this.blocks(u), by); },

    async friendsOf(u) { return ((await this.storage.get("fr:" + u)) || { f: {} }).f; },

    /** They went offline: friends may see when, if they may see them at all. */
    async lastSeen(u, t, info) {
      if (!info || !info.ok) return;
      if (info.fs > 0 && !info.van) await this.storage.put("ls:" + u, t);
      else if (!info.van) await this.storage.delete("ls:" + u);
    },

    /** The answer to "friends": who's on and where, their tier, and when the others were last here. */
    async friendRows(a) {
      const f = await this.friendsOf(a.u), us = Object.keys(f), ov = this.cfg.overrides || {}, hide = this.cfg.hidetier || {}, seen = {};
      for (let i = 0; i < us.length; i += 128) for (const [k, v] of await this.storage.get(us.slice(i, i + 128).map((u) => "ls:" + u))) seen[k.slice(3)] = v;
      const rows = us.map((u) => {
        const i = this.info.get(u) || {}, show = i.fs || 0, here = this.isOnline(u), on = here && show > 0, r = this.ranks.get(u);
        const row = { u, n: i.n || f[u], on, srv: on && show > 1 ? i.srv || null : null };
        const tier = ov[u] ? ov[u].tier : hide[u] ? null : (r && r.o) || null;
        if (tier) row.tier = tier;
        if (!on && !here && seen[u]) row.seen = seen[u];
        return row;
      });
      return rows.sort((x, y) => y.on - x.on || (y.seen || 0) - (x.seen || 0) || x.n.localeCompare(y.n));
    },

    // ---------------------------------------------------------------- chats

    async room(a, b) {
      const at = roomId(b.id);
      if (at) {
        const r = await this.storage.get("cr:" + at);
        if (r && Object.hasOwn(r.m, a.u)) return r;
        if (!b.to) return null;
      }
      const to = clean(b.to);
      if (!to || to === a.u) return null;
      const f = await this.friendsOf(a.u);
      if (!Object.hasOwn(f, to)) return null;
      return (await this.storage.get("cr:" + dm(a.u, to))) || { id: dm(a.u, to), m: { [a.u]: a.n, [to]: f[to] }, last: 0, at: 0, fresh: true };
    },

    /** Why this player can't write here, or null. */
    async cantWrite(a, r, t) {
      if (!r) return "only friends can message each other";
      const no = await this.cantSay(a, t);
      if (no) return no;
      if (!r.name) {
        const to = Object.keys(r.m).find((u) => u !== a.u);
        if (!Object.hasOwn(await this.friendsOf(a.u), to)) return "you aren't friends any more";
      }
      return this.fast("chat:" + a.u, 30, 60_000) ? "slow down" : null;
    },

    async lines(rid0) {
      const old = Date.now() - KEEP;
      return ((await this.storage.get("cl:" + rid0)) || []).filter((x) => x.at > old);
    },

    async inRoom(u, room, change) {
      const mine = (await this.storage.get("cu:" + u)) || {};
      if (change === null) delete mine[room]; else mine[room] = Object.assign(mine[room] || { r: 0 }, change);
      await this.storage.put("cu:" + u, mine);
    },

    /** Puts a line in a chat and tells everyone in it. */
    async write(r, a, line) {
      const all = await this.lines(r.id), l = Object.assign({ id: (r.last || 0) + 1, u: a.u, n: a.n, at: Date.now() }, line);
      if (!l.t) delete l.t;
      all.push(l);
      const gone = all.splice(0, Math.max(0, all.length - LINES));
      for (const x of gone) if (x.d && x.d.f) await this.dropFile(x.d.f);
      const isNew = r.fresh;
      delete r.fresh;
      r.last = l.id;
      r.at = l.at;
      r.by = a.n;
      r.t = (l.t || "").slice(0, 60);
      r.k = l.k || "";
      if (a.u) r.m[a.u] = a.n;   // they may have a new name
      await this.storage.put("cl:" + r.id, all);
      await this.storage.put("cr:" + r.id, r);
      for (const u of Object.keys(r.m)) {
        if (u === a.u) await this.inRoom(u, r.id, { r: l.id });   // who writes has read what's above
        else if (isNew) await this.inRoom(u, r.id, { r: 0 });
        if (u === a.u) continue;
        if (!this.tell(u, "chat") && this.isOnline(u)) await this.storage.put("cn:" + u, 1);   // no open line: they hear it at their next check-in
      }
      return l;
    },

    async chatFile(body) {
      const a = await this.who(body.tok);
      if (!a) return json({ error: "sign in first" }, 401);
      const ban = this.banOf(a.u);
      if (ban && ban.scope !== "board") return json({ error: "you're blocked from Overglow's online features" }, 403);
      const kind = Object.hasOwn(SIZE, body.kind) ? body.kind : null, data = typeof body.data === "string" ? body.data : "";
      if (!kind || !data || !/^[A-Za-z0-9+/]+=*$/.test(data) || (kind === "pic" && !data.startsWith("/9j/"))) return json({ error: "that can't be sent" }, 400);
      if (data.length > SIZE[kind]) return json({ error: "that's too big to send" }, 413);
      const r = await this.room(a, body), name = text(body.name, 60);
      const no = await this.cantWrite(a, r, name);
      if (no) return json({ error: no }, 403);
      const st = (await this.storage.get("cfall")) || { n: 0, bytes: 0 };
      if (st.bytes + data.length > FILES_MAX) return json({ error: "there's no room for more right now. Older ones make room every day" }, 507);
      if (await this.limited("cf" + kind + ":" + a.u, PER_DAY[kind], DAY)) return json({ error: "that's the most you can send in one day" }, 429);
      const f = id(), parts = Math.ceil(data.length / PART);
      for (let i = 0; i < parts; i++) await this.storage.put("cfd:" + f + ":" + i, data.slice(i * PART, (i + 1) * PART));
      await this.storage.put("cf:" + f, { room: r.id, u: a.u, kind, at: Date.now(), parts, size: data.length });
      await this.storage.put("cfall", { n: st.n + 1, bytes: st.bytes + data.length });
      const d = { f };
      if (name) d.name = name;
      if (kind === "pic") { d.w = int(body.w, 1, 4000); d.h = int(body.h, 1, 4000); }
      if (kind === "hud") d.mods = int(body.mods, 0, 200);
      if (kind === "replay") d.res = text(body.res, 12);
      return json({ ok: true, id: r.id, line: await this.write(r, a, { k: kind, d }) });
    },

    async fileData(f, m) {
      let data = "";
      for (let i = 0; i < m.parts; i++) data += (await this.storage.get("cfd:" + f + ":" + i)) || "";
      return data;
    },

    async dropFile(f) {
      const m = await this.storage.get("cf:" + f);
      if (!m) return;
      await this.storage.delete(["cf:" + f, ...Array.from({ length: m.parts }, (_, i) => "cfd:" + f + ":" + i)]);
      const st = (await this.storage.get("cfall")) || { n: 0, bytes: 0 };
      await this.storage.put("cfall", { n: Math.max(0, st.n - 1), bytes: Math.max(0, st.bytes - m.size) });
    },

    async dropRoom(r) {
      for (const x of (await this.storage.get("cl:" + r.id)) || []) if (x.d && x.d.f) await this.dropFile(x.d.f);
      await this.storage.delete(["cr:" + r.id, "cl:" + r.id]);
      for (const u of Object.keys(r.m)) await this.inRoom(u, r.id, null);
    },

    /** Once a day: what's older than 30 days goes, and so do the fights of players who left the top. */
    async socialChores(now) {
      const old = now - KEEP;
      for (const [k, f] of await this.storage.list({ prefix: "cf:" })) if (f.at < old) await this.dropFile(k.slice(3));
      for (const r of (await this.storage.list({ prefix: "cr:" })).values()) {
        if (r.at >= old) continue;
        if (r.name) await this.storage.delete("cl:" + r.id); else await this.dropRoom(r);   // a group stays, without its old lines
      }
      for (const k of (await this.storage.list({ prefix: "rpf:" })).keys()) {
        const r = await this.storage.get("rep:" + k.slice(4));
        if (!r || !r.open) await this.storage.delete(k);
      }
      const s = "lb:" + this.season().id + ":", top = new Set((await this.top(s, TOP)).map((r) => r.u));
      for (const [k, rows] of await this.storage.list({ prefix: "lbf:" })) {
        const u = k.slice(4), row = await this.storage.get(s + u);
        const stay = top.has(u) || (row && row.held) ? rows.filter((x) => x.at >= old) : [];
        for (const x of rows) if (!stay.includes(x)) await this.dropFight(x);
        if (!stay.length) await this.storage.delete(k); else if (stay.length !== rows.length) await this.storage.put(k, stay);
      }
    },

    // ---------------------------------------------------------------- the party

    /** Something changed in this party: its players' games ask again. */
    tellParty(p, but) { if (p) for (const u of Object.keys(p.m)) if (u !== but) this.tell(u, "party"); },

    // ---------------------------------------------------------------- leaderboard fights for staff

    /** Is this player high enough for staff to want to see their fights? The odd ones who were taken off count too. */
    async reviewed(u) {
      const s = "lb:" + this.season().id + ":";
      if ((await this.top(s, TOP, 15 * 60_000)).some((r) => r.u === u)) return true;
      const row = await this.storage.get(s + u);
      return !!(row && row.held);
    },

    async boardFight(body) {
      const a = await this.who(body.tok);
      if (!a) return json({ error: "sign in first" }, 401);
      const data = typeof body.data === "string" ? body.data : "", start = int(body.start, 0, 1e14), now = Date.now();
      if (!data || data.length > SIZE.replay || !/^[A-Za-z0-9+/]+=*$/.test(data)) return json({ error: "replay too big" }, 413);
      if (start > now + 60_000 || start < now - 3 * DAY) return json({ error: "too old" }, 400);
      if (!(await this.reviewed(a.u))) return json({ error: "not needed" });
      const k = "lbf:" + a.u, rows = (await this.storage.get(k)) || [];
      if (rows.some((x) => x.start === start)) return json(ok);
      if (await this.limited("lbf:" + a.u, 100, DAY)) return json({ error: "enough for today" }, 429);
      const f = { id: id(), opp: text(body.opp, 16), start, dur: int(body.dur, 0, 1e8), at: now, parts: Math.ceil(data.length / PART), size: data.length };
      for (let i = 0; i < f.parts; i++) await this.storage.put("lbd:" + f.id + ":" + i, data.slice(i * PART, (i + 1) * PART));
      rows.unshift(f);
      rows.sort((x, y) => y.start - x.start);
      for (const x of rows.splice(FIGHTS)) await this.dropFight(x);
      await this.storage.put(k, rows);
      return json(ok);
    },

    async dropFight(x) { await this.storage.delete(Array.from({ length: x.parts }, (_, i) => "lbd:" + x.id + ":" + i)); },

    // ---------------------------------------------------------------- leaderboards that move while you look

    /** What a game says on its open line: only which leaderboard it's looking at. */
    lineSaid(ws, said) {
      const m = typeof said === "string" && said.length < 100 ? /^board (\S+)(?: (\S+))?$/.exec(said) : null;
      if (!m) return;
      ws.serializeAttachment(m[1] === "off" ? null : { s: m[1] === "-" ? null : m[1], e: m[2] && m[2] !== "-" ? m[2] : null, until: Date.now() + WATCH_MS });
    },

    watching() {
      const out = [], now = Date.now();
      if (this.state.getWebSockets) for (const ws of this.state.getWebSockets()) {
        const w = ws.deserializeAttachment ? ws.deserializeAttachment() : null;
        if (w && w.until > now) out.push([ws, w]);
      }
      return out;
    },

    /** This player's row on a leaderboard changed: the kept list moves with it, and so does what people are looking at. */
    rowMoved(prefix, u, row) {
      const c = this.boardCache.get(prefix);
      if (c) {
        c.rows = c.rows.filter((r) => r.u !== u);
        if (!row.held && !this.banOf(u)) c.rows.push(Object.assign({ u }, row));
        this.sortBoard(c.rows);
      }
      this.boardsMoved();
    },

    /** Everyone looking at a leaderboard gets it again, at most every 2 seconds however many fights end. */
    boardsMoved() {
      if (this.boardTimer || !this.watching().length) return;
      this.boardTimer = setTimeout(() => { this.boardTimer = null; this.sendBoards().catch(() => {}); }, 2000);
    },

    async sendBoards() {
      const said = new Map();
      for (const [ws, w] of this.watching()) {
        const k = w.s + "|" + w.e;
        if (!said.has(k)) said.set(k, "board:" + JSON.stringify(await this.boardFor({ season: w.s || undefined, event: w.e || undefined }, false)));
        try { ws.send(said.get(k)); } catch {}
      }
    },
  };

  const DO = {
    // ---- blocking
    block: { async run(a, b) {
      const u = clean(b.u);
      if (!u || u === a.u) return { error: "no such player" };
      const mine = await this.blocks(a.u);
      if (Object.keys(mine).length >= 200) return { error: "you blocked too many players" };
      const p = await this.findPlayer(u), had = await this.friendsOf(a.u);
      mine[u] = had[u] || (p && p.n !== u ? p.n : text(b.n, 16)) || "Player";
      await this.storage.put("bl:" + a.u, mine);
      for (const [x, y] of [[a.u, u], [u, a.u]]) {
        const f = await this.storage.get("fr:" + x);
        if (!f || (!f.f[y] && !f.in[y])) continue;
        delete f.f[y];
        delete f.in[y];
        await this.storage.put("fr:" + x, f);
      }
      return ok;
    } },
    unblock: { async run(a, b) {
      const mine = await this.blocks(a.u);
      delete mine[clean(b.u)];
      await this.storage.put("bl:" + a.u, mine);
      return ok;
    } },

    // ---- chats
    chats: { async run(a) {
      const mine = (await this.storage.get("cu:" + a.u)) || {}, ids = Object.keys(mine), off = await this.blocks(a.u), rooms = [];
      for (let i = 0; i < ids.length; i += 128) for (const r of (await this.storage.get(ids.slice(i, i + 128).map((x) => "cr:" + x))).values()) {
        const me = mine[r.id];
        if (!r.name && Object.keys(r.m).some((u) => Object.hasOwn(off, u))) continue;   // you blocked them
        const o = { id: r.id, m: Object.entries(r.m).map(([u, n]) => ({ u, n, on: this.isOnline(u) && ((this.info.get(u) || {}).fs || 0) > 0 })), at: r.at, by: r.by || "", t: r.t || "", k: r.k || "",
          last: r.last, un: Math.min(LINES, Math.max(0, r.last - (me.r || 0))) };
        if (r.name) { o.name = r.name; o.lead = r.lead; }
        if (me.m) o.mute = true;
        rooms.push(o);
      }
      await this.storage.delete("cn:" + a.u);
      return { rooms: rooms.sort((x, y) => y.at - x.at).slice(0, 60) };
    } },
    chat: { async run(a, b) {
      const r = await this.room(a, b);
      if (!r) return { error: "that chat is gone" };
      if (r.fresh) return { id: r.id, lines: [] };
      const me = ((await this.storage.get("cu:" + a.u)) || {})[r.id] || { r: 0 }, off = await this.blocks(a.u), since = int(b.since, 0, 1e12);
      if (b.read !== false && (me.r || 0) < r.last) await this.inRoom(a.u, r.id, { r: r.last });
      return { id: r.id, last: r.last, lines: (await this.lines(r.id)).filter((x) => x.id > since && !(me.h || []).includes(x.id) && !(x.u && Object.hasOwn(off, x.u))) };
    } },
    chat_say: { async run(a, b) {
      const r = await this.room(a, b);
      const k = ["cross", "where"].includes(b.k) ? b.k : null;
      const t = k ? "" : text(b.text, 256);
      const line = { t };
      if (k === "cross") { line.k = k; line.d = { code: text(b.code, 1500) }; if (!/^[\x21-\x7e]+$/.test(line.d.code)) return { error: "that can't be sent" }; }
      if (k === "where") { line.k = k; line.d = { srv: text(b.srv, 80), dim: text(b.dim, 40), x: int(b.x, -3e7, 3e7), y: int(b.y, -4096, 4096), z: int(b.z, -3e7, 3e7) }; }
      if (!k && !t) return { error: "write something first" };
      const no = await this.cantWrite(a, r, k ? "" : t);
      if (no) return { error: no };
      return { ok: true, id: r.id, line: await this.write(r, a, line) };
    } },
    chat_file: { async run(a, b) {
      const f = typeof b.f === "string" && /^[0-9a-z]{8,30}$/.test(b.f) ? b.f : null, m = f ? await this.storage.get("cf:" + f) : null;
      const r = m ? await this.storage.get("cr:" + m.room) : null;
      if (!r || !Object.hasOwn(r.m, a.u)) return { error: "that's gone" };
      if (this.fast("cfget:" + a.u, 120, 60_000)) return { error: "slow down" };
      return { kind: m.kind, data: await this.fileData(f, m) };
    } },
    chat_group: { async run(a, b) {
      const name = text(b.name, 24), f = await this.friendsOf(a.u), who = [...new Set((Array.isArray(b.players) ? b.players : []).map(clean))].filter((u) => u && u !== a.u);
      if (!name) return { error: "give the group a name" };
      if (!who.length || who.some((u) => !Object.hasOwn(f, u))) return { error: "pick friends for the group" };
      if (who.length > PEOPLE - 1) return { error: "a group has " + PEOPLE + " players at most" };
      const no = await this.cantSay(a, name);
      if (no) return { error: no };
      if (await this.limited("cg:" + a.u, 10, DAY)) return { error: "you made a lot of groups today" };
      const r = { id: "g" + id(), name, lead: a.u, m: { [a.u]: a.n }, last: 0, at: Date.now(), fresh: true };
      for (const u of who) r.m[u] = f[u];
      await this.write(r, a, { k: "sys", t: a.n + " made the group." });
      return { ok: true, id: r.id };
    } },
    chat_set: { async run(a, b) {
      const r = roomId(b.id) ? await this.storage.get("cr:" + b.id) : null;
      if (!r || !Object.hasOwn(r.m, a.u)) return { error: "that chat is gone" };
      if (typeof b.mute === "boolean") { await this.inRoom(a.u, r.id, { m: b.mute ? 1 : 0 }); return ok; }
      if (!r.name) return { error: "that only works in groups" };
      if (b.leave === true) {
        delete r.m[a.u];
        await this.inRoom(a.u, r.id, null);
        const left = Object.keys(r.m);
        if (!left.length) { await this.dropRoom(r); return ok; }
        if (r.lead === a.u) r.lead = left[0];
        await this.write(r, { u: "", n: "" }, { k: "sys", t: a.n + " left." });
        return ok;
      }
      const add = clean(b.add), out = clean(b.out);
      if (add) {
        const f = await this.friendsOf(a.u);
        if (!Object.hasOwn(f, add)) return { error: "you can only add friends" };
        if (r.m[add]) return { error: "they're in already" };
        if (Object.keys(r.m).length >= PEOPLE) return { error: "a group has " + PEOPLE + " players at most" };
        r.m[add] = f[add];
        await this.inRoom(add, r.id, { r: r.last });
        await this.write(r, a, { k: "sys", t: a.n + " added " + f[add] + "." });
        return ok;
      }
      if (r.lead !== a.u) return { error: "only the player who made the group can do that" };
      if (out && r.m[out] && out !== a.u) {
        const n = r.m[out];
        delete r.m[out];
        await this.inRoom(out, r.id, null);
        await this.write(r, a, { k: "sys", t: a.n + " removed " + n + "." });
        this.tell(out, "chat");
        return ok;
      }
      const name = text(b.name, 24);
      if (!name) return { error: "give the group a name" };
      const no = await this.cantSay(a, name);
      if (no) return { error: no };
      r.name = name;
      await this.write(r, a, { k: "sys", t: a.n + " named the group " + name + "." });
      return ok;
    } },
    chat_report: { async run(a, b) {
      const r = roomId(b.id) ? await this.storage.get("cr:" + b.id) : null;
      if (!r || !Object.hasOwn(r.m, a.u)) return { error: "that chat is gone" };
      const all = await this.lines(r.id), at = b.line ? all.findIndex((x) => x.id === b.line) : all.length - 1, l = b.line ? all[at] : null;
      if (b.line && (!l || l.u === a.u)) return { error: "that message is gone" };
      if (await this.limited("rep:" + a.u, this.inGroup(a.n, "Trusted") ? 40 : 8, DAY)) return { error: "too many reports today" };
      const other = l ? l.n : r.name ? r.name : r.m[Object.keys(r.m).find((u) => u !== a.u)];
      const what = l ? (l.k === "pic" ? "a picture" : l.t || "something they sent") : r.name ? "the group chat" : "the chat";
      const x = { id: id(), kind: "chat", by: a.n, bu: a.u, target: text(other, 16), text: "Chat: " + what, at: Date.now(), open: true, v: "", mc: "", server: "",
        lines: all.slice(Math.max(0, at - 19), at + 1).map((y) => ({ n: y.n, t: y.k && y.k !== "sys" ? "(" + ({ pic: "a picture", hud: "a HUD profile", cross: "a crosshair", replay: "a replay", where: "where they are" })[y.k] + ")" : y.t || "", at: y.at })) };
      if (l && l.k === "pic") {
        const m = await this.storage.get("cf:" + l.d.f);
        if (m) { await this.storage.put("rpf:" + x.id, await this.fileData(l.d.f, m)); x.pic = true; }
      }
      await this.storage.put("rep:" + x.id, x);
      await this.trim("rep:", 300);
      if (l) await this.inRoom(a.u, r.id, { h: ((((await this.storage.get("cu:" + a.u)) || {})[r.id] || {}).h || []).concat([l.id]).slice(-LINES) });
      await this.alert("report", a.n + " reported " + x.target + " in a chat.");
      return ok;
    } },

    // ---- the party goes along with its leader
    party_go: { async run(a, b) {
      const p = await this.party(a.u), addr = text(b.addr, 126);
      if (!p || p.lead !== a.u) return { error: "only the party leader can do that" };
      if (!HOST.test(addr) || HOME.test(addr)) return { error: "nobody else can reach that server" };
      if (this.fast("go:" + a.u, 10, 60_000)) return { error: "slow down" };
      p.go = { id: id(), addr, by: a.n, at: Date.now() };
      await this.storage.put("pt:" + p.id, p);
      this.tellParty(p, a.u);
      return ok;
    } },
  };

  const STAFF_DO = {
    fights: { perm: "fights", async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const s = "lb:" + this.season().id + ":", row = await this.storage.get(s + p.u), top = await this.top(s, 1000);
      return { u: p.u, n: p.n, place: top.findIndex((r) => r.u === p.u) + 1, w: row ? row.w : 0, l: row ? row.l : 0, pts: row ? row.pts : 0, held: !!(row && row.held),
        rows: ((await this.storage.get("lbf:" + p.u)) || []).map((x) => ({ id: x.id, opp: x.opp, start: x.start, dur: x.dur, size: x.size })) };
    } },
    fight_get: { perm: "fights", async run(a, b) {
      const u = clean(b.u), x = u ? ((await this.storage.get("lbf:" + u)) || []).find((y) => y.id === b.id) : null;
      if (!x) return { error: "that fight is gone" };
      let data = "";
      for (let i = 0; i < x.parts; i++) data += (await this.storage.get("lbd:" + x.id + ":" + i)) || "";
      return { meta: x, data };
    } },
    report_pic: { perm: "reports", async run(a, b) {
      const data = typeof b.id === "string" ? await this.storage.get("rpf:" + b.id) : null;
      return data ? { data } : { error: "that picture is gone" };
    } },
  };

  return { methods, DO, STAFF_DO };
}
