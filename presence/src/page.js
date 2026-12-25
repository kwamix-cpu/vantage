// The owner's phone page (GET /owner). Sign in with the one-time code from Staff > Safety in the game.
// Everything it does goes through the same /staff actions as the game, so the server checks the same permissions.
export const OWNER_PAGE = String.raw`<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Vantage owner</title>
<style>
:root{color-scheme:dark;--bg:#0f1216;--card:#181d24;--line:#29313b;--text:#e9eef4;--dim:#93a0b0;--accent:#22c3e6;--bad:#ff6b6b}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--text);font:16px/1.45 system-ui,sans-serif;padding:16px 16px 40px;max-width:680px;margin-inline:auto}
h1{font-size:22px;margin:4px 0 16px}h2{font-size:16px;margin:0 0 10px}section{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:16px;margin-bottom:14px}
input,textarea,select,button{font:inherit;color:inherit;background:#10151b;border:1px solid var(--line);border-radius:10px;padding:11px 12px;width:100%;min-height:44px}
textarea{min-height:84px;resize:vertical}label{display:block;color:var(--dim);font-size:14px;margin:0 0 10px}label>*{margin-top:4px;color:var(--text)}
button{background:var(--accent);border-color:transparent;color:#06222a;font-weight:600;cursor:pointer}button.quiet{background:transparent;border-color:var(--line);color:var(--text);font-weight:500}button.bad{background:transparent;border-color:var(--bad);color:var(--bad)}
button:focus-visible,input:focus-visible,textarea:focus-visible,select:focus-visible{outline:2px solid var(--accent);outline-offset:2px}
.nums{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}.nums b{display:block;font-size:22px}.nums span,.dim{color:var(--dim);font-size:14px}
.row{display:flex;gap:10px;margin-top:10px}.item{border-top:1px solid var(--line);padding:10px 0;overflow-wrap:anywhere}.item:first-child{border:0;padding-top:0}
#say{position:fixed;left:16px;right:16px;bottom:16px;background:#26303b;border-radius:12px;padding:12px 14px;max-width:648px;margin:auto}[hidden]{display:none!important}
</style></head><body>
<h1>Vantage owner</h1>
<section id="login" hidden><h2>Sign in</h2><p class="dim">In the game, open Vantage, Staff, Safety, and press "Get a code". It works once, for 10 minutes.</p>
<form id="lf"><label>Code<input id="code" autocomplete="one-time-code" autocapitalize="characters" spellcheck="false" maxlength="12" required></label><button>Sign in</button></form></section>
<main id="app" hidden>
<section><h2>Right now</h2><div class="nums" id="nums"></div><div class="row"><button class="bad" id="freeze"></button><button class="quiet" id="again">Refresh</button></div></section>
<section><h2>Alerts</h2><div id="alerts"></div></section>
<section><h2>Tickets</h2><div id="tickets"></div></section>
<section><h2>Send an announcement</h2><form id="af"><label>Message<textarea id="atext" maxlength="240" required></textarea></label>
<label>Who gets it<select id="awho"><option value="everyone">Everyone</option><option value="testers">Testers</option><option value="staff">Staff</option></select></label><button>Send</button></form></section>
<section><h2>A player</h2><form id="pf"><label>Name<input id="pname" maxlength="16" spellcheck="false" autocapitalize="none" required></label><button class="quiet">Look up</button></form><div id="player"></div></section>
<section><button class="quiet" id="out">Sign out</button></section>
</main><div id="say" role="status" hidden></div>
<script>
const $=id=>document.getElementById(id);let tok=null,frozen=false;try{tok=localStorage.getItem("vantage")}catch{}
const post=async(p,b)=>{try{const r=await fetch(p,{method:"POST",body:JSON.stringify(b)});return await r.json()}catch{return{error:"no connection"}}};
let pin="";
const say=t=>{$("say").textContent=t;$("say").hidden=false;clearTimeout(say.t);say.t=setTimeout(()=>$("say").hidden=true,4000)};
const act=async(d,a={})=>{let r=await post("/staff",{tok,do:d,...a,...(pin?{pin}:{})});if(r.pin){pin=prompt(r.error)||"";if(pin)r=await post("/staff",{tok,do:d,...a,pin})}if(r.error)say(r.error);return r};
const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!==undefined)e.textContent=x;return e};
const btn=(x,c,f)=>{const b=el("button",c,x);b.type="button";b.onclick=f;return b};
const when=t=>new Date(t).toLocaleString([], {dateStyle:"short",timeStyle:"short"});
const show=on=>{$("app").hidden=!on;$("login").hidden=on};
async function load(){const s=await post("/staff",{tok,do:"safety"});if(s.error){show(false);if(s.error==="no connection")say(s.error);return}show(true);
 const [h,t]=await Promise.all([act("health"),act("tickets")]);frozen=s.freeze;
 $("nums").replaceChildren(...[[h.online,"online"],[h.today,"requests today"],[(t.rows||[]).filter(x=>x.open).length,"open tickets"]].map(([n,l])=>{const d=el("div");d.append(el("b","",n??"-"),el("span","",l));return d}));
 $("freeze").textContent=frozen?"Turn staff tools back on":"Pause all staff tools";
 $("alerts").replaceChildren(...(s.alerts.length?s.alerts.slice(0,8).map(a=>{const d=el("div","item");d.append(el("div","",a.text),el("div","dim",when(a.at)));return d}):[el("div","dim","Nothing new.")]));
 const open=(t.rows||[]).filter(x=>x.open);
 $("tickets").replaceChildren(...(open.length?open.slice(0,15).map(x=>{const d=el("div","item"),i=el("input");i.placeholder="Answer";i.setAttribute("aria-label","Answer "+x.by);i.maxLength=500;
  d.append(el("div","",x.by+(x.kind==="appeal"?" appeals a block":x.kind==="apply"?" applies for staff":" needs help")),el("div","",x.text));for(const m of x.msgs)d.append(el("div","dim",m.n+": "+m.text));
  const go=async a=>{const r=await act("ticket",{id:x.id,...a});if(r.ok)load()},r=el("div","row");
  r.append(btn("Answer","quiet",()=>i.value&&go({text:i.value})));if(x.kind==="help")r.append(btn("Close","quiet",()=>go({close:true})));else r.append(btn("Accept","quiet",()=>go({close:true,yes:true})),btn("Deny","bad",()=>go({close:true})));
  i.style.marginTop="8px";d.append(i,r);return d}):[el("div","dim","No open tickets.")]));}
$("lf").onsubmit=async e=>{e.preventDefault();const r=await post("/web/login",{code:$("code").value});if(r.error)return say(r.error);tok=r.tok;try{localStorage.setItem("vantage",tok)}catch{}$("code").value="";load()};
$("af").onsubmit=async e=>{e.preventDefault();const r=await act("announce",{text:$("atext").value,style:"chat",hours:24,who:$("awho").value});if(r.id||r.ok){$("atext").value="";say("Sent.")}};
$("freeze").onclick=async()=>{const r=await act("safety_set",{freeze:!frozen});if(r.ok)load()};
$("again").onclick=load;$("out").onclick=async()=>{await act("web_out");try{localStorage.removeItem("vantage")}catch{}tok=null;show(false)};
$("pf").onsubmit=async e=>{e.preventDefault();const n=$("pname").value.trim();const r=await act("timeline",{player:n});if(r.error)return;const d=el("div");d.style.marginTop="12px";
 const reason=el("input");reason.placeholder="Reason";reason.setAttribute("aria-label","Reason");reason.maxLength=120;
 const a=el("div","row"),go=async(k,x,m)=>{const q=await act(k,{player:n,reason:reason.value,...x});if(!q.error){say(m);$("pf").requestSubmit()}};
 a.append(btn(r.mute?"Unmute":"Mute","quiet",()=>go("mute",r.mute?{off:true}:{},r.mute?"Unmuted.":"Muted.")),btn("Block for a week","bad",()=>go("block",{days:7,hours:168},"Blocked.")),btn("Unblock","quiet",()=>go("unblock",{},"Unblocked.")));
 d.append(el("h2","",r.n+(r.names.length>1?" (was "+r.names.slice(0,-1).join(", ")+")":"")),reason,a);
 for(const x of r.rows.slice(0,20)){const i=el("div","item");i.append(el("div","",x.text),el("div","dim",when(x.at)));d.append(i)}$("player").replaceChildren(d)};
tok?load():show(false);
</script></body></html>`;
