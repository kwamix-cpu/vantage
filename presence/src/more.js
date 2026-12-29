// Everything 1.3.15-beta.4 added to the check-in server: content the owner edits in game, owner safety tools, support
// tickets and the community features. index.js mixes these methods into the Presence object.
//
// POST /live {"tok", "mc"} -> all content meant for this player ({"v", "c": {collection: [items]}, "upd", ...}).
//   /sync answers "lv", the content's version, so clients only ask again when something changed.
// POST /do {"tok", "do": "<action>", ...} -> the player actions in DO below (friends, clans, tickets, codes, ...).
// GET /owner -> the owner's phone page. It signs in with a one-time code made in the game.

const DAY = 86400000;
const OWNER_PAGE_MS = 7 * DAY;
const HOOK = /^https:\/\/(?:discord|discordapp)\.com\/api\/webhooks\/\d+\/[\w-]+$/;
const HEX = /^#[0-9A-Fa-f]{6}$/;
const PLAYER = /^[A-Za-z0-9_]{1,16}$/;
const ITEM = /^(theme|crosshair|cape|wings):[a-z0-9_-]{1,40}$/;
/** The player's name without what a session adds after it. */
const first = (n) => String(n).split(" ")[0];
const UUID32 = /^[0-9a-f]{32}$/;
const FREE_REQUESTS = 100000;

// What the owner can write in game. A number is a text's longest length, "n" a whole number, "b" yes or no, "c" a colour,
// "j" settings (JSON). Every item can also have who / from / until. priv: only staff who may edit it read it.
export const COLS = {
  flags: { f: { target: 80, text: 160 } },
  rules: { f: { host: 80, off: 1500, text: 160 } },
  notices: { f: { host: 80, text: 240 } },
  guides: { f: { title: 60, text: 3000 } },
  training: { f: { title: 60, text: 3000 }, who: "staff" },
  welcome: { f: { title: 60, text: 1000 } },
  news: { f: { v: 24, title: 60, text: 1500, pic: 120 } },
  tips: { f: { text: 200, when: 12 } },
  coach: { f: { text: 160, when: 12 } },
  looks: { f: { kind: 12, color: "c", text: 80 } },
  library: { f: { name: 40, text: 200, set: "j" } },
  presets: { f: { name: 40, text: 160, set: "j", on: "b" } },
  servers: { f: { name: 40, host: 80, text: 500, pic: 120 } },
  sections: { f: { title: 40, text: 3000, button: 30, link: 200 } },
  langs: { f: { name: 30, words: "j" } },
  sounds: { f: { name: 30, hit: 80, crit: 80, kill: 80, pitch: "n" } },
  themes: { f: { name: 30, a: "c", b: "c", bg: "c", speed: "n" } },
  capes: { f: { name: 30, a: "c", b: "c", c: "c", style: 16, size: 8, flip: "b", shade: "b", mark: 16, mc: "c", spot: 8, msize: 8, edge: 8, ec: "c",
    // 1.3.15-beta.10: numbers for the words above, symbols and texts, a drawing (a letter for each square, and its colours), cloth
    ps: "n", pt: "n", soft: "n", layers: "j", art: 640, pal: 200, es: 8, ew: "n", folds: "n", dark: "n", cloth: "n", shine: "n", wings: 8, inside: 8,
    // 1.3.16: a picture (its id; the picture itself is kept under "img:<id>" and asked for with /live {"pic"}) and what moves
    photo: "j", anim: "j",
    // 1.3.17-beta.11: changes to all colours and where the pattern sits, and a finer drawing
    adj: "j", hd: 5200, hpal: 400,
    // 1.3.17: not released yet, so only staff who may design get it
    hid: "b" } },
  // 1.3.18: wings. w: which picture they have (one of ours, or photo: like a cape's), their colours and what moves on them (anim: like a cape's); hid: like a cape's
  wings: { f: { name: 30, w: "j", hid: "b" } },
  kits: { f: { name: 24, items: 300, mode: 24 } },
  polls: { f: { text: 200, opts: 400, kind: 8 } },
  achievements: { f: { name: 40, text: 120, stat: 16, amount: "n", item: 50 } },
  challenges: { f: { name: 40, stat: 16, amount: "n", item: 50 } },
  giveaways: { f: { name: 60, item: 50, draw: "n", winners: "n" } },
  tours: { f: { name: 60, text: 300, start: "n", size: "n" } },
  week: { f: { name: 16, text: 200 } },
  fight: { f: { replay: 24, text: 200 } },
  verified: { f: { name: 16 } },
  codes: { f: { code: 24, item: 50, uses: "n", days: "n" }, priv: "owner" },
  fixes: { f: { match: 160, text: 300 }, priv: "dashboard" },
  replies: { f: { text: 256 }, priv: "chat" },
  words: { f: { word: 40 }, priv: "moderate" },
  tasks: { f: { text: 200, to: 16, done: "b" }, priv: "chat" },
  groups: { f: { name: 24, names: 4000 }, priv: "owner" },
  // 1.3.17-beta.11: look: its icon, second colour, animation and letters. base: it only changes how one of the standard roles looks
  roles: { f: { name: 16, color: "c", names: 1000, perms: 400, look: "j", base: 12 }, priv: "owner" },
  temp: { f: { name: 16, role: 12 }, priv: "owner" },
  people: { f: { name: 16, add: 400, del: 400 }, priv: "owner" },
};
/** What the designer makes: the owner, and staff with the "design" permission, read and edit these. */
const DESIGNS = ["capes", "wings", "themes", "looks", "sounds"];
/** What others see on a player: it can be unreleased, and says who made it. */
const WORN = ["capes", "wings"];
/** What's in front of a cosmetic's name when it's given, per list. */
const GIVEN = { themes: "theme:", capes: "cape:", wings: "wings:" };
/** The first wings, unreleased until someone releases them. */
const FIRST_WINGS = [["Rose", "rose"], ["Crimson night", "crimson"], ["Moon frost", "frost"]];
const MAX_ITEMS = 100;
const PIC = /^[0-9a-f]{24}$/;
const MAX_PIC = 1_620_000;   // as base64; one stored value holds 2 MB. Moving capes need it to be sharp
const MAX_PICS = 150;
const STATS = new Set(["wins", "fights", "points", "challenges", "invites", "friends"]);

const names = (s) => String(s || "").split(",").map((n) => n.trim().toLowerCase()).filter(Boolean);
/** "Blue Fire" as it's written in a cosmetic: blue-fire. */
const slug = (n) => String(n).toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 40);
const week = (t) => Math.floor((t / DAY + 3) / 7);   // weeks start on Monday

function eq(a, b) {
  if (a.length !== b.length) return false;
  let d = 0;
  for (let i = 0; i < a.length; i++) d |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return d === 0;
}

export function makeMore({ json, text, int, clean, rid, day, TIER, PERMS, STAFF, ONLINE_MS, ROLE_ORDER }) {
  const lines = (s, max) => (typeof s === "string" ? s.replace(/[\u0000-\u0009\u000b-\u001f\u00a7]/g, " ").trim().slice(0, max) : "");
  const id = () => Date.now().toString(36) + rid().slice(0, 4);

  const methods = {
    async loadMore() {
      this.cols = {};
      const all = await this.storage.list({ prefix: "col:" });
      for (const k of Object.keys(COLS)) this.cols[k] = all.get("col:" + k) || [];
      if (!all.has("col:wings")) this.cols.wings = FIRST_WINGS.map(([name, look]) => ({ id: "wings-" + look, name, w: { look }, hid: true, who: "", by: "", maker: "" }));
      this.clanTags = new Map(Object.entries((await this.storage.get("clantags")) || {}));
      this.started = Date.now();
      this.hits = { d: day(Date.now()), n: 0, errors: 0, at: Date.now() };
      const was = await this.storage.get("req:" + this.hits.d);
      if (was) { this.hits.n = was.n; this.hits.errors = was.errors; }
      this.crashTimes = [];
      this.actTimes = new Map();
      this.webTries = [];
      await this.findMakers();
    },

    /** Capes from before 1.3.18-beta.4 only say who changed them last. Who made them is in the audit log; "" when it isn't any more. */
    async findMakers() {
      const capes = this.cols.capes;
      if (capes.every((x) => x.maker !== undefined)) return;
      const log = [...(await this.storage.list({ prefix: "aud:" })).values()].filter((e) => / capes$/.test(e.action)).sort((x, y) => x.at - y.at);
      const made = new Map(), before = (e) => (e.undo && e.undo.c === "capes" ? e.undo.prev : null);
      log.forEach((e, i) => {
        if (e.action !== "added to capes") return;
        const was = before(e), then = i + 1 < log.length ? before(log[i + 1]) : capes;   // the list before it, and the one right after
        const fresh = was && then ? then.filter((x) => !was.some((y) => y.id === x.id)) : capes.filter((x) => x.name === e.target);
        if (fresh.length === 1) made.set(fresh[0].id, e.by);
      });
      for (const x of capes) if (x.maker === undefined) x.maker = first(made.get(x.id) || "");
      await this.saveCol("capes");
    },

    // ---------------------------------------------------------------- how busy the server is

    async countHit(error) {
      const now = Date.now(), d = day(now);
      if (this.hits.d !== d) this.hits = { d, n: 0, errors: 0, at: now };
      if (error) this.hits.errors++; else this.hits.n++;
      if (now - this.hits.at < 60_000) return;
      this.hits.at = now;
      await this.storage.put("req:" + d, { d, n: this.hits.n, errors: this.hits.errors });
      if (this.hits.n > FREE_REQUESTS * 0.8 && this.cfg.busyDay !== d) {
        this.cfg.busyDay = d;
        await this.saveCfg();
        await this.alert("busy", "Vantage's server used 80% of today's free requests.");
      }
    },

    // ---------------------------------------------------------------- who is who

    /** Your role with temporary roles, custom roles, per-person changes and the owner's off switch applied. */
    applyRole(u, n, listed) {
      const low = n.toLowerCase(), now = Date.now();
      let role = listed;
      for (const t of this.cols.temp) {
        if (t.name.toLowerCase() !== low || (t.until && t.until < now)) continue;
        if (t.role !== "owner" && ROLE_ORDER.indexOf(t.role) >= 0 && ROLE_ORDER.indexOf(t.role) < ROLE_ORDER.indexOf(role)) role = t.role;
      }
      if (role === "owner") return { role, perms: this.permsFor(role), staff: true };
      const out = this.cfg.out && this.cfg.out[u];
      if (out) return { role: STAFF.has(role) ? "member" : role, perms: [], staff: false, out: out.why || "the owner signed you out" };
      const perms = new Set(this.permsFor(role));
      for (const r of this.cols.roles) if (!r.base && this.running(r, now) && names(r.names).includes(low)) for (const p of names(r.perms)) if (PERMS.includes(p)) perms.add(p);
      for (const p of this.cols.people) {
        if (p.name.toLowerCase() !== low) continue;
        for (const x of names(p.add)) if (PERMS.includes(x)) perms.add(x);
        for (const x of names(p.del)) perms.delete(x);
      }
      const staff = STAFF.has(role) || perms.size > 0;
      if (this.cfg.freeze && staff) return { role, perms: [], staff: false, out: "staff tools are paused by the owner" };
      return { role, perms: [...perms], staff };
    },

    inGroup(n, group) {
      const g = this.cols.groups.find((x) => x.name.toLowerCase() === group.toLowerCase());
      return !!g && names(g.names).includes(n.toLowerCase());
    },

    myGroups(a) { return a ? this.cols.groups.filter((g) => names(g.names).includes(a.n.toLowerCase())).map((g) => g.name) : []; },

    async tester(a) { return !!a && (["owner", "manager", "dev", "tester"].includes(a.role) || (await this.betaNames()).has(a.n.toLowerCase())); },

    /** Is this meant for this player? "", everyone, players, staff, testers, group:<name> or mc:<version>. */
    fits(who, me) {
      if (!who || who === "everyone") return true;
      if (who === "given") return false;   // themes and capes: only players they were given to
      if (who === "players") return !me.staff;
      if (who === "staff") return me.staff;
      if (who === "testers") return me.tester;
      if (who.startsWith("mc:")) return me.mc === who.slice(3);
      if (who.startsWith("group:")) return me.groups.some((g) => g.toLowerCase() === who.slice(6).toLowerCase());
      return false;
    },

    async viewer(a, mc) {
      return { staff: !!(a && a.staff), tester: await this.tester(a), groups: this.myGroups(a), mc: typeof mc === "string" ? mc : "" };
    },

    running(x, now) { return (!x.from || x.from <= now) && (!x.until || x.until > now); },

    // ---------------------------------------------------------------- content

    async changed() {
      this.cfg.lv = (this.cfg.lv || 0) + 1;
      await this.saveCfg();
    },

    async saveCol(c) {
      await this.storage.put("col:" + c, this.cols[c]);
      await this.changed();
    },

    /** One stored value holds 2 MB at most. */
    fitsStorage(list) { return JSON.stringify(list).length < 1_500_000; },

    cleanItem(c, b) {
      const out = {};
      for (const [k, t] of Object.entries(COLS[c].f)) {
        const v = b[k];
        if (v === undefined || v === null) continue;
        if (t === "n") out[k] = int(v, 0, 1e15);
        else if (t === "b") out[k] = v === true;
        else if (t === "c") { if (HEX.test(v)) out[k] = v; }
        else if (t === "j") { if (typeof v === "object" && JSON.stringify(v).length <= 150000) out[k] = v; }
        else out[k] = t > 400 ? lines(v, t) : text(v, t);
      }
      const who = text(b.who, 40);
      out.who = COLS[c].who || (/^(players|staff|testers|given|mc:[0-9.]{1,10}|group:.{1,24})$/.test(who) ? who : "");
      if (b.from) out.from = int(b.from, 0, 1e15);
      if (b.until) out.until = int(b.until, 0, 1e15);
      return out;
    },

    /** What's wrong with an item, or null. */
    badItem(c, x) {
      const first = Object.keys(COLS[c].f)[0];
      if (!x[first] && x[first] !== 0) return "fill in the first box";
      if (["temp", "people", "verified", "week"].includes(c) && !PLAYER.test(x.name)) return "that isn't a player name";
      if (c === "temp" && !["manager", "dev", "admin", "mod", "creator", "tester", "partner"].includes(x.role)) return "pick a role";
      if (c === "temp" && !x.until) return "pick when it ends";
      if (x.item && !ITEM.test(x.item)) return "that isn't a cosmetic, like theme:gold";
      if (c === "codes" && !x.item) return "pick what the code gives";
      if (c === "codes" && !/^[A-Za-z0-9-]{4,24}$/.test(x.code)) return "a code is 4 to 24 letters and numbers";
      if (c === "polls" && (x.opts || "").split("|").filter((o) => o.trim()).length < 2) return "give at least two answers";
      if (x.pic && !/^[\w./-]+\.png$/i.test(x.pic) || x.pic && x.pic.includes("..")) return "a picture is a .png in the Vantage repo, like pictures/new.png";
      if (c === "sections" && x.link && !/^https:\/\//.test(x.link)) return "a link starts with https://";
      if ((c === "achievements") && !STATS.has(x.stat)) return "pick what it counts";
      if (c === "themes" && !(x.a && x.b)) return "pick two colours";
      if (c === "capes" && !(x.a && x.b)) return "pick two colours";
      if (c === "capes" && x.layers && !(Array.isArray(x.layers) && x.layers.length <= 16 && JSON.stringify(x.layers).length <= 20000)) return "that's too many symbols and texts";
      if (c === "capes" && x.art && !(/^[.a-x]{1,640}$/.test(x.art) && /^[0-9A-F]{6}(,[0-9A-F]{6}){0,23}$/.test(x.pal || ""))) return "that drawing can't be read";
      if (c === "capes" && x.photo && !(PIC.test(x.photo.id) && JSON.stringify(x.photo).length <= 900)) return "that picture can't be read";
      if (c === "capes" && x.anim && JSON.stringify(x.anim).length > 1400) return "that can't move like that";
      if (c === "capes" && x.hd && !(/^([.a-zA-Z]\d{0,4})+$/.test(x.hd) && x.hd.length < 5200 && /^[0-9A-F]{6}(,[0-9A-F]{6}){0,51}$/.test(x.hpal || ""))) return "that drawing can't be read";
      if (c === "capes" && x.adj && JSON.stringify(x.adj).length > 200) return "those colours can't be read";
      if (c === "wings" && !(x.w && /^[a-z]{1,12}$/.test(x.w.look) && JSON.stringify(x.w).length <= 1400)) return "pick how the wings look";
      if (c === "wings" && x.w.photo && !PIC.test(x.w.photo.id)) return "that picture can't be read";
      if (c === "roles" && x.look && JSON.stringify(x.look).length > 400) return "that look can't be read";
      if (c === "roles" && x.base && !ROLE_ORDER.includes(x.base)) return "pick a role";
      if (c === "giveaways" && !(x.draw > Date.now())) return "pick when the winner is drawn";
      return null;
    },

    // ---------------------------------------------------------------- pictures on capes

    /** Keeps a picture (a PNG as base64) under a name made from what's in it. Its id, or null when it isn't one. */
    async keepPicture(b64) {
      if (typeof b64 !== "string" || b64.length > MAX_PIC || !/^[A-Za-z0-9+/]+={0,2}$/.test(b64)) return null;
      let bytes;
      try { bytes = Uint8Array.from(atob(b64), (ch) => ch.charCodeAt(0)); } catch { return null; }
      const side = (i) => ((bytes[i] << 24) | (bytes[i + 1] << 16) | (bytes[i + 2] << 8) | bytes[i + 3]) >>> 0;
      if (bytes.length < 60 || side(0) !== 0x89504e47 || side(4) !== 0x0d0a1a0a || side(12) !== 0x49484452) return null;
      if (!side(16) || !side(20) || side(16) > 1024 || side(20) > 20_000) return null;
      const id = [...new Uint8Array(await crypto.subtle.digest("SHA-256", bytes))].slice(0, 12).map((v) => v.toString(16).padStart(2, "0")).join("");
      const all = (await this.storage.get("imgs")) || {};
      if (!all[id]) {
        await this.storage.put("img:" + id, b64);
        const used = new Set([...this.cols.capes, ...this.cols.wings.map((x) => x.w || {})].map((x) => x.photo && x.photo.id));
        const old = Object.keys(all).filter((k) => !used.has(k)).sort((x, y) => all[x] - all[y]);   // ones nothing wears go first
        while (Object.keys(all).length >= MAX_PICS && old.length) { const k = old.shift(); delete all[k]; await this.storage.delete("img:" + k); }
      }
      all[id] = Date.now();
      await this.storage.put("imgs", all);
      return id;
    },

    /** Everything for this player, already filtered. */
    async live(body) {
      if (body.pic !== undefined) {
        const pic = PIC.test(body.pic) ? await this.storage.get("img:" + body.pic) : null;
        return json(pic ? { pic } : { error: "that picture is gone" });
      }
      const a = await this.who(body.tok), now = Date.now();
      const me = await this.viewer(a, body.mc);
      if (body.lang) {   // the words of one language, only when a player picks it
        const g = this.cols.langs.find((x) => x.id === body.lang && this.running(x, now) && this.fits(x.who, me));
        return json(g ? { words: g.words || {} } : { error: "that language is gone" });
      }
      const c = {};
      for (const [k, def] of Object.entries(COLS)) {
        if (def.priv) continue;
        const rows = this.cols[k].filter((x) => this.running(x, now) && (k !== "presets" || x.on) && this.fits(x.who, me));
        if (rows.length) c[k] = rows;
      }
      if (c.langs) c.langs = c.langs.map((x) => ({ id: x.id, name: x.name, by: x.by }));
      const has = a ? await this.owned(a, me) : new Set(), designs = this.designs(a);
      for (const k of ["themes", ...WORN]) {   // capes and wings all go along: other players may wear one you don't have
        const rows = this.cols[k].filter((x) => !x.hid || designs).map((x) => Object.assign({}, x, { own: has.has(x.id) || x.hid === true || (!a && WORN.includes(k) && this.open(x, now)) })).filter((x) => WORN.includes(k) || x.own || (!a && !x.who));
        if (rows.length) c[k] = rows; else delete c[k];
      }
      if (c.giveaways) c.giveaways = await Promise.all(c.giveaways.map(async (g) => Object.assign({}, g,
        a ? { joined: !!(await this.storage.get("gw:" + g.id + ":" + a.u)) } : {})));
      if (c.polls) c.polls = await Promise.all(c.polls.map(async (p) => {
        const mine = a ? await this.storage.get("vote:" + p.id + ":" + a.u) : undefined;
        const out = Object.assign({}, p);
        if (mine !== undefined) { out.mine = mine; out.tally = (await this.storage.get("tally:" + p.id)) || []; }
        return out;
      }));
      if (c.tours) c.tours = await Promise.all(c.tours.map(async (t) => Object.assign({}, t, { state: await this.tourState(t.id) })));
      const tags = [];
      const rl = [];
      for (const r of this.cols.roles) {
        if (!this.running(r, now)) continue;
        if (r.base) rl.push({ base: r.base, text: r.name, color: r.color, look: r.look });
        else for (const n of names(r.names)) tags.push({ n, text: r.name, color: r.color || "#FFFFFF", look: r.look });
      }
      for (const t of this.cfg.ttags || []) if (t.until > now) tags.push(t);
      const temp = this.cols.temp.filter((t) => t.until > now).map((t) => ({ n: t.name, role: t.role, until: t.until }));
      const out = { v: this.cfg.lv || 0, c, tags, rl, temp, groups: me.groups, tester: me.tester, staff: me.staff, upd: this.cfg.upd || {},
        apply: !!this.cfg.apply, points: this.points(), invite: this.cfg.invite || null };
      if (a) {
        out.ach = await this.achievements(a);   // first: it can hand out cosmetics
        out.cos = (await this.cosmetics(a.u)).concat(this.everyone());
        out.done = (await this.storage.get("chd:" + day(now) + ":" + a.u)) || [];
      }
      return json(out);
    },

    // ---------------------------------------------------------------- cosmetics handed out by the server

    async cosmetics(u) {
      const now = Date.now(), all = (await this.storage.get("cos:" + u)) || [];
      return all.filter((c) => !c.until || c.until > now);
    },

    /** What a giveaway unlocked for everyone, while it runs. */
    everyone() {
      const g = this.cfg.give;
      return g && (!g.until || g.until > Date.now()) ? g.items.map((item) => ({ item, until: g.until })) : [];
    },

    /** May this player design? They're the only ones who get capes that aren't released. */
    designs(a) { return !!a && (a.role === "owner" || (a.perms || []).includes("design")); },

    /** Ids of the owner-made themes, capes and wings this player may use: open to them, or given to them. */
    async owned(a, me) {
      const got = new Set((await this.cosmetics(a.u)).concat(this.everyone()).map((c) => c.item)), out = new Set(), now = Date.now(), gifts = this.cfg.gifts;
      if (gifts) {
        for (const x of Object.hasOwn(gifts.names, a.n.toLowerCase()) ? gifts.names[a.n.toLowerCase()] : []) got.add(x);
        if (!gifts.until || gifts.until > now) for (const x of gifts.everyone) got.add(x);
      }
      for (const [k, pre] of Object.entries(GIVEN))
        for (const x of this.cols[k])
          if (a.role === "owner" || got.has(pre + slug(x.name)) || (this.running(x, now) && this.fits(x.who, me))) out.add(x.id);
      return out;
    },

    /** Released, on now and for everyone: anybody may wear it, signed in or not. */
    open(x, now) { return !x.hid && !x.who && this.running(x, now); },

    /** Ids of the capes, or wings, others see on this player when they wear one. Unreleased ones only on players who design. */
    async wearable(a, me, c = "capes") {
      const now = Date.now();
      if (!a) return new Set(this.cols[c].filter((x) => this.open(x, now)).map((x) => x.id));
      const has = await this.owned(a, me), designs = this.designs(a);
      return new Set(this.cols[c].filter((x) => (x.hid ? designs : has.has(x.id))).map((x) => x.id));
    },

    /** What this player owns changed: their game asks again. Kept in storage, since this object may be unloaded before they check in. */
    async renew(u) {
      await this.storage.put("fresh:" + u, 1);
      this.poke(u);
    },

    /** "cape:red-dragon" as "the Red dragon cape". */
    itemName(item) {
      const [kind, id] = item.split(":"), x = (this.cols[kind === "wings" ? kind : kind + "s"] || []).find((c) => slug(c.name) === id), s = id.replace(/[-_]/g, " ");
      return "the " + (x ? x.name : s.charAt(0).toUpperCase() + s.slice(1)) + " " + kind;
    },

    /** by: the player's name when staff gave it, so the staff page can list it. */
    async grant(u, item, days, by) {
      const have = (await this.cosmetics(u)).filter((c) => c.item !== item);
      have.push(Object.assign({ item, until: days > 0 ? Date.now() + days * DAY : 0 }, by ? { n: by } : {}));
      await this.storage.put("cos:" + u, have.slice(-60));
      await this.renew(u);
    },

    async achievements(a) {
      const got = (await this.storage.get("ach:" + a.u)) || [];
      const st = (this.info.get(a.u) || {}).st || {};
      const row = await this.storage.get("lb:" + this.season().id + ":" + a.u);
      const val = { wins: st.w || 0, fights: st.f || 0, points: row ? row.pts : 0, challenges: (await this.storage.get("chn:" + a.u)) || 0,
        invites: (await this.storage.get("invn:" + a.u)) || 0, friends: Object.keys(((await this.storage.get("fr:" + a.u)) || { f: {} }).f).length };
      let added = false;
      for (const x of this.cols.achievements) {
        if (got.includes(x.id) || !(x.amount > 0) || (val[x.stat] || 0) < x.amount) continue;
        got.push(x.id);
        added = true;
        if (x.item) await this.grant(a.u, x.item, 0);
        await this.deliver(a.u, { k: "sys", text: "Achievement: " + x.name + (x.item ? " (you got a cosmetic!)" : ""), at: Date.now() });
      }
      if (added) await this.storage.put("ach:" + a.u, got);
      return { got, val };
    },

    // ---------------------------------------------------------------- alerts, Discord, activity

    async alert(kind, t) {
      const list = (await this.storage.get("alerts")) || [];
      list.push({ kind, text: t, at: Date.now() });
      await this.storage.put("alerts", list.slice(-50));
      if ((this.cfg.alertOff || []).includes(kind)) return;
      for (const u of Object.keys(this.cfg.owners || {})) await this.deliver(u, { k: "alert", text: t, at: Date.now() });
      if (kind === "report" || kind === "ticket") await this.discord("reports", t);
    },

    /** Posts to the owner's Discord channel, if they set one up and want this kind there. Never fails the action. */
    async discord(kind, t) {
      const h = this.cfg.hook;
      if (!h || !h.on.includes(kind)) return;
      try {
        await fetch(h.url, { method: "POST", headers: { "content-type": "application/json" },
          body: JSON.stringify({ username: "Vantage", content: t.slice(0, 1800), allowed_mentions: { parse: [] } }) });
      } catch {}
    },

    async activity(name, action) {
      const k = "sa:" + week(Date.now());
      const all = (await this.storage.get(k)) || {};
      const mine = all[name] || (all[name] = {});
      mine[action] = (mine[action] || 0) + 1;
      await this.storage.put(k, all);
    },

    /** Too many blocks, messages or popups in a minute: that staff member is paused and the owner told. */
    async spamming(a, action) {
      if (a.role === "owner" || !["block", "unblock", "dm", "announce", "push", "tier_reset", "warn"].includes(action)) return false;
      const now = Date.now(), t = (this.actTimes.get(a.u) || []).filter((x) => now - x < 60_000);
      t.push(now);
      this.actTimes.set(a.u, t);
      if (t.length <= 12) return false;
      await this.lockOut(a.u, a.n, "paused: too many actions in a minute");
      await this.alert("staff", a.n + " was paused by the spam guard (" + t.length + " actions in a minute). Let them back in on Staff > Safety.");
      return true;
    },

    async lockOut(u, n, why) {
      this.cfg.out = this.cfg.out || {};
      this.cfg.out[u] = { n, why, at: Date.now() };
      await this.saveCfg();
    },

    /** After a sign-in: new PCs, long absences, past names, and who the owners are. */
    async signedIn(u, n, listed, pc) {
      const now = Date.now();
      const nk = "names:" + u, past = (await this.storage.get(nk)) || [];
      if (!past.length || past[past.length - 1].n !== n) await this.storage.put(nk, past.concat([{ n, at: now }]).slice(-20));
      const { role } = this.applyRole(u, n, listed);
      if (role === "owner" && (!this.cfg.owners || this.cfg.owners[u] !== n)) {
        this.cfg.owners = Object.assign(this.cfg.owners || {}, { [u]: n });
        await this.saveCfg();
      } else if (role !== "owner" && this.cfg.owners && this.cfg.owners[u]) {
        delete this.cfg.owners[u];
        await this.saveCfg();
      }
      if (!STAFF.has(role)) return;
      const seen = (await this.storage.get("staff:" + u)) || { pcs: [], at: 0 };
      const idle = this.cfg.idle === undefined ? 30 : this.cfg.idle;
      if (role !== "owner" && idle > 0 && seen.at && now - seen.at > idle * DAY && !(this.cfg.out && this.cfg.out[u])) {
        await this.lockOut(u, n, "away for over " + idle + " days");
        await this.alert("staff", n + " came back after " + Math.floor((now - seen.at) / DAY) + " days, so their staff tools are off until you let them back in.");
      }
      const mark = typeof pc === "string" && /^[0-9a-f]{32}$/.test(pc) ? await this.hash(u + pc) : "none";
      if (!seen.pcs.includes(mark)) {
        if (seen.pcs.length) {
          await this.alert("signin", n + " (" + role + ") signed in from a new PC.");
          await this.deliver(u, { k: "sys", text: "Your staff account signed in from a new PC. If that wasn't you, tell the owner right away.", at: now });
        }
        seen.pcs = seen.pcs.concat([mark]).slice(-10);
      }
      seen.at = now;
      seen.n = n;
      await this.storage.put("staff:" + u, seen);
    },

    // ---------------------------------------------------------------- the owner's PIN

    async pinHash(u, pin) {
      const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(String(pin)), "PBKDF2", false, ["deriveBits"]);
      const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt: new TextEncoder().encode("vantage-pin:" + u), iterations: 100000 }, key, 256);
      return [...new Uint8Array(bits)].map((x) => x.toString(16).padStart(2, "0")).join("");
    },

    /** null when fine; otherwise what to answer. A right PIN counts for 10 minutes on this sign-in. */
    async pinWrong(a, b) {
      const want = this.cfg.pins && this.cfg.pins[a.u];
      if (!want) return null;
      const t = this.tokens.get(b.tok), now = Date.now();
      if (t.pinOk > now) return null;
      if (b.pin === undefined || b.pin === "") return { error: "type your PIN first", pin: true };
      const tries = (await this.storage.get("pint:" + a.u)) || { n: 0, at: 0 };
      if (tries.n >= 5 && now - tries.at < 15 * 60000) return { error: "too many wrong PINs, wait 15 minutes", pin: true };
      if (now - tries.at >= 15 * 60000) tries.n = 0;
      if (!eq(await this.pinHash(a.u, b.pin), want)) {
        await this.storage.put("pint:" + a.u, { n: tries.n + 1, at: now });
        if (tries.n + 1 === 5) await this.alert("signin", "Someone typed " + a.n + "'s PIN wrong 5 times.");
        return { error: "wrong PIN", pin: true };
      }
      await this.storage.delete("pint:" + a.u);
      t.pinOk = now + 10 * 60000;
      return null;
    },

    // ---------------------------------------------------------------- messages between players

    /** Why this player can't send this text, or null. */
    async cantSay(a, t) {
      if (this.banOf(a.u) && this.banOf(a.u).scope !== "board") return "you're blocked from Vantage's online features";
      const m = this.cfg.mutes && this.cfg.mutes[a.u], now = Date.now();
      if (m && (!m.until || m.until > now)) {
        if (!m.slow) return "the Vantage team muted you" + (m.reason ? ": " + m.reason : "");
        if (now - (m.last || 0) < m.slow * 1000) return "wait a bit, you can send one message every " + m.slow + " seconds";
        m.last = now;
      }
      const low = t.toLowerCase();
      if (this.cols.words.some((w) => w.word && low.includes(w.word.toLowerCase()))) return "that has a word that isn't allowed on Vantage";
      return null;
    },

    isOnline(u) { const t = this.seen.get(u), i = this.info.get(u); return t !== undefined && Date.now() - t <= ONLINE_MS && !(i && i.van); },

    points() { return Object.assign({ win: 3, loss: 0, streak: 0, every: 5 }, this.cfg.points || {}); },

    async tourState(t) { return (await this.storage.get("tour:" + t)) || { players: [], rounds: [] }; },

    /** Moves winners on: a full round makes the next one; an odd player gets a free pass. */
    nextRound(st) {
      const r = st.rounds[st.rounds.length - 1];
      if (!r || r.some((m) => m.w === undefined)) return;
      const on = r.map((m) => (m.w === 0 ? m.a : m.b));
      if (on.length === 1) { st.winner = on[0]; return; }
      st.rounds.push(pairs(on));
      methods.nextRound(st);
    },

    // ---------------------------------------------------------------- things that happen by themselves

    async chores(now) {
      // a giveaway's time is up: draw the winners
      for (const g of [...this.cols.giveaways]) {
        if (g.draw > now || g.drawn) continue;
        const keys = [...(await this.storage.list({ prefix: "gw:" + g.id + ":" }))];
        const won = [];
        while (keys.length && won.length < Math.max(1, g.winners || 1)) {
          const r = crypto.getRandomValues(new Uint32Array(1))[0] % keys.length;
          won.push(keys.splice(r, 1)[0]);
        }
        for (const [k] of won) {
          const u = k.slice(k.lastIndexOf(":") + 1);
          if (g.item) await this.grant(u, g.item, 0);
          await this.deliver(u, { k: "sys", text: "You won the giveaway: " + g.name + "!", at: now });
        }
        g.drawn = won.map(([, n]) => n).join(", ") || "nobody joined";
        g.until = now + 3 * DAY;
        await this.saveCol("giveaways");
        if (won.length) await this.say(g.drawn + " won the " + g.name + " giveaway!", "chat", 24, "Vantage");
      }
      // events that repeat
      let moved = false;
      for (const e of [...(this.cfg.events || [])]) {
        if (!e.every || e.end > now || e.next) continue;
        const step = e.every * DAY;
        let start = e.start + step;
        while (start + (e.end - e.start) <= now) start += step;
        this.cfg.events.push({ id: id(), name: e.name, kind: e.kind, start, end: start + (e.end - e.start), by: e.by, every: e.every });
        e.next = true;
        delete e.every;
        moved = true;
      }
      if (moved) { this.cfg.events = this.cfg.events.slice(-20); await this.saveCfg(); }
      // once a day: a backup, and Monday's report for Discord
      const d = day(now);
      if (this.cfg.dayDone !== d) {
        this.cfg.dayDone = d;
        await this.saveCfg();
        await this.backup("Daily backup", "Vantage", true);
        await this.socialChores(now);
        const old = [...(await this.storage.list({ prefix: "du:", limit: 1000 })).keys()].filter((k) => k.slice(3, 13) < day(now - 2 * DAY));
        for (let i = 0; i < old.length; i += 128) await this.storage.delete(old.slice(i, i + 128));
        if (new Date(now).getUTCDay() === 1) {
          const r = await this.report7(now - DAY);
          await this.discord("weekly", "**Vantage last week**\n" + r.players + " players, busiest day " + r.peak + " online, " + r.reports + " reports, " + r.crashes + " different crashes.");
        }
      }
    },

    async say(t, style, hours, by, who, from) {
      const now = Date.now();
      const bc = (this.cfg.bc || []).filter((x) => !x.until || x.until > now);
      const b = { id: id(), text: t, style, until: (from || now) + hours * 3600000, by };
      if (who) b.who = who;
      if (from) b.from = from;
      bc.push(b);
      this.cfg.bc = bc.slice(-20);
      await this.saveCfg();
      return b.id;
    },

    async backup(name, by, auto) {
      const b = { id: id(), name, by, auto: !!auto, at: Date.now(), cfg: JSON.parse(JSON.stringify(this.cfg)) };
      for (const k of ["pins", "hook", "out", "owners"]) delete b.cfg[k];   // safety settings aren't part of a backup
      await this.storage.put("bk:" + b.id, b);
      for (const c of Object.keys(COLS)) if (this.cols[c].length) await this.storage.put("bkc:" + b.id + ":" + c, this.cols[c]);
      const all = [...(await this.storage.list({ prefix: "bk:" }))].sort((x, y) => x[1].at - y[1].at);
      const autos = all.filter((x) => x[1].auto), mine = all.filter((x) => !x[1].auto);
      const drop = autos.slice(0, Math.max(0, autos.length - 7)).concat(mine.slice(0, Math.max(0, mine.length - 10))).map((x) => x[0]);
      for (const k of drop) await this.storage.delete([k, ...Object.keys(COLS).map((c) => "bkc:" + k.slice(3) + ":" + c)]);
      return b.id;
    },

    async report7(now) {
      const days = [...(await this.storage.list({ prefix: "day:" })).values()].filter((x) => x.d > day(now - 7 * DAY) && x.d <= day(now));
      const since = now - 7 * DAY;
      const reps = [...(await this.storage.list({ prefix: "rep:" })).values()].filter((r) => r.at > since);
      const tks = [...(await this.storage.list({ prefix: "tk:" })).values()].filter((r) => r.at > since);
      const cr = [...(await this.storage.list({ prefix: "crash:" })).values()].filter((c) => c.at > since);
      const news = days.reduce((s, x) => s + (x.fresh || 0), 0);
      return { days, players: days.reduce((s, x) => s + x.uniq, 0), peak: days.reduce((m, x) => Math.max(m, x.peak), 0), fresh: news,
        reports: reps.length, openReports: reps.filter((r) => r.open).length, tickets: tks.length, crashes: cr.length,
        staff: (await this.storage.get("sa:" + week(now))) || {} };
    },

    // ---------------------------------------------------------------- the phone page

    async webLogin(body) {
      const now = Date.now();
      this.webTries = this.webTries.filter((t) => now - t < 60_000);
      if (this.webTries.length >= 20) return json({ error: "too many tries, wait a minute" }, 429);
      this.webTries.push(now);
      const code = typeof body.code === "string" ? body.code.toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
      const c = code.length === 8 ? await this.storage.get("web:" + code) : null;
      if (c) await this.storage.delete("web:" + code);
      if (!c || c.exp < now) return json({ error: "that code is wrong or too old" }, 403);
      const tok = rid() + rid(), v = { u: c.u, n: c.n, exp: now + OWNER_PAGE_MS, web: true };
      this.tokens.set(tok, v);
      await this.storage.put("tok:" + tok, v);
      await this.alert("signin", c.n + " opened the phone page.");
      return json({ tok, name: c.n });
    },

    // ---------------------------------------------------------------- player actions

    async doPlayer(body) {
      const a = await this.who(body.tok);
      if (!a) return json({ error: "sign in first" }, 401);
      const act = Object.hasOwn(DO, body.do) ? DO[body.do] : null;
      if (!act) return json({ error: "unknown action" }, 400);
      const ban = this.banOf(a.u);
      if (ban && ban.scope !== "board" && !act.blocked) return json({ error: "you're blocked from Vantage's online features" }, 403);
      return json(await act.run.call(this, a, body));
    },

    async usage(a, b) {
      const k = "use:" + week(Date.now()), mark = "usd:" + a.u;
      if ((await this.storage.get(mark)) === week(Date.now())) return { ok: true };
      await this.storage.put(mark, week(Date.now()));   // only that you sent it this week; the numbers don't say who
      const u = (await this.storage.get(k)) || { n: 0, mods: {}, set: {} };
      u.n++;
      for (const m of (Array.isArray(b.mods) ? b.mods : []).slice(0, 80)) if (typeof m === "string" && /^[\w .:&'/-]{1,40}$/.test(m) && (u.mods[m] || Object.keys(u.mods).length < 200)) u.mods[m] = (u.mods[m] || 0) + 1;
      for (const m of (Array.isArray(b.set) ? b.set : []).slice(0, 300)) if (typeof m === "string" && /^[\w.:-]{1,60}$/.test(m) && (u.set[m] || Object.keys(u.set).length < 1500)) u.set[m] = (u.set[m] || 0) + 1;
      await this.storage.put(k, u);
      return { ok: true };
    },

    async party(u) { const p = await this.storage.get("pm:" + u); return p ? (await this.storage.get("pt:" + p)) || null : null; },

    async leaveParty(u) {
      const p = await this.party(u);
      await this.storage.delete("pm:" + u);
      if (!p) return;
      delete p.m[u];
      delete p.go;
      this.tell(u, "party");
      const left = Object.keys(p.m);
      if (!left.length) { await this.storage.delete(["pt:" + p.id, "pc:" + p.id]); return; }
      if (p.lead === u) p.lead = left[0];
      await this.storage.put("pt:" + p.id, p);
      this.tellParty(p);
    },

    async clan(u) { const c = await this.storage.get("cm:" + u); return c ? (await this.storage.get("clan:" + c)) || null : null; },

    async setTag(u, tag) {
      if (tag) this.clanTags.set(u, tag); else this.clanTags.delete(u);
      await this.storage.put("clantags", Object.fromEntries(this.clanTags));
    },

    async lineIn(key, a, t) {
      const c = (await this.storage.get(key)) || [];
      c.push({ id: (c.length ? c[c.length - 1].id : 0) + 1, n: a.n, text: t, at: Date.now() });
      await this.storage.put(key, c.slice(-60));
    },

    async card(p) {
      const s = this.season(), row = await this.storage.get("lb:" + s.id + ":" + p.u), inf = this.info.get(p.u), pf = await this.storage.get("pf:" + p.u);
      const st = (inf && inf.st) || (pf && pf.st) || null, ov = (this.cfg.overrides || {})[p.u], r = this.ranks.get(p.u);
      const c = await this.clan(p.u);
      return { n: p.n, st, w: row ? row.w : 0, l: row ? row.l : 0, pts: row ? row.pts : 0, tier: ov ? ov.tier : (this.cfg.hidetier || {})[p.u] ? null : (r && r.o) || (row && row.tier) || null,
        clan: c ? c.name : null, verified: this.isVerified(p.n), ach: ((await this.storage.get("ach:" + p.u)) || []).length };
    },
  };

  function pairs(list) {
    const out = [];
    for (let i = 0; i < list.length; i += 2) out.push(i + 1 < list.length ? { a: list[i], b: list[i + 1] } : { a: list[i], b: null, w: 0 });
    return out;
  }

  const ok = { ok: true };
  const PROFILES = 10;   // how many one player can share

  /** What players can do. blocked: also for players blocked from online features. */
  const DO = {
    vote: { async run(a, b) {
      const p = this.cols.polls.find((x) => x.id === b.id);
      if (!p || !this.running(p, Date.now()) || !this.fits(p.who, await this.viewer(a, b.mc))) return { error: "that vote is over" };
      const n = p.opts.split("|").filter((o) => o.trim()).length, i = int(b.i, 0, n - 1), k = "vote:" + p.id + ":" + a.u;
      if ((await this.storage.get(k)) !== undefined) return { error: "you already voted" };
      const t = (await this.storage.get("tally:" + p.id)) || Array(n).fill(0);
      t[i] = (t[i] || 0) + 1;
      await this.storage.put(k, i);
      await this.storage.put("tally:" + p.id, t);
      return { ok: true, tally: t };
    } },
    giveaway: { async run(a, b) {
      const g = this.cols.giveaways.find((x) => x.id === b.id);
      if (!g || g.drawn || g.draw < Date.now() || !this.fits(g.who, await this.viewer(a, b.mc))) return { error: "that giveaway is over" };
      await this.storage.put("gw:" + g.id + ":" + a.u, a.n);
      return ok;
    } },
    code: { async run(a, b) {
      if (await this.limited("code:" + a.u, 10, 3600000)) return { error: "too many tries, wait an hour" };
      const c = this.cols.codes.find((x) => x.code.toLowerCase() === text(b.code, 24).toLowerCase());
      if (!c || !this.running(c, Date.now())) return { error: "that code doesn't work" };
      const k = "used:" + c.id + ":" + a.u;
      if (await this.storage.get(k)) return { error: "you already used that code" };
      if (c.uses && (c.used || 0) >= c.uses) return { error: "that code is used up" };
      c.used = (c.used || 0) + 1;
      await this.storage.put("col:codes", this.cols.codes);
      await this.storage.put(k, 1);
      await this.grant(a.u, c.item, c.days || 0);
      return { ok: true, item: c.item, days: c.days || 0 };
    } },
    challenge: { async run(a, b) {
      const c = this.cols.challenges.find((x) => x.id === b.id), k = "chd:" + day(Date.now()) + ":" + a.u;
      if (!c || !this.running(c, Date.now()) || int(b.val, 0, 1e6) < c.amount) return { error: "not done yet" };
      const done = (await this.storage.get(k)) || [];
      if (done.includes(c.id)) return { error: "already done today" };
      await this.storage.put(k, done.concat([c.id]));
      await this.storage.put("chn:" + a.u, ((await this.storage.get("chn:" + a.u)) || 0) + 1);
      if (c.item) await this.grant(a.u, c.item, 0);
      return { ok: true, item: c.item || null };
    } },
    invite: { async run(a, b) {
      let mine = await this.storage.get("invc:" + a.u);
      if (!mine) {
        mine = rid().slice(0, 8).toUpperCase();
        await this.storage.put("invc:" + a.u, mine);
        await this.storage.put("inv:" + mine, { u: a.u, n: a.n });
      }
      const n = (await this.storage.get("invn:" + a.u)) || 0;
      if (!b.code) return { code: mine, n, by: (await this.storage.get("invby:" + a.u)) || null };
      if (await this.limited("inv:" + a.u, 10, 3600000)) return { error: "too many tries, wait an hour" };
      const from = await this.storage.get("inv:" + text(b.code, 8).toUpperCase());
      if (!from || from.u === a.u) return { error: "that invite code doesn't work" };
      if (await this.storage.get("invby:" + a.u)) return { error: "you already used an invite" };
      const first = await this.storage.get("first:" + a.u);
      if (!first || Date.now() - first > 7 * DAY) return { error: "invites are for players new to Vantage" };
      await this.storage.put("invby:" + a.u, from.n);
      const c = ((await this.storage.get("invn:" + from.u)) || 0) + 1, r = this.cfg.invite;
      await this.storage.put("invn:" + from.u, c);
      const won = r && r.item && c === (r.need || 1);
      if (won) await this.grant(from.u, r.item, 0);
      await this.deliver(from.u, { k: "sys", text: a.n + " joined Vantage with your invite" + (won ? ", and you got a cosmetic!" : "."), at: Date.now() });
      return { ok: true, from: from.n };
    } },

    // ---- help tickets, block appeals and staff applications
    ticket: { blocked: true, async run(a, b) {
      const kind = ["help", "appeal", "apply"].includes(b.kind) ? b.kind : "help", t = lines(b.text, 800), ban = this.banOf(a.u);
      if (!t) return { error: "write something first" };
      if (kind !== "appeal" && ban && ban.scope !== "board") return { error: "you can only send an appeal while you're blocked" };
      if (kind === "appeal" && !ban) return { error: "you aren't blocked" };
      if (kind === "apply" && !this.cfg.apply) return { error: "staff applications are closed" };
      const mine = [...(await this.storage.list({ prefix: "tk:" })).values()].filter((x) => x.bu === a.u);
      if (kind === "appeal" && mine.some((x) => x.kind === "appeal" && x.ban === ban.at)) return { error: "you already appealed this block" };
      if (kind !== "appeal" && mine.filter((x) => x.open && x.kind === kind).length >= (kind === "apply" ? 1 : 3)) return { error: "you already have one open" };
      const x = { id: id(), kind, by: a.n, bu: a.u, text: t, msgs: [], open: true, at: Date.now() };
      if (kind === "appeal") x.ban = ban.at;
      await this.storage.put("tk:" + x.id, x);
      await this.trim("tk:", 300);
      await this.alert("ticket", a.n + (kind === "appeal" ? " appealed their block: " : kind === "apply" ? " applied for staff: " : " needs help: ") + t.slice(0, 120));
      return { ok: true, id: x.id };
    } },
    tickets: { blocked: true, async run(a) {
      const rows = [...(await this.storage.list({ prefix: "tk:" })).values()].filter((x) => x.bu === a.u).sort((x, y) => y.at - x.at).slice(0, 20);
      return { rows, ban: this.banOf(a.u) };
    } },
    ticket_say: { async run(a, b) {
      const x = await this.storage.get("tk:" + b.id), t = lines(b.text, 500);
      if (!x || x.bu !== a.u || !x.open) return { error: "that ticket is closed" };
      if (!t) return { error: "write something first" };
      const no = await this.cantSay(a, t);
      if (no) return { error: no };
      x.msgs = x.msgs.concat([{ n: a.n, text: t, at: Date.now() }]).slice(-40);
      await this.storage.put("tk:" + x.id, x);
      return ok;
    } },

    // ---- friends
    friends: { async run(a) {
      const f = (await this.storage.get("fr:" + a.u)) || { f: {}, in: {} };
      return { rows: await this.friendRows(a), asks: Object.entries(f.in).map(([u, n]) => ({ u, n })), blocked: Object.entries(await this.blocks(a.u)).map(([u, n]) => ({ u, n })) };
    } },
    friend_add: { async run(a, b) {
      if (await this.limited("fr:" + a.u, 30, 3600000)) return { error: "slow down" };
      const p = await this.findPlayer(b.player);
      if (!p || p.u === a.u) return { error: "no such player" };
      if (await this.hasBlocked(a.u, p.u)) return { error: "you blocked them. Unblock them first" };
      if (await this.hasBlocked(p.u, a.u)) return { ok: true, now: false };   // they don't hear about it, and neither do you
      const mine = (await this.storage.get("fr:" + a.u)) || { f: {}, in: {} }, theirs = (await this.storage.get("fr:" + p.u)) || { f: {}, in: {} };
      if (mine.f[p.u]) return { error: "you're friends already" };
      if (Object.keys(mine.f).length >= 200) return { error: "your friends list is full" };
      if (mine.in[p.u]) {
        delete mine.in[p.u];
        mine.f[p.u] = p.n;
        theirs.f[a.u] = a.n;
        await this.storage.put("fr:" + a.u, mine);
        await this.deliver(p.u, { k: "sys", text: a.n + " is now your friend on Vantage.", at: Date.now() });
      } else {
        if (Object.keys(theirs.in).length >= 50) return { error: "they have too many requests right now" };
        if (!theirs.in[a.u]) await this.deliver(p.u, { k: "sys", text: a.n + " wants to be your friend. Answer in your friends list.", at: Date.now() });
        theirs.in[a.u] = a.n;
      }
      await this.storage.put("fr:" + p.u, theirs);
      return { ok: true, now: !!mine.f[p.u] };
    } },
    friend_remove: { async run(a, b) {
      const u = clean(b.u);
      for (const [x, y] of [[a.u, u], [u, a.u]]) {
        const f = u && (await this.storage.get("fr:" + x));
        if (!f) continue;
        delete f.f[y];
        delete f.in[y];
        await this.storage.put("fr:" + x, f);
      }
      return ok;
    } },

    // ---- parties
    party: { async run(a, b) {
      const p = await this.party(a.u), asks = (await this.storage.get("pa:" + a.u)) || [];
      const chat = p ? ((await this.storage.get("pc:" + p.id)) || []).filter((c) => c.id > int(b.since, 0, 1e12)) : [];
      const go = p && p.go && Date.now() - p.go.at < 120000 && p.lead !== a.u ? { id: p.go.id, addr: p.go.addr, by: p.go.by, ago: Date.now() - p.go.at } : undefined;
      return { go, party: p ? { id: p.id, lead: p.lead, m: Object.entries(p.m).map(([u, n]) => ({ u, n, on: this.isOnline(u) })) } : null,
        asks: asks.filter((x) => Date.now() - x.at < 10 * 60000), chat };
    } },
    party_invite: { async run(a, b) {
      if (await this.limited("pi:" + a.u, 30, 3600000)) return { error: "slow down" };
      const q = await this.findPlayer(b.player);
      if (!q || q.u === a.u) return { error: "no such player" };
      if (await this.hasBlocked(q.u, a.u)) return { error: "they can't be invited right now" };
      let p = await this.party(a.u);
      if (!p) {
        p = { id: id(), lead: a.u, m: { [a.u]: a.n } };
        await this.storage.put("pt:" + p.id, p);
        await this.storage.put("pm:" + a.u, p.id);
      }
      if (Object.keys(p.m).length >= 10) return { error: "a party has 10 players at most" };
      const asks = ((await this.storage.get("pa:" + q.u)) || []).filter((x) => x.id !== p.id && Date.now() - x.at < 10 * 60000);
      await this.storage.put("pa:" + q.u, asks.concat([{ id: p.id, n: a.n, at: Date.now() }]).slice(-10));
      await this.deliver(q.u, { k: "ask", what: "party", id: p.id, text: a.n + " invites you to their party.", at: Date.now() });
      return ok;
    } },
    party_join: { async run(a, b) {
      const asks = (await this.storage.get("pa:" + a.u)) || [], x = asks.find((y) => y.id === b.id);
      await this.storage.put("pa:" + a.u, asks.filter((y) => y.id !== b.id));
      if (b.no === true) return ok;
      const p = x && Date.now() - x.at < 10 * 60000 ? await this.storage.get("pt:" + x.id) : null;
      if (!p) return { error: "that invite is over" };
      if (Object.keys(p.m).length >= 10) return { error: "that party is full" };
      if (!p.m[a.u]) await this.leaveParty(a.u);
      p.m[a.u] = a.n;
      await this.storage.put("pt:" + p.id, p);
      await this.storage.put("pm:" + a.u, p.id);
      await this.lineIn("pc:" + p.id, { n: "Vantage" }, a.n + " joined.");
      this.tellParty(p, a.u);
      return ok;
    } },
    party_leave: { async run(a, b) {
      const u = clean(b.u), p = await this.party(a.u);
      if (u && u !== a.u) {
        if (!p || p.lead !== a.u || !p.m[u]) return { error: "only the party leader can do that" };
        await this.leaveParty(u);
      } else await this.leaveParty(a.u);
      return ok;
    } },
    party_say: { async run(a, b) {
      const p = await this.party(a.u), t = text(b.text, 256);
      if (!p || !t) return { error: "you aren't in a party" };
      const no = (await this.cantSay(a, t)) || ((await this.limited("pc:" + a.u, 30, 60000)) ? "slow down" : null);
      if (no) return { error: no };
      await this.lineIn("pc:" + p.id, a, t);
      this.tellParty(p, a.u);
      return ok;
    } },

    // ---- clans
    clan: { async run(a, b) {
      const c = await this.clan(a.u), asks = (await this.storage.get("ca:" + a.u)) || [];
      const top = [...(await this.storage.list({ prefix: "clan:" })).values()].sort((x, y) => y.pts - x.pts).slice(0, 20)
        .map((x) => ({ name: x.name, tag: x.tag, pts: x.pts, w: x.w, l: x.l, n: Object.keys(x.m).length }));
      return { clan: c ? { id: c.id, name: c.name, tag: c.tag, lead: c.lead, pts: c.pts, w: c.w, l: c.l,
        m: Object.entries(c.m).map(([u, n]) => ({ u, n, on: this.isOnline(u) })) } : null, asks, top,
        chat: c ? ((await this.storage.get("cc:" + c.id)) || []).filter((x) => x.id > int(b.since, 0, 1e12)) : [] };
    } },
    clan_new: { async run(a, b) {
      if (await this.clan(a.u)) return { error: "leave your clan first" };
      const name = text(b.name, 24), tag = text(b.tag, 5).toUpperCase();
      if (name.length < 3 || !/^[A-Z0-9]{2,5}$/.test(tag)) return { error: "a name has 3 to 24 letters, a tag 2 to 5 letters or numbers" };
      const no = await this.cantSay(a, name + " " + tag);
      if (no) return { error: no };
      if (await this.limited("cn:" + a.u, 3, DAY)) return { error: "you made too many clans today" };
      const all = [...(await this.storage.list({ prefix: "clan:" })).values()];
      if (all.some((x) => x.tag === tag || x.name.toLowerCase() === name.toLowerCase())) return { error: "that name or tag is taken" };
      const c = { id: id(), name, tag, lead: a.u, m: { [a.u]: a.n }, w: 0, l: 0, pts: 0, at: Date.now() };
      await this.storage.put("clan:" + c.id, c);
      await this.storage.put("cm:" + a.u, c.id);
      await this.setTag(a.u, tag);
      return ok;
    } },
    clan_invite: { async run(a, b) {
      const c = await this.clan(a.u), q = await this.findPlayer(b.player);
      if (!c || c.lead !== a.u) return { error: "only the clan leader can invite" };
      if (!q || c.m[q.u]) return { error: "no such player, or they're in already" };
      if (await this.limited("ci:" + a.u, 30, 3600000)) return { error: "slow down" };
      const asks = ((await this.storage.get("ca:" + q.u)) || []).filter((x) => x.id !== c.id);
      await this.storage.put("ca:" + q.u, asks.concat([{ id: c.id, name: c.name, n: a.n }]).slice(-10));
      await this.deliver(q.u, { k: "sys", text: a.n + " invites you to the clan " + c.name + ". Answer on Vantage > Community.", at: Date.now() });
      return ok;
    } },
    clan_join: { async run(a, b) {
      const asks = (await this.storage.get("ca:" + a.u)) || [], x = asks.find((y) => y.id === b.id);
      if (b.no !== true && (await this.clan(a.u))) return { error: "leave your clan first" };
      await this.storage.put("ca:" + a.u, asks.filter((y) => y.id !== b.id));
      if (b.no === true) return ok;
      const c = x ? await this.storage.get("clan:" + x.id) : null;
      if (!c) return { error: "that clan is gone" };
      if (Object.keys(c.m).length >= 50) return { error: "that clan is full" };
      c.m[a.u] = a.n;
      await this.storage.put("clan:" + c.id, c);
      await this.storage.put("cm:" + a.u, c.id);
      await this.setTag(a.u, c.tag);
      return ok;
    } },
    clan_leave: { async run(a, b) {
      const c = await this.clan(a.u), u = clean(b.u) || a.u;
      if (!c || !c.m[u]) return { error: "you aren't in a clan" };
      if (u !== a.u && c.lead !== a.u) return { error: "only the clan leader can do that" };
      delete c.m[u];
      await this.storage.delete("cm:" + u);
      await this.setTag(u, null);
      const left = Object.keys(c.m);
      if (!left.length) { await this.storage.delete(["clan:" + c.id, "cc:" + c.id]); return ok; }
      if (c.lead === u) c.lead = left[0];
      await this.storage.put("clan:" + c.id, c);
      return ok;
    } },
    clan_say: { async run(a, b) {
      const c = await this.clan(a.u), t = text(b.text, 256);
      if (!c || !t) return { error: "you aren't in a clan" };
      const no = (await this.cantSay(a, t)) || ((await this.limited("cc:" + a.u, 30, 60000)) ? "slow down" : null);
      if (no) return { error: no };
      await this.lineIn("cc:" + c.id, a, t);
      return ok;
    } },

    // ---- duels: the result is kept once the loser's game (or both games) say the same
    duel: { async run(a, b) {
      if (await this.limited("du:" + a.u, 30, 3600000)) return { error: "slow down" };
      const p = await this.findPlayer(b.player);
      if (!p || p.u === a.u) return { error: "no such player" };
      if (!this.isOnline(p.u)) return { error: p.n + " isn't on Overglow right now" };
      if (await this.hasBlocked(p.u, a.u)) return { error: "they can't be challenged right now" };
      const no = await this.cantSay(a, "");
      if (no) return { error: no };
      const d = { id: id(), a: a.u, an: a.n, b: p.u, bn: p.n, at: Date.now() };
      await this.storage.put("duel:" + d.id, d);
      await this.trim("duel:", 500);
      await this.deliver(p.u, { k: "ask", what: "duel", id: d.id, text: a.n + " challenges you to a duel.", at: Date.now() });
      return ok;
    } },
    duel_answer: { async run(a, b) {
      const d = await this.storage.get("duel:" + b.id);
      if (!d || d.b !== a.u || d.on || Date.now() - d.at > 15 * 60000) return { error: "that challenge is over" };
      if (b.no === true) await this.storage.delete("duel:" + d.id);
      else { d.on = Date.now(); await this.storage.put("duel:" + d.id, d); }
      await this.deliver(d.a, { k: b.no === true ? "sys" : "duel", n: a.n, text: a.n + (b.no === true ? " said no to your duel." : " accepted your duel! Fight whenever you're both ready."), at: Date.now() });
      return { ok: true, with: d.an };
    } },
    duel_result: { async run(a, b) {
      // the client sends every finished fight's opponent; only an accepted duel between these two takes it
      const opp = text(b.opp, 16).toLowerCase(), now = Date.now();
      for (const d of (await this.storage.list({ prefix: "duel:" })).values()) {
        if (!d.on || d.win || now - d.on > 3600000) continue;
        const me = d.a === a.u ? "a" : d.b === a.u ? "b" : null;
        if (!me || (me === "a" ? d.bn : d.an).toLowerCase() !== opp) continue;
        const win = b.won === true ? me : me === "a" ? "b" : "a";
        if (b.won !== true || d.say === win) { d.win = win; d.end = now; } else d.say = win;
        await this.storage.put("duel:" + d.id, d);
        return { ok: true, saved: !!d.win };
      }
      return ok;
    } },
    duels: { async run(a) {
      const rows = [...(await this.storage.list({ prefix: "duel:" })).values()].filter((d) => d.a === a.u || d.b === a.u).sort((x, y) => y.at - x.at).slice(0, 20);
      return { rows: rows.map((d) => ({ id: d.id, opp: d.a === a.u ? d.bn : d.an, mine: d.a === a.u, on: !!d.on, at: d.at, res: d.win ? ((d.win === "a") === (d.a === a.u) ? "won" : "lost") : null }))
        .filter((d) => d.on || Date.now() - d.at < 15 * 60000) };
    } },

    // ---- tournaments, the tier test queue, stats
    tour_join: { async run(a, b) {
      const t = this.cols.tours.find((x) => x.id === b.id);
      if (!t || !this.fits(t.who, await this.viewer(a, b.mc))) return { error: "that tournament is gone" };
      const st = await this.tourState(t.id), at = st.players.findIndex((p) => p.u === a.u);
      if (st.rounds.length) return { error: "it already started" };
      if (at >= 0) st.players.splice(at, 1);
      else if (st.players.length >= (t.size || 16)) return { error: "it's full" };
      else st.players.push({ u: a.u, n: a.n });
      await this.storage.put("tour:" + t.id, st);
      await this.changed();
      return { ok: true, in: at < 0 };
    } },
    tour_lost: { async run(a, b) {
      const st = await this.tourState(String(b.id)), r = st.rounds[st.rounds.length - 1];
      const m = r && r.find((x) => x.w === undefined && ((x.a && x.a.u === a.u) || (x.b && x.b.u === a.u)));
      if (!m) return { error: "you have no match to finish" };
      m.w = m.a.u === a.u ? 1 : 0;
      methods.nextRound(st);
      await this.storage.put("tour:" + b.id, st);
      await this.changed();
      return ok;
    } },
    queue: { async run(a, b) {
      let q = (await this.storage.get("tq")) || [];
      const at = q.findIndex((x) => x.u === a.u);
      if (b.join === true && at < 0) {
        if (q.length >= 200) return { error: "the queue is full" };
        q.push({ u: a.u, n: a.n, kit: text(b.kit, 24), at: Date.now() });
      }
      if (b.leave === true && at >= 0) q = q.filter((x) => x.u !== a.u);
      if (b.join || b.leave) await this.storage.put("tq", q);
      return { place: q.findIndex((x) => x.u === a.u) + 1, size: q.length };
    } },
    versus: { async run(a, b) {
      const x = await this.findPlayer(b.a || a.n), y = await this.findPlayer(b.b);
      if (!x || !y) return { error: "no such player" };
      return { a: await this.card(x), b: await this.card(y) };
    } },
    replay: { async run(a, b) {
      const f = this.cols.fight.find((x) => x.id === b.id);   // only the fights staff put up for everyone
      const m = f ? await this.storage.get("rp:" + f.replay) : null;
      if (!m) return { error: "that replay is gone" };
      return ACT.replayData.call(this, m);
    } },
    usage: { async run(a, b) { return this.usage(a, b); } },

    // ---- profiles shared with a code (1.3.15-beta.9): only what was changed from how Vantage ships, checked again by the game that uses it
    profile_share: { async run(a, b) {
      const set = b.set && typeof b.set === "object" && !Array.isArray(b.set) ? b.set : null, name = text(b.name, 20);
      if (!set || !name) return { error: "that profile can't be shared" };
      const ids = Object.keys(set);
      if (ids.length > 2000 || ids.some((k) => !/^[A-Za-z0-9_.-]{1,80}$/.test(k)) || JSON.stringify(set).length > 36_000) return { error: "that profile is too big to share" };
      const mine = (await this.storage.get("pfu:" + a.u)) || [];
      if (mine.length >= PROFILES) return { error: "you're sharing " + PROFILES + " already. Stop one first" };
      if (await this.limited("pf:" + a.u, 30, 86400000)) return { error: "that's a lot of sharing for one day" };
      let code;
      do code = [...crypto.getRandomValues(new Uint8Array(8))].map((x) => "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[x & 31]).join(""); while (await this.storage.get("pf:" + code));
      await this.storage.put("pf:" + code, { name, set, u: a.u, n: a.n, at: Date.now() });
      mine.unshift({ code, name, at: Date.now() });
      await this.storage.put("pfu:" + a.u, mine);
      return { ok: true, code };
    } },
    profile_list: { async run(a) { return { rows: (await this.storage.get("pfu:" + a.u)) || [], max: PROFILES }; } },
    profile_stop: { async run(a, b) {
      const mine = (await this.storage.get("pfu:" + a.u)) || [], at = mine.findIndex((x) => x.code === b.code);
      if (at < 0) return { error: "you aren't sharing that one" };
      await this.storage.delete("pf:" + mine[at].code);
      mine.splice(at, 1);
      await this.storage.put("pfu:" + a.u, mine);
      return ok;
    } },
    profile_get: { async run(a, b) {
      if (await this.limited("pfg:" + a.u, 40, 3600000)) return { error: "slow down" };   // so codes can't be guessed
      const code = String(b.code || "").toUpperCase();
      const p = /^[A-Z2-9]{8}$/.test(code) ? await this.storage.get("pf:" + code) : null;
      if (!p) return { error: "no profile has that code" };
      return { ok: true, name: p.name, by: p.n, set: p.set };
    } },
  };

  // ------------------------------------------------------------------ staff actions

  const ACT = {
    async replayData(m) {
      let data = "";
      for (let i = 0; i < m.parts; i++) data += (await this.storage.get("rpc:" + m.id + ":" + i)) || "";
      return { meta: m, data };
    },
  };

  const own = "owner";
  const STAFF_DO = {
    // ---- content. The owner edits everything; some lists other staff may read or edit too, like the designer's.
    col: { async run(a, b) {
      if (!Object.hasOwn(COLS, b.c)) return { error: "unknown list" };
      const designer = DESIGNS.includes(b.c) && a.perms.includes("design");
      if (a.role !== own && !designer && !(COLS[b.c].priv && a.perms.includes(COLS[b.c].priv))) return { error: "your role can't do that" };
      const rows = this.cols[b.c];
      if (b.c !== "polls" && b.c !== "giveaways" && b.c !== "tours") return { rows };
      return { rows: await Promise.all(rows.map(async (x) => Object.assign({}, x, b.c === "polls" ? { tally: (await this.storage.get("tally:" + x.id)) || [] }
        : b.c === "tours" ? { state: await this.tourState(x.id) } : { joined: (await this.storage.list({ prefix: "gw:" + x.id + ":" })).size }))) };
    } },
    col_set: { async run(a, b) {
      if (!Object.hasOwn(COLS, b.c)) return { error: "unknown list" };
      const team = ["tasks", "replies", "words", "fixes"].includes(b.c) && a.perms.includes(COLS[b.c].priv)
        || DESIGNS.includes(b.c) && a.perms.includes("design");
      if (a.role !== own && !team) return { error: "your role can't do that" };
      // designing is staff work, for the owner too: only in Mod Mode. Clients before 1.3.17-beta.5 only say it when they check in
      if (DESIGNS.includes(b.c) && b.mod !== true && !this.mods.has(a.u)) return { error: "turn on Mod Mode first" };
      if (["roles", "temp", "people"].includes(b.c)) { const p = await this.pinWrong(a, b); if (p) return p; }
      const list = this.cols[b.c], at = list.findIndex((x) => x.id === b.id), prev = JSON.parse(JSON.stringify(list));
      const undoOf = (was) => (JSON.stringify(was).length < 20_000 ? { kind: "col", c: b.c, prev: was } : null);
      const what = (x) => String(x[Object.keys(COLS[b.c].f)[0]]).slice(0, 60);
      if (b.remove === true) {
        if (at < 0) return { error: "that's gone already" };
        const [x] = list.splice(at, 1);
        await this.saveCol(b.c);
        await this.audit(a, "removed from " + b.c, what(x), "", undoOf(prev));
        return ok;
      }
      const x = this.cleanItem(b.c, b.item && typeof b.item === "object" ? b.item : {});
      if (b.c === "fight" && !(x.replay && await this.storage.get("rp:" + x.replay))) return { error: "pick a shared replay" };
      // a new cape stays unreleased until someone releases it; clients before 1.3.17-beta.6 don't say, so then nothing changes
      if (WORN.includes(b.c) && x.hid === undefined) x.hid = at < 0 || list[at].hid === true;
      const bad = this.badItem(b.c, x);
      if (bad) return { error: bad };
      const photo = b.c === "capes" ? x.photo : b.c === "wings" ? x.w.photo : null;
      if (photo) {
        if (b.pic !== undefined && (await this.keepPicture(b.pic)) !== photo.id) return { error: "that picture can't be used, try another" };
        if (b.pic === undefined && !(await this.storage.get("img:" + photo.id))) return { error: "the picture is gone, choose it again" };
      }
      if (at < 0 && list.length >= MAX_ITEMS) return { error: "that list is full" };
      x.id = at < 0 ? id() : b.id;
      x.by = a.n;
      if (WORN.includes(b.c)) x.maker = at < 0 ? first(a.n) : list[at].maker || "";   // whoever changes it later didn't make it
      if (at < 0) list.push(x);
      else list[at] = Object.assign(b.c === "codes" ? { used: list[at].used } : b.c === "giveaways" && list[at].drawn ? { drawn: list[at].drawn } : {}, x);
      if (!this.fitsStorage(list)) { this.cols[b.c] = prev; return { error: "that list is too big now, remove something first" }; }
      await this.saveCol(b.c);
      const flip = WORN.includes(b.c) && at >= 0 && !!prev[at].hid !== x.hid ? (x.hid ? "hidden from players" : "released to players") : "";
      await this.audit(a, (at < 0 ? "added to " : "changed ") + b.c, what(x), flip, undoOf(prev));
      if (b.c === "news" && at < 0 && !x.who) await this.discord("news", "**" + (x.title || "What's new") + "**\n" + (x.text || ""));
      return { ok: true, id: x.id };
    } },

    // ---- safety
    safety: { perm: own, async run(a) {
      const staff = [...(await this.storage.list({ prefix: "staff:" }))].map(([k, s]) => ({ u: k.slice(6), n: s.n, at: s.at, pcs: s.pcs.length, role: this.applyRole(k.slice(6), s.n, this.roles.byName.get(s.n.toLowerCase()) || "member").role }));
      return { freeze: !!this.cfg.freeze, out: this.cfg.out || {}, idle: this.cfg.idle === undefined ? 30 : this.cfg.idle, pin: !!(this.cfg.pins && this.cfg.pins[a.u]), staff,
        alerts: ((await this.storage.get("alerts")) || []).slice().reverse(), alertOff: this.cfg.alertOff || [], apply: !!this.cfg.apply, invite: this.cfg.invite || null };
    } },
    staff_out: { perm: own, async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      if (b.back === true) {
        const no = await this.pinWrong(a, b);
        if (no) return no;
        if (this.cfg.out) delete this.cfg.out[p.u];
        const seen = await this.storage.get("staff:" + p.u);
        if (seen) await this.storage.put("staff:" + p.u, Object.assign(seen, { at: Date.now() }));
      } else {
        if ((await this.roleOf(p.n)) === own) return { error: "an owner can't be signed out here; take them out of roles.json" };
        await this.lockOut(p.u, p.n, "the owner signed you out");
        for (const [k, t] of this.tokens) if (t.u === p.u) { this.tokens.delete(k); await this.storage.delete("tok:" + k); }
      }
      await this.saveCfg();
      await this.audit(a, b.back === true ? "let back in" : "signed out", p.n, "");
      return ok;
    } },
    safety_set: { perm: own, async run(a, b) {
      if (!(b.freeze === true)) { const no = await this.pinWrong(a, b); if (no) return no; }   // pausing everyone is never slowed down
      if (typeof b.freeze === "boolean") { this.cfg.freeze = b.freeze; await this.audit(a, b.freeze ? "paused staff tools" : "turned staff tools back on", "all staff", ""); }
      if (b.idle !== undefined) this.cfg.idle = int(b.idle, 0, 365);
      if (Array.isArray(b.alertOff)) this.cfg.alertOff = b.alertOff.filter((x) => ["report", "ticket", "crash", "block", "signin", "staff", "busy", "stats"].includes(x));
      if (typeof b.apply === "boolean") this.cfg.apply = b.apply;
      if (b.invite && typeof b.invite === "object") {
        if (b.invite.item && !ITEM.test(b.invite.item)) return { error: "that isn't a cosmetic, like theme:gold" };
        this.cfg.invite = b.invite.item ? { item: b.invite.item, need: int(b.invite.need, 1, 100) } : null;
      }
      await this.changed();
      return ok;
    } },
    pin_set: { perm: own, async run(a, b) {
      const no = await this.pinWrong(a, b);
      if (no) return no;
      this.cfg.pins = this.cfg.pins || {};
      if (b.next === "") delete this.cfg.pins[a.u];
      else if (typeof b.next === "string" && /^\d{4,8}$/.test(b.next)) this.cfg.pins[a.u] = await this.pinHash(a.u, b.next);
      else return { error: "a PIN is 4 to 8 numbers" };
      await this.saveCfg();
      return ok;
    } },
    pin_check: { perm: own, async run(a, b) { return (await this.pinWrong(a, b)) || ok; } },
    alerts_clear: { perm: own, async run() { await this.storage.delete("alerts"); return ok; } },
    owner_say: { perm: own, async run(a, b) { const t = text(b.text, 256); if (!t) return { error: "empty" }; await this.lineIn("chat-owner", a, t); return ok; } },
    owner_chat: { perm: own, async run() { return { lines: ((await this.storage.get("chat-owner")) || []).slice(-30) }; } },
    staff_week: { perm: own, async run(a, b) { return { staff: (await this.storage.get("sa:" + (week(Date.now()) - int(b.back, 0, 10)))) || {} }; } },

    // ---- how things are going
    health: { perm: own, async run() {
      const days = [...(await this.storage.list({ prefix: "req:" })).values()].sort((x, y) => (x.d < y.d ? 1 : -1)).slice(0, 7);
      return { up: Date.now() - this.started, today: this.hits.n, errors: this.hits.errors, limit: FREE_REQUESTS, days,
        size: this.storage.sql ? this.storage.sql.databaseSize : 0, signed: this.tokens.size, online: this.online().length };
    } },
    weekly: { perm: own, async run() { return this.report7(Date.now()); } },
    growth: { perm: own, async run() {
      return { days: [...(await this.storage.list({ prefix: "day:" })).values()].sort((x, y) => (x.d < y.d ? -1 : 1)).slice(-30),
        use: (await this.storage.get("use:" + week(Date.now()))) || (await this.storage.get("use:" + (week(Date.now()) - 1))) || { n: 0, mods: {}, set: {} } };
    } },

    // ---- betas and updates
    beta_info: { perm: own, async run() {
      const r = await this.env.PRESENCE.get(this.env.PRESENCE.idFromName("betas")).fetch("https://presence/beta/info", { method: "POST", body: "{}" });
      const who = [...(await this.storage.list({ prefix: "bv:" }))].map(([k, v]) => Object.assign({ u: k.slice(3) }, v)).sort((x, y) => y.at - x.at);
      return Object.assign(await r.json(), { testers: who, upd: this.cfg.upd || {} });
    } },
    beta_pull: { perm: own, async run(a, b) {
      const no = await this.pinWrong(a, b);
      if (no) return no;
      const r = await (await this.env.PRESENCE.get(this.env.PRESENCE.idFromName("betas")).fetch("https://presence/beta/pull", { method: "POST", body: JSON.stringify({ v: b.v }) })).json();
      if (!r.error) await this.audit(a, "pulled beta", String(b.v), r.now ? "testers go back to " + r.now : "testers go back to the last release");
      return r;
    } },
    upd_set: { perm: own, async run(a, b) {
      const no = await this.pinWrong(a, b);
      if (no) return no;
      const ver = /^\d+\.\d+\.\d+$/, prev = this.cfg.upd ? JSON.parse(JSON.stringify(this.cfg.upd)) : null, u = Object.assign({}, this.cfg.upd || {});
      if (b.back !== undefined) {
        if (b.back === null) delete u.back;
        else if (ver.test(b.back.to) && ver.test(b.back.bad) && b.back.to !== b.back.bad) u.back = { to: b.back.to, bad: b.back.bad };
        else return { error: "type two different versions, like 1.3.15 and 1.3.14" };
      }
      if (b.pct !== undefined) {
        if (b.pct === null) delete u.pct;
        else if (ver.test(b.pct.v)) u.pct = { v: b.pct.v, n: int(b.pct.n, 1, 100) };
        else return { error: "type a version, like 1.3.15" };
      }
      if (b.hold !== undefined) {
        if (b.hold === null) delete u.hold;
        else if (ver.test(b.hold.v) && b.hold.at > Date.now()) u.hold = { v: b.hold.v, at: int(b.hold.at, 0, 1e15) };
        else return { error: "type a version, like 1.3.15, and a time that's still to come" };
      }
      this.cfg.upd = u;
      await this.changed();
      await this.audit(a, "changed updates", "everyone", JSON.stringify(u), { kind: "cfg", key: "upd", prev });
      return ok;
    } },

    // ---- backups
    backups: { perm: own, async run() {
      return { rows: [...(await this.storage.list({ prefix: "bk:" })).values()].sort((x, y) => y.at - x.at).map((x) => ({ id: x.id, name: x.name, by: x.by, at: x.at, auto: x.auto })) };
    } },
    backup_make: { perm: own, async run(a, b) { await this.backup(text(b.name, 40) || "Backup", a.n); return ok; } },
    backup_use: { perm: own, async run(a, b) {
      const no = await this.pinWrong(a, b);
      if (no) return no;
      const x = await this.storage.get("bk:" + b.id);
      if (!x) return { error: "that backup is gone" };
      await this.backup("Before going back to " + x.name, a.n);
      const keep = {};
      for (const k of ["pins", "hook", "out", "owners", "lv", "freeze"]) if (this.cfg[k] !== undefined) keep[k] = this.cfg[k];
      this.cfg = Object.assign(x.cfg, keep);
      for (const k of Object.keys(COLS)) { this.cols[k] = (await this.storage.get("bkc:" + x.id + ":" + k)) || []; await this.storage.put("col:" + k, this.cols[k]); }
      await this.changed();
      this.boardCache.clear();
      this.boardsMoved();
      await this.audit(a, "went back to backup", x.name, "");
      return ok;
    } },

    // ---- Discord and the phone page
    hook: { perm: own, async run(a, b) {
      if (b.url === undefined && b.on === undefined && b.test === undefined) return { set: !!this.cfg.hook, on: this.cfg.hook ? this.cfg.hook.on : [] };
      if (b.url === "") delete this.cfg.hook;
      else if (b.url !== undefined) {
        if (!HOOK.test(b.url)) return { error: "copy a webhook address from your Discord channel's settings first" };
        this.cfg.hook = { url: b.url, on: ["announce", "news", "release", "reports", "weekly"] };
      }
      if (Array.isArray(b.on) && this.cfg.hook) this.cfg.hook.on = b.on.filter((x) => ["announce", "news", "release", "reports", "weekly"].includes(x));
      await this.saveCfg();
      if (b.test === true) await this.discord((this.cfg.hook || { on: [] }).on[0], "Vantage is connected to this channel.");
      return ok;
    } },
    released: { perm: own, async run(a, b) { await this.discord("release", "**Vantage " + text(b.v, 20) + "** is out!\n" + lines(b.text, 1500)); return ok; } },
    web_code: { perm: own, async run(a, b) {
      const no = await this.pinWrong(a, b);
      if (no) return no;
      const abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789", r = crypto.getRandomValues(new Uint8Array(8)), code = [...r].map((x) => abc[x % 32]).join("");
      await this.storage.put("web:" + code, { u: a.u, n: a.n, exp: Date.now() + 10 * 60000 });
      return { code };
    } },
    web_out: { perm: own, async run(a) {
      for (const [k, t] of this.tokens) if (t.web && t.u === a.u) { this.tokens.delete(k); await this.storage.delete("tok:" + k); }
      return ok;
    } },

    // ---- players
    note_add: { perm: "moderate", async run(a, b) {
      const p = await this.findPlayer(b.player), t = text(b.text, 240);
      if (!p || !t) return { error: "no such player, or nothing written" };
      const list = (await this.storage.get("note:" + p.u)) || [];
      list.push({ id: id(), kind: "note", text: t, by: a.n, at: Date.now() });
      await this.storage.put("note:" + p.u, list.slice(-50));
      await this.audit(a, "note about", p.n, t);
      return ok;
    } },
    warn: { perm: "moderate", counts: true, async run(a, b) {
      const p = await this.findPlayer(b.player), t = text(b.text, 240);
      if (!p || !t) return { error: "no such player, or nothing written" };
      const list = (await this.storage.get("note:" + p.u)) || [];
      list.push({ id: id(), kind: "warn", text: t, by: a.n, at: Date.now() });
      await this.storage.put("note:" + p.u, list.slice(-50));
      await this.deliver(p.u, { k: "warn", text: t, at: Date.now() });
      await this.audit(a, "warned", p.n, t);
      return ok;
    } },
    note_del: { perm: "moderate", async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      await this.storage.put("note:" + p.u, ((await this.storage.get("note:" + p.u)) || []).filter((x) => x.id !== b.id));
      await this.audit(a, "removed a note about", p.n, "");
      return ok;
    } },
    timeline: { perm: "players", async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const past = (await this.storage.get("names:" + p.u)) || [], known = new Set([p.n, ...past.map((x) => x.n)].map((n) => n.toLowerCase()));
      const out = past.map((x, i) => ({ at: x.at, text: i ? "Changed name to " + x.n : "First seen as " + x.n }));
      if (a.perms.includes("moderate")) for (const x of (await this.storage.get("note:" + p.u)) || []) out.push({ at: x.at, text: (x.kind === "warn" ? "Warned by " : "Note by ") + x.by + ": " + x.text, id: x.id });
      if (a.perms.includes("reports")) for (const r of (await this.storage.list({ prefix: "rep:" })).values()) {
        if (known.has(String(r.target).toLowerCase())) out.push({ at: r.at, text: "Reported by " + r.by + ": " + r.text });
        else if (r.bu === p.u) out.push({ at: r.at, text: "Sent a report" + (r.target ? " about " + r.target : "") + ": " + r.text });
      }
      for (const e of (await this.storage.list({ prefix: "aud:" })).values())
        if (known.has(String(e.target).toLowerCase()) && ["block", "unblock", "reset tier", "set tier", "cleared tier", "muted", "unmuted", "signed out"].includes(e.action))
          out.push({ at: e.at, text: e.by + ": " + e.action + (e.detail ? " (" + e.detail + ")" : "") });
      out.sort((x, y) => y.at - x.at);
      return { n: p.n, names: past.map((x) => x.n), mute: (this.cfg.mutes || {})[p.u] || null, rows: out.slice(0, 60) };
    } },
    mute: { perm: "moderate", counts: true, async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      this.cfg.mutes = this.cfg.mutes || {};
      if (b.off === true) delete this.cfg.mutes[p.u];
      else this.cfg.mutes[p.u] = { n: p.n, by: a.n, reason: text(b.reason, 120), slow: int(b.slow, 0, 3600), until: b.hours ? Date.now() + int(b.hours, 1, 8760) * 3600000 : 0 };
      await this.saveCfg();
      await this.audit(a, b.off === true ? "unmuted" : "muted", p.n, b.slow ? "one message every " + int(b.slow, 0, 3600) + "s" : text(b.reason, 120));
      return ok;
    } },
    cos_give: { perm: own, async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const days = int(b.days, 0, 3650), now = Date.now();
      if (b.tag) {
        const t = text(b.tag, 12);
        this.cfg.ttags = (this.cfg.ttags || []).filter((x) => x.until > now && x.n !== p.n.toLowerCase());
        this.cfg.ttags.push({ n: p.n.toLowerCase(), text: t, color: HEX.test(b.color) ? b.color : "#FFFFFF", until: now + (days || 3650) * DAY });
        await this.changed();
      } else if (ITEM.test(b.item)) await this.grant(p.u, b.item, days, p.n);
      else return { error: "that isn't a cosmetic, like theme:gold" };
      await this.deliver(p.u, { k: "sys", text: "The Vantage team gave you " + (b.tag ? "a tag" : this.itemName(b.item)) + (days ? " for " + days + " days." : ".") + (b.tag ? "" : " Put it on under Cosmetics."), at: now });
      await this.audit(a, "gave", p.n, (b.tag || b.item) + (days ? " for " + days + " days" : ""));
      return ok;
    } },
    cos_list: { perm: own, async run() {
      const rows = [], now = Date.now();
      for (const [k, all] of await this.storage.list({ prefix: "cos:" })) {
        const got = all.filter((c) => c.n && (!c.until || c.until > now));
        if (got.length) rows.push({ u: k.slice(4), n: got[got.length - 1].n, items: got.map((c) => c.item) });
      }
      rows.sort((x, y) => x.n.localeCompare(y.n));
      const g = this.everyone();
      return { rows: rows.slice(0, 200), give: g.length ? { items: g.map((c) => c.item), until: g[0].until } : null };
    } },
    /** Takes back what staff gave a player. What they won or got with a code stays. */
    cos_take: { perm: own, async run(a, b) {
      const all = UUID32.test(b.u) ? await this.storage.get("cos:" + b.u) : null, got = (all || []).filter((c) => c.n);
      if (!got.length) return { error: "they have nothing to take back" };
      await this.storage.put("cos:" + b.u, all.filter((c) => !c.n));
      await this.renew(b.u);
      await this.audit(a, "took back", got[got.length - 1].n, got.map((c) => c.item).join(", "));
      return ok;
    } },
    /** Unlocks one for everyone, on top of what's unlocked already; the new end counts for all of it. */
    cos_all: { perm: own, async run(a, b) {
      if (b.off === true) this.cfg.give = null;
      else {
        if (!ITEM.test(b.item)) return { error: "that isn't a cosmetic, like theme:gold" };
        const items = this.everyone().map((c) => c.item).filter((x) => x !== b.item).concat([b.item]).slice(-60), hours = int(b.hours, 0, 87600);
        this.cfg.give = { items, until: hours ? Date.now() + hours * 3600000 : 0 };
      }
      await this.changed();
      this.poke(null);
      await this.audit(a, b.off === true ? "ended the giveaway" : "gave everyone", "", b.off === true ? "" : b.item);
      return ok;
    } },
    bulk: { perm: own, async run(a, b) {
      const list = [...new Set((Array.isArray(b.players) ? b.players : []).filter((x) => typeof x === "string"))].slice(0, 50);
      if (!list.length || !["dm", "cos_give", "note_add", "warn"].includes(b.act)) return { error: "pick some players and what to do" };
      let done = 0;
      const missed = [];
      for (const p of list) {
        const r = await this.staffAction(a, Object.assign({}, b.args || {}, { do: b.act, player: p, tok: b.tok }));
        if (r.error) missed.push(p); else done++;
      }
      return { ok: true, done, missed };
    } },

    // ---- tickets, tasks and reports
    tickets: { perm: "reports", async run() {
      const rows = [...(await this.storage.list({ prefix: "tk:" })).values()].sort((x, y) => y.open - x.open || y.at - x.at).slice(0, 60);
      return { rows };
    } },
    ticket: { perm: "reports", async run(a, b) {
      const x = await this.storage.get("tk:" + b.id), t = lines(b.text, 500);
      if (!x) return { error: "that ticket is gone" };
      if (typeof b.to === "string") x.to = text(b.to, 16);
      if (t) {
        x.msgs = x.msgs.concat([{ n: a.n, staff: true, text: t, at: Date.now() }]).slice(-40);
        await this.deliver(x.bu, { k: "sys", text: a.n + " (Vantage staff) answered your " + (x.kind === "appeal" ? "appeal" : x.kind === "apply" ? "application" : "ticket") + ": " + t, at: Date.now() });
      }
      if (b.close === true) {
        if (x.kind === "appeal" && !a.perms.includes("moderate")) return { error: "your role can't do that" };
        if (x.kind === "apply" && a.role !== own) return { error: "only the owner answers applications" };
        x.open = false;
        x.yes = b.yes === true;
        x.closedBy = a.n;
        if (x.kind === "appeal" && x.yes) await this.doBan(a, { u: x.bu, n: x.by }, null);
        if (x.kind !== "help") await this.deliver(x.bu, { k: "sys", text: "Your " + (x.kind === "appeal" ? "appeal" : "staff application") + " was " + (x.yes ? "accepted." : "denied."), at: Date.now() });
        await this.audit(a, (x.kind === "help" ? "closed ticket from" : (x.yes ? "accepted " : "denied ") + (x.kind === "appeal" ? "appeal from" : "application from")), x.by, x.text.slice(0, 80));
      }
      await this.storage.put("tk:" + x.id, x);
      return ok;
    } },
    report_to: { perm: "reports", async run(a, b) {
      const r = await this.storage.get("rep:" + b.id);
      if (!r) return { error: "no such report" };
      r.to = text(b.to, 16);
      await this.storage.put("rep:" + b.id, r);
      return ok;
    } },

    // ---- planned popups, clans, the leaderboard
    popups: { perm: "announce", async run() { return { rows: (this.cfg.bc || []).filter((x) => x.until > Date.now()) }; } },
    popup_del: { perm: "announce", async run(a, b) { this.cfg.bc = (this.cfg.bc || []).filter((x) => x.id !== b.id); await this.saveCfg(); return ok; } },
    clan_del: { perm: "moderate", async run(a, b) {
      const c = [...(await this.storage.list({ prefix: "clan:" })).values()].find((x) => x.tag === text(b.tag, 5).toUpperCase());
      if (!c) return { error: "no such clan" };
      for (const u of Object.keys(c.m)) { await this.storage.delete("cm:" + u); this.clanTags.delete(u); }
      await this.setTag("", null);
      await this.storage.delete(["clan:" + c.id, "cc:" + c.id]);
      await this.audit(a, "removed clan", c.name, "");
      return ok;
    } },
    review: { perm: "board", async run(a, b) {
      if (b.u) {
        const k = "lb:" + this.season().id + ":" + clean(b.u), row = await this.storage.get(k);
        if (!row) return { error: "that's gone already" };
        if (b.yes === true) { delete row.held; row.okay = row.w; await this.storage.put(k, row); } else await this.storage.delete(k);
        this.boardCache.clear();
        this.boardsMoved();
        await this.audit(a, b.yes === true ? "allowed stats of" : "removed stats of", row.n, row.w + " wins, " + row.l + " losses");
        return ok;
      }
      const rows = [];
      for (const [k, r] of await this.storage.list({ prefix: "lb:" + this.season().id + ":" })) if (r.held) rows.push(Object.assign({ u: k.slice(k.lastIndexOf(":") + 1) }, r));
      return { rows };
    } },
    stat_fix: { perm: "board", async run(a, b) {
      const p = await this.findPlayer(b.player);
      if (!p) return { error: "no such player" };
      const k = "lb:" + this.season().id + ":" + p.u, prev = (await this.storage.get(k)) || null;
      const row = Object.assign({ n: p.n, pts: 0, w: 0, l: 0 }, prev || {}), pt = this.points();
      const dw = int(b.w, -1e5, 1e5), dl = int(b.l, -1e5, 1e5);
      row.w = Math.max(0, row.w + dw);
      row.l = Math.max(0, row.l + dl);
      row.pts = Math.max(0, row.pts + dw * pt.win - dl * pt.loss + int(b.pts, -1e6, 1e6));
      row.at = Date.now();
      await this.storage.put(k, row);
      this.boardCache.clear();
      this.boardsMoved();
      await this.audit(a, "fixed stats of", p.n, (dw >= 0 ? "+" : "") + dw + " wins, " + (dl >= 0 ? "+" : "") + dl + " losses", { kind: "score", k, prev });
      return { ok: true, row };
    } },
    points_set: { perm: "board", async run(a, b) {
      const prev = this.cfg.points || null;
      this.cfg.points = { win: int(b.win, 0, 100), loss: int(b.loss, 0, 100), streak: int(b.streak, 0, 100), every: int(b.every, 2, 50) };
      await this.changed();
      await this.audit(a, "changed points", "everyone", JSON.stringify(this.cfg.points), { kind: "cfg", key: "points", prev });
      return ok;
    } },

    // ---- tier tests and tournaments
    queue: { perm: "tiers", async run(a, b) {
      let q = (await this.storage.get("tq")) || [];
      if (b.next === true) {
        const x = q.shift();
        if (!x) return { error: "nobody is waiting" };
        await this.storage.put("tq", q);
        await this.deliver(x.u, { k: "sys", text: "It's your turn for a tier test with " + a.n + (x.kit ? " (" + x.kit + ")" : "") + "!", at: Date.now() });
        return { ok: true, now: x, rows: q };
      }
      if (b.remove) { q = q.filter((x) => x.u !== b.remove); await this.storage.put("tq", q); }
      return { rows: q };
    } },
    tour: { perm: "events", async run(a, b) {
      const t = this.cols.tours.find((x) => x.id === b.id);
      if (!t) return { error: "that tournament is gone" };
      const st = await this.tourState(t.id);
      if (b.start === true) {
        if (st.rounds.length) return { error: "it already started" };
        if (st.players.length < 2) return { error: "it needs at least 2 players" };
        const l = [...st.players];
        for (let i = l.length - 1; i > 0; i--) { const j = crypto.getRandomValues(new Uint32Array(1))[0] % (i + 1); [l[i], l[j]] = [l[j], l[i]]; }
        st.rounds = [pairs(l)];
        for (const m of st.rounds[0]) if (m.b) { await this.deliver(m.a.u, { k: "sys", text: t.name + " started! You play " + m.b.n + ".", at: Date.now() }); await this.deliver(m.b.u, { k: "sys", text: t.name + " started! You play " + m.a.n + ".", at: Date.now() }); }
      }
      if (b.win !== undefined) {
        const r = st.rounds[st.rounds.length - 1], m = r && r[int(b.m, 0, 999)];
        if (!m || m.w !== undefined || !m.b) return { error: "that match is over" };
        m.w = b.win === 1 ? 1 : 0;
        methods.nextRound(st);
      }
      if (b.reset === true) { st.rounds = []; delete st.winner; }
      await this.storage.put("tour:" + t.id, st);
      await this.changed();
      await this.audit(a, "tournament", t.name, b.start ? "started" : b.reset ? "reset" : "set a winner");
      return ok;
    } },
  };

  return { methods, DO, STAFF_DO };
}
