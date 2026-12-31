"use strict";
/* القوانين العراقية — نسخة الموقع. البيانات مضمّنة في data.js (تعمل من file:// وبلا خادم). */
let LAWS = [];
let byId = {};
let ALL = [];
let dataReady = false;
const MAIN_LAWS = ["constitution", "civil-code", "penal-code", "civil-procedure", "criminal-procedure", "personal-status"];
const $app = document.getElementById("app");
const $tabs = document.getElementById("tabbar");

/* ---------- أيقونات SVG أصلية خطّية ---------- */
const I = {
  scales: '<svg viewBox="0 0 24 24"><path d="M12 3v18M8 21h8M12 5H5m7 0h7M5 5l-2.2 5a3.4 3.4 0 0 0 4.4 0L5 5zm14 0l-2.2 5a3.4 3.4 0 0 0 4.4 0L19 5z"/><circle cx="12" cy="3" r="1"/></svg>',
  building: '<svg viewBox="0 0 24 24"><path d="M3 21h18M5 21V10m4.7 11V10m4.6 11V10M19 21V10M2.5 10L12 3l9.5 7z"/></svg>',
  book: '<svg viewBox="0 0 24 24"><path d="M5 4a1 1 0 0 1 1-1h13v16H6a1 1 0 0 0-1 1zM5 19a1 1 0 0 1 1-1h13v3H6a1 1 0 0 1-1-1z"/></svg>',
  doc: '<svg viewBox="0 0 24 24"><path d="M7 3h7l4 4v14H7zM14 3v4h4M10 12h5M10 16h5"/></svg>',
  gavel: '<svg viewBox="0 0 24 24"><path d="M13.5 4.5l6 6M11 7l6 6M9.5 8.5L4 14l6 6 5.5-5.5M14 3l7 7"/></svg>',
  people: '<svg viewBox="0 0 24 24"><circle cx="9" cy="8" r="3.2"/><path d="M3.5 20c.6-3.2 2.8-5 5.5-5s4.9 1.8 5.5 5M16 5.4a3.2 3.2 0 0 1 0 5.9M17.8 15.4c1.6.7 2.6 2.3 2.9 4.6"/></svg>',
  search: '<svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.8-3.8"/></svg>',
  chev: '<svg class="chev" viewBox="0 0 24 24"><path d="M14.5 5.5L8 12l6.5 6.5"/></svg>',
  back: '<svg viewBox="0 0 24 24"><path d="M9 5l7 7-7 7"/></svg>',
  home: '<svg viewBox="0 0 24 24"><path d="M4 11l8-7 8 7M6 9.5V20h12V9.5"/></svg>',
  spark: '<svg viewBox="0 0 24 24"><path d="M12 4l1.7 4.3L18 10l-4.3 1.7L12 16l-1.7-4.3L6 10l4.3-1.7zM18.5 15.5l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8z"/></svg>',
  send: '<svg viewBox="0 0 24 24"><path d="M20.5 3.5L11 13M20.5 3.5L14 20.5l-3-7.5-7.5-3z"/></svg>',
  key: '<svg viewBox="0 0 24 24"><circle cx="8" cy="15" r="4.5"/><path d="M11.2 11.8L20 3m-3.5 3.5l3 3"/></svg>',
};
const LAW_ICON = { constitution: I.building, "civil-code": I.book, "penal-code": I.scales, "civil-procedure": I.doc, "criminal-procedure": I.gavel, "personal-status": I.people, "jaafari-code": I.book };
const LAW_SHORT = { constitution: "الدستور", "civil-code": "القانون المدني", "penal-code": "قانون العقوبات", "civil-procedure": "قانون المرافعات المدنية", "criminal-procedure": "قانون أصول المحاكمات الجزائية", "personal-status": "قانون الأحوال الشخصية", "jaafari-code": "المدونة الجعفرية" };

function lawFullName(l) {
  if (l.id === "constitution") return "دستور جمهورية العراق لسنة 2005";
  if (l.id === "jaafari-code") return "مدونة الأحكام الشرعية الجعفرية (قرار المصادقة رقم 10 لسنة 2025)";
  return `${l.title} رقم ${l.number} لسنة ${l.year} المعدل`;
}
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

/* ---------- تطبيع عربي للبحث ---------- */
function normalize(s) {
  return String(s ?? "")
    .replace(/[٠-٩]/g, d => "٠١٢٣٤٥٦٧٨٩".indexOf(d))
    .replace(/[۰-۹]/g, d => "۰۱۲۳۴۵۶۷۸۹".indexOf(d))
    .replace(/[ً-ٰٟ]/g, "")            // تشكيل
    .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه")
    .replace(/ؤ/g, "و").replace(/ئ/g, "ي").replace(/ـ/g, "")
    .toLowerCase();
}
const stripAl = w => (w.length > 3 && w.startsWith("ال")) ? w.slice(2) : w;
const tokens = s => normalize(s).split(/[^a-z0-9\u0621-\u064A]+/).filter(w => w.length > 1);

/* تحقق لكل قانون على حدة: الناقص/التالف يظهر بحالته ولا يُسقط الموقع */
function sanitizeLaw(raw) {
  if (!raw || typeof raw !== "object" || !(raw.id in LAW_SHORT)) return null;
  if (!Array.isArray(raw.sections)) return null;
  const sections = [];
  for (const sec of raw.sections) {
    if (!sec || !Array.isArray(sec.articles)) continue;
    const articles = [];
    for (const a of sec.articles) {
      if (!a || !Number.isSafeInteger(+a.number) || +a.number < 1 || typeof a.text !== "string" || !a.text.trim()) continue;
      articles.push({
        number: Math.trunc(+a.number),
        text: a.text,
        reviewNote: typeof a.reviewNote === "string" ? a.reviewNote.trim() : "",
        status: typeof a.status === "string" && a.status.trim() ? a.status.trim() : "سارية",
        footnotes: (Array.isArray(a.footnotes) ? a.footnotes : (a.footnotes ? [a.footnotes] : []))
          .filter(f => typeof f === "string" && f.trim()),
      });
    }
    if (articles.length) sections.push({ title: typeof sec.title === "string" && sec.title ? sec.title : "مواد القانون", articles });
  }
  if (!sections.length) return null;
  const total = Number.isFinite(+raw.totalArticles) ? Math.trunc(+raw.totalArticles) : 0;
  return { ...raw, sections, totalArticles: total };
}
function setLaws(rawList) {
  LAWS = (Array.isArray(rawList) ? rawList : []).map(sanitizeLaw).filter(Boolean);
  byId = Object.fromEntries(LAWS.map(l => [l.id, l]));
  ALL = [];
  for (const law of LAWS) {
    law._flat = [];
    law.sections.forEach((sec, si) => sec.articles.forEach(a => {
      const e = { law, sec, si, a, idx: law._flat.length, norm: normalize(a.text), secNorm: normalize(sec.title) };
      law._flat.push(e); ALL.push(e);
    }));
    law._incomplete = law._flat.length !== law.totalArticles ||
      law._flat.some((e, i) => e.a.number !== i + 1 || e.a.text.includes("حجبناه") ||
        e.a.text.startsWith("غير واردة في النص") || e.a.status === "غير واردة في المصدر");
  }
}
const incompleteNote = law => law && law._incomplete
  ? `<div class="warn-note">النص ناقص أو ترقيم المواد غير متسلسل. يُرجى الرجوع إلى الوقائع العراقية.</div>` : "";
const review = a => a.reviewNote ? `<div class="warn-note">${esc(a.reviewNote)}</div>` : "";
const canExplain = e => !e.law._incomplete && e.a.status === "سارية";
const extraText = (title, body) => body ? `<details class="card amend"><summary>${esc(title)}</summary><p style="white-space:pre-wrap">${esc(body)}</p></details>` : "";
function sourceVia(law) {
  const name = (law && law.sourceName) || "";
  if (name.includes("التسوية")) return "عبر موقع التسوية";
  if (name.includes("قضيتي")) return "عبر موقع قضيتي";
  return "عبر مصدر وسيط";
}
const sourceLine = law =>
  `منقول عن قاعدة التشريعات العراقية ${sourceVia(law)} — النص المعتمد عند الاختلاف هو المنشور في الوقائع العراقية`;
const httpsOnly = u => (typeof u === "string" && u.startsWith("https://")) ? u : "";
function statusBadge(a) {
  if (!a.status || a.status === "سارية") return "";
  return `<span class="${a.status === "ملغاة" ? "badge-repealed" : "badge-status"}">${a.status === "ملغاة" ? "⚠ مادة ملغاة" : esc(a.status)}</span>`;
}
const STOP = new Set("ما ماذا شنو شلون كيف هل في من الى على عن ان أن إن هو هي التي الذي هذا هذه ذلك مع عند بعد قبل بين غير كل أي اي لا لم لن لو اذا إذا اريد أريد ممكن عندي لي له لها به بها فيه فيها منه منها عليه عليها كان تكون يكون قد لقد تم يتم حول ضمن لدى نحو عبر خلال ضد لدى".split(" ").map(normalize));
const LAW_HINTS = [
  ["penal-code", ["عقوبات", "سرقة", "سرقه", "قتل", "حبس", "سجن", "غرامة", "غرامه", "جريمة", "جريمه", "اعدام"]],
  ["civil-code", ["مدني", "عقد", "تعويض", "بيع", "ايجار", "إيجار", "ملكية", "ملكيه", "دين"]],
  ["civil-procedure", ["مرافعات", "دعوى", "محكمة البداءة", "استئناف مدني"]],
  ["criminal-procedure", ["اصول المحاكمات", "أصول المحاكمات", "تحقيق", "توقيف", "قبض", "محاكمة جزائية"]],
  ["personal-status", ["احوال شخصية", "أحوال شخصية", "زواج", "طلاق", "حضانة", "حضانه", "نفقة", "نفقه", "مهر"]],
  ["jaafari-code", ["جعفرية", "جعفرية", "مدونة", "مدونه"]],
  ["constitution", ["دستور", "دستورية"]],
];

function countWord(hay, t) { // مطابقة ببداية كلمة (أو بعد «ال») حتى لا تطابق «قدم» داخل «يقدم»
  let c = 0, pos = hay.indexOf(t);
  while (pos !== -1 && c < 6) {
    const before = pos === 0 ? " " : hay[pos - 1];
    if (!/[\u0621-\u064A]/.test(before) || hay.slice(Math.max(0, pos - 2), pos) === "ال") c++;
    pos = hay.indexOf(t, pos + t.length);
  }
  return c;
}
function scoreEntry(e, qtoks, phrase) {
  let score = 0, hits = 0;
  for (const t of qtoks) {
    const bare = stripAl(t);
    let c = countWord(e.norm, t);
    if (!c && bare !== t) c = countWord(e.norm, bare);
    if (c) { hits++; score += 2 + Math.min(c, 4); }
    if (e.secNorm.includes(t) || (bare !== t && e.secNorm.includes(bare))) score += 3;
  }
  if (phrase && phrase.length > 3 && e.norm.includes(phrase)) score += 10;
  if (hits === qtoks.length && qtoks.length > 1) score += 6;
  return { score, hits };
}
function articleReference(query) {
  const s = normalize(query).replace(/[^ء-ي0-9]+/g," ").trim();
  const match = s.match(/(?:^| )(?:الماده|ماده) *(?:رقم *)?([0-9]+)(?: |$)/) || s.match(/^(?:رقم )?(\d+)(?: مكررا?)?$/);
  if (!match) return null;
  const aliases = [
    ["jaafari-code", ["جعفرية","المدونة","الجعفرية"]],
    ["personal-status", ["الأحوال الشخصية","الأحوال"]],
    ["criminal-procedure", ["أصول المحاكمات","المحاكمات الجزائية"]],
    ["civil-procedure", ["المرافعات","مرافعات"]],
    ["penal-code", ["العقوبات","عقوبات"]],
    ["civil-code", ["المدني","مدني"]],
    ["constitution",["الدستور","دستور"]]
  ];
  const law = aliases.find(([,terms]) => terms.some(t => (" "+s+" ").includes(" "+normalize(t)+" ")));
  return { number:+match[1], id:law?.[0], repeated:s.includes("مكرر") };
}
function searchArticles(query, lawId = null, limit = 100) {
  const ref = articleReference(query);
  if (ref) return LAWS.filter(l => (!lawId || lawId === l.id) && (!ref.id || ref.id === l.id))
    .map(l => l._flat.find(x => x.a.number === ref.number && (!ref.repeated || x.a.text.includes("مكرر"))))
    .filter(Boolean).map(e => ({e,score:100,hits:1})).slice(0,limit);
  const qtoks = [...new Set(tokens(query).filter(t => !STOP.has(t)))];
  const phrase = normalize(query).trim();
  if (!qtoks.length) return [];
  const hintLaws = new Set();
  const nq = normalize(query);
  for (const [id, words] of LAW_HINTS) if (words.some(w => nq.includes(normalize(w)))) hintLaws.add(id);
  const pool = lawId ? (byId[lawId] ? byId[lawId]._flat : []) : ALL;
  const out = [];
  for (const e of pool) {
    const { score, hits } = scoreEntry(e, qtoks, phrase);
    if (!hits) continue;
    let bonus = hintLaws.has(e.law.id) ? 4 : 0;
    if (nq.includes("عقوب") && e.norm.includes("يعاقب")) bonus += 5;
    if (e.norm.includes("في غير الاحوال المنصوص عليها")) bonus += 6; // القاعدة العامة المتبقية
    out.push({ e, score: score + bonus, hits });
  }
  out.sort((x, y) => y.score - x.score || y.hits - x.hits);
  return out.slice(0, limit);
}
function snippet(e, query, len = 220) {
  const text = e.a.text.replace(/\s+/g, " ");
  const nt = normalize(text);
  let pos = -1;
  for (const t of tokens(query)) { pos = nt.indexOf(t); if (pos === -1) pos = nt.indexOf(stripAl(t)); if (pos !== -1) break; }
  if (pos <= 40) return text.slice(0, len) + (text.length > len ? "…" : "");
  const start = Math.max(0, pos - 60);
  return "…" + text.slice(start, start + len) + (start + len < text.length ? "…" : "");
}

/* ---------- هيكل عام ---------- */
function header({ title, sub = "", back = null, small = false, extra = "" }) {
  return `<header>
    <svg class="pattern" preserveAspectRatio="none" aria-hidden="true"><defs>
      <pattern id="geo" width="56" height="56" patternUnits="userSpaceOnUse">
        <path d="M28 4 L52 28 L28 52 L4 28 Z" fill="none" stroke="#FFFFFF" stroke-width="1"/>
        <circle cx="28" cy="28" r="3" fill="none" stroke="#FFFFFF" stroke-width="1"/>
      </pattern></defs><rect width="100%" height="100%" fill="url(#geo)"/></svg>
    <div class="row">
      ${back ? `<button class="back" data-go="${esc(back)}" aria-label="رجوع">${I.back}</button>` : `<div class="seal" aria-hidden="true">${I.scales}</div>`}
      <div class="titles"><h1 class="${small ? "small" : ""}">${esc(title)}</h1>${sub ? `<div class="sub">${esc(sub)}</div>` : ""}</div>
      ${extra}
      ${back ? `<div class="seal" aria-hidden="true">${I.scales}</div>` : ""}
    </div><div class="rule"></div></header>`;
}
function renderTabs(active, hidden) {
  $tabs.className = hidden ? "hidden" : "";
  if (hidden) { $tabs.innerHTML = ""; return; }
  $tabs.innerHTML = `<div class="bar">
    <button class="tab ${active === "home" ? "active" : ""}" data-go="#/">${I.home}<span>الرئيسية</span></button>
    <button class="tab ${active === "assistant" ? "active" : ""}" data-go="#/assistant">${I.spark}<span>المساعد</span></button>
  </div>`;
}
const FOOT = `<footer class="note">النصوص منقولة عن قاعدة التشريعات العراقية عبر موقعي التسوية وقضيتي، والنص المعتمد عند الاختلاف هو المنشور في الوقائع العراقية. هذا الموقع أداة اطلاع وبحث، ولا يغني عن استشارة محامٍ.</footer>`;
function go(hash) { if (location.hash === hash) route(); else location.hash = hash; }
document.addEventListener("click", ev => {
  const el = ev.target.closest("[data-go]");
  if (el) go(el.dataset.go);
});
function searchBox(id, placeholder, value = "") {
  return `<form class="search ${value ? "has-text" : ""}" id="${id}" role="search">
    ${I.search}<input type="search" enterkeyhint="search" placeholder="${esc(placeholder)}" value="${esc(value)}" aria-label="${esc(placeholder)}">
    <button type="button" class="clear" aria-label="مسح">✕</button></form>`;
}
function wireSearch(id, onSubmit) {
  const f = document.getElementById(id); if (!f) return;
  const input = f.querySelector("input");
  input.addEventListener("input", () => f.classList.toggle("has-text", !!input.value));
  f.querySelector(".clear").addEventListener("click", () => { input.value = ""; f.classList.remove("has-text"); input.focus(); });
  f.addEventListener("submit", e => { e.preventDefault(); onSubmit(input.value.trim()); });
  return input;
}
const articleHash = e => `#/law/${e.law.id}/article/${e.a.number}`;
function artCard(e, query = "", showLaw = false) {
  return `<button class="art-card" data-go="${esc(articleHash(e))}">
    <span class="head"><span class="no">المادة ${e.a.number}</span>${showLaw ? `<span class="lawname">${esc(LAW_SHORT[e.law.id])}</span>` : ""}${statusBadge(e.a)}</span>
    <span class="snippet">${esc(query ? snippet(e, query) : e.a.text.replace(/\s+/g, " ").slice(0, 220))}</span></button>`;
}

/* ---------- الرئيسية ---------- */
function viewHome() {
  renderTabs("home", false);
  const cards = MAIN_LAWS.map(id => {
    const l = byId[id];
    if (!l) return `<button class="law" data-go="#/law/${id}">
      <span class="chip">${LAW_ICON[id]}</span>
      <span class="mid"><span class="name">${esc(LAW_SHORT[id])}</span>
      <span class="count warn-text">النص قيد الإعداد</span></span>${I.chev}</button>`;
    return `<button class="law" data-go="#/law/${id}">
      <span class="chip">${LAW_ICON[id]}</span>
      <span class="mid"><span class="name">${esc(lawFullName(l))}</span>
      <span class="count${l._incomplete ? " warn-text" : ""}">${l._flat.length} مادة${l._incomplete ? " · ⚠ نص ناقص" : ""}</span></span>${I.chev}</button>`;
  }).join("");
  $app.innerHTML = header({ title: "القوانين العراقية", sub: "نصوص القوانين الستة مع بحث ومساعد يجيب من النصوص فقط" }) + `
  <main class="home">
    ${searchBox("home-search", "البحث في كل القوانين…")}
    <button class="comprehensive" data-go="#/search">
      <span class="t">البحث الشامل</span>
      <span class="s" style="display:block">البحث عن كلمة أو جملة داخل كل القوانين</span>
    </button>
    <div class="laws">${cards}</div>
  </main>` + FOOT;
  wireSearch("home-search", q => { if (q) go("#/search?q=" + encodeURIComponent(q)); });
  window.scrollTo(0, 0);
}

/* ---------- صفحة قانون ---------- */
function viewMissingLaw(id) {
  renderTabs("home", false);
  $app.innerHTML = header({ title: LAW_SHORT[id] || "قانون", sub: "النص قيد الإعداد", back: "#/", small: true }) + `
  <main><div class="card meta-card"><div class="warn-note">نص ${esc(LAW_SHORT[id] || "هذا القانون")} غير مضمّن أو تالف في هذه النسخة، فلن نعرض نصاً ناقصاً كأنه كامل. بقية القوانين تعمل كالمعتاد.</div></div></main>` + FOOT;
  window.scrollTo(0, 0);
}
function viewLaw(id) {
  const law = byId[id]; if (!law) return viewMissingLaw(id);
  renderTabs("home", false);
  const secs = law.sections.map((sec, si) => {
    const nums = sec.articles.map(a => a.number);
    const range = nums.length ? `المواد ${Math.min(...nums)} – ${Math.max(...nums)} · ${nums.length} مادة` : "بلا مواد";
    return `<button class="sec-card" data-go="#/law/${id}/section/${si}">
      <span class="num">${si + 1}</span>
      <span class="mid"><span class="name">${esc(sec.title)}</span>
      <span class="range" style="display:block">${range}</span></span>${I.chev}</button>`;
  }).join("");
  const jaafariLaw = byId["jaafari-code"];
  const jaafari = id === "personal-status" ? `
    <div class="section-title">مجموعة منفصلة ملحقة</div>
    <button class="law jaafari" data-go="#/law/jaafari-code">
      <span class="chip">${I.book}</span>
      <span class="mid"><span class="name">${esc(jaafariLaw ? lawFullName(jaafariLaw) : LAW_SHORT["jaafari-code"])}</span>
      <span class="count${jaafariLaw && jaafariLaw._incomplete ? " warn-text" : ""}">${jaafariLaw ? `${jaafariLaw._flat.length} مادة · ترقيم مستقل${jaafariLaw._incomplete ? " · ⚠ نص ناقص" : ""}` : "النص قيد الإعداد"}</span></span>${I.chev}</button>` : "";
  $app.innerHTML = header({ title: LAW_SHORT[id], sub: lawFullName(law), back: id === "jaafari-code" ? "#/law/personal-status" : "#/", small: true }) + `
  <main>
    <div class="card meta-card">
      <div class="gazette">${esc(law.gazette || "")}</div>
      <div>عدد المواد: <b>${law._flat.length}</b> · المصدر: ${esc(sourceLine(law))}</div>
      ${incompleteNote(law)}
      <details class="amend"><summary>ملاحظة التعديلات والمصدر</summary><p>${esc(law.amendmentsNote || "")}\n${esc(law.sourceName || "")}</p></details>
    </div>
    ${searchBox("law-search", "ادخل رقم مادة أو كلمة للبحث داخل هذا القانون…")}
    <div id="law-results"></div>
    <div class="row-actions">
      <button class="pill primary" id="read-all">قراءة التشريع كاملاً</button>
      <button class="pill" data-go="#/assistant?law=${id}">اسأل المساعد عن هذا القانون</button>
    </div>
    ${jaafari}
    ${extraText(law.id === "constitution" ? "الديباجة" : "المقدمة", law.preamble)}
    <div class="section-title">الأبواب والفصول</div>
    ${secs}
    ${extraText("خاتمة النص والهوامش الملحقة", law.closingText)}
  </main>` + FOOT;
  document.getElementById("read-all").addEventListener("click", () => go(`#/law/${id}/all`));
  wireSearch("law-search", q => {
    if (!q) return;
    const box = document.getElementById("law-results");
    const ref = articleReference(q);
    if (ref) {
      const hit = searchArticles(q,id,1)[0];
      if (hit) return go(articleHash(hit.e));
      box.textContent = "لا توجد مادة مطابقة في هذا القانون.";
      return;
    }
    const res = searchArticles(q, id, 60);
    box.innerHTML = res.length
      ? `<div class="results-count">${res.length} نتيجة داخل ${esc(LAW_SHORT[id])} عن «${esc(q)}»</div>` + res.map(r => artCard(r.e, q)).join("")
      : `<div class="hint">ما لكيت نتائج عن «${esc(q)}» داخل هذا القانون. جرّب كلمة أخرى أو البحث الشامل.</div>`;
    box.scrollIntoView({ behavior: "smooth", block: "start" });
  });
  window.scrollTo(0, 0);
}

/* ---------- مواد باب / قراءة كاملة ---------- */
function viewSection(id, si) {
  const law = byId[id]; if (!law) return viewMissingLaw(id);
  const sec = law.sections[si];
  if (!sec) {
    renderTabs("home", false);
    $app.innerHTML = header({ title: LAW_SHORT[id], sub: "الباب غير موجود", back: `#/law/${id}`, small: true }) +
      `<main><div class="hint">هذا الباب غير موجود في نص القانون المضمّن.</div></main>` + FOOT;
    window.scrollTo(0, 0); return;
  }
  renderTabs("home", false);
  const entries = law._flat.filter(e => e.si === si);
  $app.innerHTML = header({ title: LAW_SHORT[id], sub: sec.title, back: `#/law/${id}`, small: true }) + `
  <main>
    <div class="results-count">${entries.length} مادة</div>
    ${entries.map(e => artCard(e)).join("")}
  </main>` + FOOT;
  window.scrollTo(0, 0);
}
function viewAll(id) {
  const law = byId[id]; if (!law) return viewMissingLaw(id);
  renderTabs("home", false);
  let shown = 0;
  $app.innerHTML = header({ title: LAW_SHORT[id], sub: "قراءة التشريع كاملاً — " + law._flat.length + " مادة", back: `#/law/${id}`, small: true }) + `
  <main>${extraText("المقدمة", law.preamble)}<div id="all-list" style="display:flex;flex-direction:column;gap:10px"></div>
  <button class="pill" id="more">عرض المزيد من المواد</button>${extraText("خاتمة النص والهوامش الملحقة", law.closingText)}</main>` + FOOT;
  const list = document.getElementById("all-list"), more = document.getElementById("more");
  const add = () => {
    const slice = law._flat.slice(shown, shown + 100);
    list.insertAdjacentHTML("beforeend", slice.map(e => artCard(e)).join(""));
    shown += slice.length;
    more.textContent = shown >= law._flat.length ? "وصلت إلى نهاية التشريع" : `عرض المزيد (${shown} من ${law._flat.length})`;
    more.disabled = shown >= law._flat.length;
  };
  more.addEventListener("click", add); add();
  window.scrollTo(0, 0);
}

/* ---------- صفحة المادة ---------- */
function viewArticle(id, num) {
  const law = byId[id]; if (!law) return viewMissingLaw(id);
  const e = law._flat.find(x => x.a.number === +num);
  if (!e) {
    renderTabs("home", false);
    $app.innerHTML = header({ title: LAW_SHORT[id], sub: "المادة غير موجودة", back: `#/law/${id}`, small: true }) +
      `<main><div class="hint">ما لكيت مادة برقم ${esc(String(num))} في هذا القانون (مواده الموجودة ${law._flat.length}).</div></main>` + FOOT;
    window.scrollTo(0, 0); return;
  }
  renderTabs("home", false);
  const prev = law._flat[e.idx - 1], next = law._flat[e.idx + 1];
  const st = statusBadge(e.a);
  const notes = (e.a.footnotes || []).filter(Boolean);
  $app.innerHTML = header({ title: `المادة ${e.a.number}`, sub: `${lawFullName(law)} — ${e.sec.title}`, back: `#/law/${id}/section/${e.si}`, small: true }) + `
  <main>
    <div class="counter">المادة ${e.idx + 1} من أصل ${law._flat.length} مادة ${st}</div>
    ${e.a.status === "ملغاة" ? `<div class="warn-note">تنبيه: هذه المادة ملغاة، فلا تُعتمد كحكم سارٍ؛ راجع هوامش التعديل أسفل النص.</div>` : ""}
    ${incompleteNote(law)}
    <div class="row-actions">
      <button class="pill" ${prev ? `data-go="${articleHash(prev)}"` : "disabled"}>السابق${prev ? ` (${prev.a.number})` : ""}</button>
      <button class="pill" ${next ? `data-go="${articleHash(next)}"` : "disabled"}>التالي${next ? ` (${next.a.number})` : ""}</button>
    </div>
    ${review(e.a)}
    <article class="article-text"><div class="label">نص المادة</div><div class="body">${esc(e.a.text)}</div></article>
    ${notes.length ? `<div class="card footnotes"><div class="label">هوامش وتعديلات على المادة</div>${notes.map(n => `<p>${esc(n)}</p>`).join("")}</div>` : ""}
    <div class="card meta-card">
      <span class="source-badge">${I.book} المصدر: ${esc(sourceLine(law))}</span>
      <div style="margin-top:10px" class="gazette">${esc(law.gazette || "")}</div>
      ${law.amendmentsNote ? `<details class="amend"><summary>ملاحظة التعديلات</summary><p>${esc(law.amendmentsNote)}</p></details>` : ""}
      ${httpsOnly(law.officialUrl) ? `<div style="margin-top:8px"><a href="${esc(httpsOnly(law.officialUrl))}" target="_blank" rel="noopener noreferrer">النص في قاعدة التشريعات الرسمية ↗</a></div>` : ""}
    </div>
    <div class="row-actions">
      <button class="pill" id="copy-btn">نسخ نص المادة</button>
      <button class="pill primary" data-go="#/assistant?law=${id}&article=${e.a.number}">ناقش هذه المادة</button>
    </div>
    <div class="row-actions">
      <button class="pill" data-go="#/law/${id}/section/${e.si}">تصفح هذا الباب</button>
      <button class="pill" data-go="#/law/${id}">تصفح التشريع بالكامل</button>
    </div>
  </main>` + FOOT;
  document.getElementById("copy-btn").addEventListener("click", async ev => {
    const btn = ev.currentTarget;
    const text = [
      `المادة ${e.a.number} — ${lawFullName(law)}`,
      e.a.status === "سارية" ? "سارية بحسب المصدر" : e.a.status,
      law._incomplete && "النص ناقص أو ترقيم المواد غير متسلسل.",
      e.a.reviewNote && "ملاحظة المحرّر — " + e.a.reviewNote,
      e.a.text, notes.length && "الهوامش والتعديلات", ...notes,
      law.sourceName || sourceLine(law), law.gazette, httpsOnly(law.officialUrl)
    ].filter(Boolean).join("\n");
    try { await navigator.clipboard.writeText(text); btn.textContent = "تم النسخ"; }
    catch {
      const ta = document.createElement("textarea"); ta.value = text; document.body.appendChild(ta);
      ta.select(); try { document.execCommand("copy"); btn.textContent = "تم النسخ"; } catch { btn.textContent = "تعذّر النسخ"; }
      ta.remove();
    }
    btn.classList.add("done");
    setTimeout(() => { btn.textContent = "نسخ نص المادة"; btn.classList.remove("done"); }, 2000);
  });
  window.scrollTo(0, 0);
}

/* ---------- البحث الشامل ---------- */
function viewSearch(params) {
  renderTabs("home", false);
  const q = params.get("q") || "";
  let body = `<div class="hint">اكتب كلمة أو جملة، وراح أبحث داخل القوانين الستة والمدونة الجعفرية كلها، مع اسم القانون ورقم المادة في كل نتيجة.</div>`;
  if (q) {
    const res = searchArticles(q, null, 100);
    body = res.length
      ? `<div class="results-count">${res.length} نتيجة عن «${esc(q)}»${res.length === 100 ? " (أقرب 100)" : ""}</div>` + res.map(r => artCard(r.e, q, true)).join("")
      : `<div class="hint">ما لكيت نتائج عن «${esc(q)}» في النصوص المضمّنة. جرّب كلمة أقصر أو صيغة أخرى.</div>`;
  }
  $app.innerHTML = header({ title: "البحث الشامل", sub: "بحث داخل كل القوانين الستة والمدونة الجعفرية", back: "#/", small: true }) + `
  <main>${searchBox("global-search", "كلمة أو جملة… مثل: السرقة", q)}${body}</main>` + FOOT;
  const input = wireSearch("global-search", v => go("#/search" + (v ? "?q=" + encodeURIComponent(v) : "")));
  if (!q && input) input.focus();
  window.scrollTo(0, 0);
}

/* ---------- المساعد ---------- */
const KEY_LS = "iraqi-laws-gemini-key";
let chatState = null; // {context:{lawId,article}|null, messages:[{role,html}]}
function explainFromText(e) {
  if (!canExplain(e)) return "راجع حالة المادة وملاحظات النقل في المصدر الرسمي قبل الاستناد إليها.";
  const sents = e.a.text.replace(/\s+/g, " ").split(/(?<=[.؛])\s+/).filter(s => s.trim().length > 8);
  const core = sents.slice(0, 2).join(" ");
  let extra = "";
  const m = e.a.text.match(/يعاقب[^.؛\n]*/);
  if (m && !core.includes(m[0].slice(0, 20))) extra = ` والعقوبة كما وردت بالنص: «${m[0].trim()}».`;
  const repealed = e.a.status === "ملغاة" ? "تنبيه: هذه المادة ملغاة، فلا تُعتمد كحكم سارٍ. " : "";
  return `${repealed}هذه المادة وردت ضمن «${e.sec.title}» في ${LAW_SHORT[e.law.id]}. وخلاصتها من نصّها نفسه: ${core}${extra} هذا شرح موجز مولّد من النص أعلاه فقط، والنص الكامل هو المرجع.`;
}
function answerCard(e, query, others) {
  const more = others.length ? `<div class="more-arts"><span class="lbl">مواد قريبة من سؤالك:</span>
    ${others.map(o => `<button data-go="${esc(articleHash(o.e))}"><b>المادة ${o.e.a.number} — ${esc(LAW_SHORT[o.e.law.id])}</b> ${statusBadge(o.e.a)}<br>${esc(snippet(o.e, query, 150))}</button>`).join("")}</div>` : "";
  return `<section class="answer">
    <div class="art-title"><button data-go="${esc(articleHash(e))}">المادة ${e.a.number} — ${esc(lawFullName(e.law))}</button></div>
    ${e.a.status && e.a.status !== "سارية" ? `<div class="status-line">${statusBadge(e.a)}${e.a.status === "ملغاة" ? `<span class="repealed-note">لا تُعتمد كحكم سارٍ</span>` : ""}</div>` : ""}
    ${incompleteNote(e.law)}${review(e.a)}
    <div class="quote">«${esc(e.a.text)}»</div>
    <div class="explain-label">${canExplain(e) ? "الشرح المولّد قد يخطئ. راجع المصدر الرسمي." : "توقّف الشرح التلقائي"}</div>
    <div class="explain">${esc(explainFromText(e))}</div>
    <div class="source"><span class="source-badge">${I.book} المصدر: ${esc(sourceLine(e.law))} — ${esc(e.law.gazette || "")}</span></div>
    ${more}
    <div class="row-actions" style="margin-top:14px">
      <button class="pill" data-act="discuss" data-law="${esc(e.law.id)}" data-num="${e.a.number}">ناقش المادة</button>
      <button class="pill" data-act="rulings">أحكام مشابهة</button>
      <button class="pill" data-go="${esc(articleHash(e))}">افتح المادة</button>
    </div></section>`;
}
const RULINGS_MSG = "بصدق: ما عندي بيانات أحكام قضائية أو قرارات تمييزية مضمّنة في هذا الموقع، فما أقدر أعرض أحكاماً مشابهة ولا أخمّن قرار قاضٍ. اللي أقدر عليه هو عرض نصوص المواد القريبة من موضوعك من القوانين الستة والمدونة الجعفرية، وتكدر تبحث عن الأحكام في مصادرها الرسمية.";
const NOT_FOUND_MSG = "ما لقيت نص واضح في القوانين المضمّنة يجاوب عن سؤالك، وما راح أخمّن من عندي. جرّب تصيغ السؤال بكلمات من صلب الموضوع (مثل: السرقة، الحضانة، الإيجار)، أو ابحث برقم مادة محددة.";

const GEMINI_MODELS = ["gemini-3.8-flash", "gemini-2.5-flash", "gemini-2.5-flash-lite"];
const SYSTEM_PROMPT = "أنت المساعد القانوني داخل تطبيق القوانين العراقية. افهم الفصحى والعراقي والأخطاء الإملائية والصياغات المختصرة مثل: اشرح لي هاي المادة، بسّطها، سوي هيج، أعطني مثال، قارن، لخّص، طبّقها على حالتي. " +
  "نطاقك كل القوانين المضمّنة لا الدستور وحده. نفّذ طلب المستخدم بالضبط: شرح أو تبسيط أو مثال أو مقارنة أو خطوات أو شروط أو استثناءات أو عقوبة أو تلخيص. " +
  "المواد المرفقة مصدرك المعتمد: اذكر القانون ورقم المادة، ولا تخترع مادة أو عقوبة أو حكماً قضائياً، وبيّن صراحة إذا المادة ملغاة أو تحتاج مطابقة. " +
  "إذا لم تكفِ المواد فلا ترفض ولا تقل خطأ: قل إن النص الواضح غير موجود في المرفق، وأعطِ إرشاداً عاماً موسوماً بأنه عام، واطلب المعلومة الناقصة الوحيدة. " +
  "لا تطلب بيانات سرية ولا تكررها، والشرح لا يغني عن محامٍ مختص في القضايا الحقيقية.";
function geminiError(status, body) {
  const lower = (body || "").toLowerCase();
  if (lower.includes("leaked")) return "هذا المفتاح انحظر لأنه انكشف. احذفه من Google AI Studio وسوّي مفتاحاً جديداً ولا ترسله لأي أحد.";
  if (lower.includes("free_tier") || lower.includes("free tier is not available")) return "الاستخدام المجاني غير مفعّل لمشروع هذا المفتاح. فعّل التحقق أو الفوترة في Google AI Studio أو سوّي مفتاحاً بمشروع ثانٍ.";
  if (lower.includes("api_key_invalid") || lower.includes("access_token_type_unsupported") || status === 400) return "المفتاح غير مقبول. انسخه كاملاً، وإذا سوّيته هسه انتظر دقيقة وحاول مرة ثانية.";
  if (status === 403) return "Google رفضت مشروع هذا المفتاح (403). راجع حالة المشروع في Google AI Studio أو سوّي مفتاحاً بمشروع ثانٍ.";
  if (status === 429) return "تجاوزت حد الاستخدام المؤقت. انتظر قليلاً وحاول مرة ثانية.";
  return "خدمة الشرح ردّت بخطأ (" + status + "). حاول مرة ثانية بعد قليل.";
}
/* فحص لاحق: أي «المادة N» في الشرح يجب أن تكون ضمن المرسلة؛ غيرها يُرفض الشرح كله */
function verifyExplanation(text, entries) {
  const allowed = new Set(entries.map(e => e.a.number));
  const n = normalize(text);
  const mentioned = [...n.matchAll(/(?:الماده|ماده)\s*(?:رقم\s*)?\(?\s*(\d{1,4})/g)].map(m => +m[1]);
  return mentioned.every(num => allowed.has(num)) ? text : null;
}
async function geminiExplain(key, question, entries) {
  const context = entries.map(e =>
    `المادة ${e.a.number} من ${lawFullName(e.law)} (ضمن: ${e.sec.title}) — حالة المادة: ${e.a.status || "غير مذكورة"}:\n${e.a.text}` +
    (e.a.footnotes.length ? `\nملاحظات/تعديلات على المادة: ${e.a.footnotes.join("\n")}` : "")
  ).join("\n\n");
  const prompt = `سؤال المستخدم: ${question}\n\nالمواد المسترجعة من القوانين المضمّنة (هي مصدرك الوحيد):\n${context}\n\nنفّذ طلب المستخدم بالضبط اعتماداً على هذه المواد، بالشكل الذي طلبه.`;
  let lastError = null;
  for (const model of GEMINI_MODELS) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 60000);
    let r;
    try {
      r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": key },
        signal: ctrl.signal,
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: SYSTEM_PROMPT }] },
          contents: [{ role: "user", parts: [{ text: prompt }] }],
          generationConfig: { temperature: 0.2, maxOutputTokens: 2048 },
        }),
      });
    } finally { clearTimeout(timer); }
    if (!r.ok) {
      lastError = new Error(geminiError(r.status, await r.text().catch(() => "")));
      if (![404, 429, 500, 503].includes(r.status)) throw lastError;
      continue;
    }
    const j = await r.json();
    const text = j.candidates?.[0]?.content?.parts?.map(p => p.text || "").join("").trim();
    if (!text) throw new Error("وصل رد فارغ من خدمة الشرح. حاول مرة ثانية.");
    const verified = verifyExplanation(text, entries);
    if (!verified) throw new Error("foreign-article");
    return verified;
  }
  throw lastError || new Error("خدمة الشرح ما ردّت. حاول مرة ثانية بعد قليل.");
}
function asksSimilarCases(q) {
  const n = normalize(q);
  if (/احكام مشابهه|احكام تمييزيه|احكام قضائيه|قرارات تمييزيه|قرارات مشابهه|قرارات قضائيه|قرارات محكمه التمييز|قرار تمييزي|قرار مشابه|حكم مشابه|حكم تمييزي|حكم سابق|سوابق|اجتهادات قضائيه|اجتهاد قضائي|احكام القضاء/.test(n)) return true;
  const toks = n.split(/\s+/);
  const caseWord = toks.some(t => /^(احكام|قرارات|سوابق|اجتهاد)/.test(t));
  const qualifier = toks.some(t => /^(مشابه|تمييز|قضائي|سابق)/.test(t));
  return caseWord && qualifier;
}
function isContextFollowUp(q) {
  const n = normalize(q);
  if (asksSimilarCases(q)) return false;
  return ["هذه الماده", "هاي الماده", "الماده نفسها", "ناقشها", "اشرحها", "شرحها", "اشرح", "بسط", "لخص",
    "مثال", "شنو يعني", "ماذا يعني", "سوي", "رتب", "قارن", "خطوات", "اختبرني", "شنو الشروط", "شنو العقوبه"]
    .some(p => n.includes(p));
}

function viewAssistant(params) {
  renderTabs("assistant", true); // التبويبات تختفي داخل المساعد
  const lawId = params.get("law"), artNum = params.get("article");
  if (!chatState) chatState = { context: null, messages: [] };
  if (lawId && byId[lawId]) {
    const ctx = { lawId, article: artNum ? +artNum : null };
    const same = chatState.context && chatState.context.lawId === ctx.lawId && chatState.context.article === ctx.article;
    if (!same) {
      chatState.context = ctx;
      if (ctx.article) {
        const e = byId[lawId]._flat.find(x => x.a.number === ctx.article);
        if (e) chatState.messages.push({ role: "bot", html: answerCard(e, "", []) });
      }
    }
  }
  const key = localStorage.getItem(KEY_LS) || "";
  const ctx = chatState.context;
  const ctxChip = ctx ? `<span class="context-chip">السياق: ${ctx.article ? `المادة ${ctx.article} — ` : ""}${esc(LAW_SHORT[ctx.lawId])}<button id="ctx-clear" aria-label="إلغاء السياق">✕</button></span>` : "";
  const welcome = chatState.messages.length ? "" : `<section class="answer plain">أهلاً بيك. أنا المساعد القانوني، وأجاوب من نصوص القوانين الستة والمدونة الجعفرية المضمّنة هنا فقط — أبحث أولاً في النصوص، وأعرض المادة بنصّها مع مصدرها، وإذا ما لقيت نص واضح أقول لك بصراحة. اسألني مثلاً: «شنو عقوبة السرقة؟» أو «المادة 446 عقوبات».</section>`;
  $app.innerHTML = header({
    title: "المساعد القانوني", sub: "يجيب من نصوص القوانين المضمّنة فقط", back: "#/", small: true,
    extra: `<button class="key-btn ${key ? "on" : ""}" id="key-open" aria-label="مفتاح Gemini الاختياري" title="مفتاح Gemini الاختياري">${I.key}</button>`,
  }) + `
  <main class="no-tabs">
    ${ctxChip}
    <div class="chat" id="chat">${welcome}${chatState.messages.map(m =>
      m.role === "user" ? `<div class="user-row"><div class="user-bubble">${esc(m.text)}</div></div>` : m.html).join("")}</div>
    <div class="chips">
      <button class="chip" data-ask="شنو عقوبة السرقة؟">شنو عقوبة السرقة؟</button>
      <button class="chip" data-ask="أحكام مشابهة">أحكام مشابهة</button>
      <button class="chip" data-ask="المادة 446 عقوبات">المادة 446 عقوبات</button>
    </div>
    <div class="composer-wrap">
      <form class="composer" id="composer">
        <textarea id="ask" rows="1" placeholder="اكتب سؤالك القانوني…" aria-label="سؤالك القانوني"></textarea>
        <button class="send" id="send" aria-label="إرسال" disabled>${I.send}</button>
      </form>
    </div>
  </main>
  <dialog id="key-dialog"><div class="dialog-body">
    <h2>مفتاح Gemini (اختياري)</h2>
    <p>بدون مفتاح، المساعد يشتغل بالبحث في النصوص المضمّنة ويعرض المادة وشرحاً موجزاً مولّداً منها. إذا أدخلت مفتاح Gemini الخاص بيك، يُستخدم لصياغة الشرح من المواد المسترجعة فقط.</p>
    <p class="warn">تحذير خصوصية: المفتاح يُحفظ في متصفحك أنت فقط (localStorage) ولا يُرسل إلا إلى Google عند السؤال، وسؤالك والمواد المسترجعة تُرسل إلى Google لمعالجتها. لا تدخل مفتاحاً لا تملكه.</p>
    <input id="key-input" type="password" placeholder="${key ? "يوجد مفتاح محفوظ — اتركه فارغاً للإبقاء عليه" : "AIza…"}" autocomplete="off" value="">
    <div class="row-actions">
      <button class="pill primary" id="key-save">حفظ</button>
      <button class="pill" id="key-delete">حذف المفتاح</button>
      <button class="pill" id="key-close">إغلاق</button>
    </div>
  </div></dialog>`;
  window.scrollTo(0, (lawId || params.get("q")) ? 0 : document.body.scrollHeight);

  const chat = document.getElementById("chat");
  const ask = document.getElementById("ask"), send = document.getElementById("send");
  ask.addEventListener("input", () => {
    send.disabled = !ask.value.trim();
    ask.style.height = "auto"; ask.style.height = Math.min(ask.scrollHeight, 120) + "px";
  });
  ask.addEventListener("keydown", e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); document.getElementById("composer").requestSubmit(); } });
  document.querySelectorAll("[data-ask]").forEach(b => b.addEventListener("click", () => { ask.value = b.dataset.ask; send.disabled = false; document.getElementById("composer").requestSubmit(); }));
  const clearBtn = document.getElementById("ctx-clear");
  if (clearBtn) clearBtn.addEventListener("click", () => { chatState.context = null; viewAssistant(new URLSearchParams()); });

  const dlg = document.getElementById("key-dialog");
  document.getElementById("key-open").addEventListener("click", () => dlg.showModal());
  document.getElementById("key-close").addEventListener("click", () => dlg.close());
  document.getElementById("key-save").addEventListener("click", () => {
    const v = document.getElementById("key-input").value.trim();
    if (v) localStorage.setItem(KEY_LS, v); // فارغ = إبقاء المحفوظ؛ الحذف بزرّه الصريح
    dlg.close(); viewAssistant(new URLSearchParams());
  });
  document.getElementById("key-delete").addEventListener("click", () => {
    localStorage.removeItem(KEY_LS); document.getElementById("key-input").value = ""; dlg.close(); viewAssistant(new URLSearchParams());
  });

  chat.addEventListener("click", e => {
    const b = e.target.closest("[data-act]"); if (!b) return;
    if (b.dataset.act === "rulings") pushBot(`<section class="answer plain">${esc(RULINGS_MSG)}</section>`);
    if (b.dataset.act === "discuss") {
      chatState.context = { lawId: b.dataset.law, article: +b.dataset.num };
      viewAssistant(new URLSearchParams());
      pushBot(`<section class="answer plain">تمام، صارت المادة ${b.dataset.num} من ${esc(LAW_SHORT[b.dataset.law])} سياق حديثنا. اسألني عنها، وراح أجاوب من نصّها والمواد القريبة منها في نفس القانون.</section>`);
    }
  });
  function pushBot(html) {
    chatState.messages.push({ role: "bot", html });
    chat.insertAdjacentHTML("beforeend", html);
    chat.lastElementChild.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  const autoQ = params.get("q");
  if (autoQ && chatState.lastAutoQ !== autoQ) {
    // رابط مُعدّ مسبقاً لا يُرسل ولا ينفق مفتاح المستخدم: يُملأ الحقل فقط بانتظار تأكيده
    chatState.lastAutoQ = autoQ;
    ask.value = autoQ;
    send.disabled = false;
    pushBot(`<section class="answer plain">وصلني سؤال جاهز من الرابط وملأتُه في صندوق الكتابة. راجعه واضغط إرسال بنفسك إن أردت جوابه؛ لن أرسل شيئاً تلقائياً.</section>`);
  }
  let sending = false;
  document.getElementById("composer").addEventListener("submit", async e => {
    e.preventDefault();
    const q = ask.value.trim(); if (!q || sending) return;
    sending = true;
    ask.value = ""; ask.style.height = "auto"; send.disabled = true;
    chatState.messages.push({ role: "user", text: q });
    chat.insertAdjacentHTML("beforeend", `<div class="user-row"><div class="user-bubble">${esc(q)}</div></div>`);
    const typing = document.createElement("div");
    typing.className = "typing"; typing.innerHTML = "<span></span><span></span><span></span>";
    chat.appendChild(typing);
    window.scrollTo({ top: document.body.scrollHeight, behavior: "smooth" });
    try {
      const html = await answerQuestion(q);
      typing.remove(); pushBot(html);
    } catch {
      typing.remove();
      pushBot(`<section class="answer plain">${esc(NOT_FOUND_MSG)}</section>`);
    } finally {
      sending = false;
      send.disabled = !ask.value.trim();
    }
  });

  async function answerQuestion(q) {
    const nq = normalize(q);
    if (asksSimilarCases(q)) return `<section class="answer plain">${esc(RULINGS_MSG)}</section>`;
    const ctxNow = chatState.context;
    // متابعة صريحة عن مادة السياق نفسها فقط؛ غيرها لا يتجاوز بوابة «ما لقيت نص»
    if (ctxNow && ctxNow.article && isContextFollowUp(q) && byId[ctxNow.lawId]) {
      const e = byId[ctxNow.lawId]._flat.find(x => x.a.number === ctxNow.article);
      if (e) return answerCard(e, q, []);
    }
    // رقم مادة صريح
    const ref = articleReference(q);
    if (ref) {
      const found = searchArticles(q, ref.id || ctxNow?.lawId || null).map(r => r.e);
      if (found.length === 1) return answerCard(found[0], q, []);
      if (found.length > 1) return `<section class="answer plain">يتكرر الرقم في أكثر من قانون. اختر القانون المقصود.</section>` +
          found.map(e => artCard(e,q,true)).join("");
      return `<section class="answer plain">لا توجد مادة مطابقة ضمن نطاق البحث.</section>`;
    }
    // بحث-أولاً في النصوص (ضمن سياق القانون إن وجد، وإلا شامل)
    let res = searchArticles(q, ctxNow?.lawId || null, 6);
    if (ctxNow && (!res.length || res[0].score < 8)) {
      const wide = searchArticles(q, null, 6);
      if (wide.length && (!res.length || wide[0].score > res[0].score)) res = wide;
    }
    if (!res.length || res[0].score < 8) return `<section class="answer plain">${esc(NOT_FOUND_MSG)}</section>`;
    // الملغاة لا تتقدم كجواب أول إن وُجدت سارية مطابقة
    res = [...res].sort((a, b) => (a.e.a.status === "ملغاة" ? 1 : 0) - (b.e.a.status === "ملغاة" ? 1 : 0));
    const top = res[0].e, others = res.slice(1, 4);
    const keyNow = localStorage.getItem(KEY_LS) || "";
    if (keyNow && canExplain(top)) {
      try {
        const text = await geminiExplain(keyNow, q, res.map(r => r.e).filter(e => e.law.id === top.law.id && canExplain(e)).slice(0, 3));
        const more = others.length ? `<div class="more-arts"><span class="lbl">مواد قريبة من سؤالك:</span>${others.map(o => `<button data-go="${esc(articleHash(o.e))}"><b>المادة ${o.e.a.number} — ${esc(LAW_SHORT[o.e.law.id])}</b> ${statusBadge(o.e.a)}<br>${esc(snippet(o.e, q, 150))}</button>`).join("")}</div>` : "";
        return `<section class="answer">
          <div class="art-title"><button data-go="${esc(articleHash(top))}">المادة ${top.a.number} — ${esc(lawFullName(top.law))}</button></div>
          ${top.a.status && top.a.status !== "سارية" ? `<div class="status-line">${statusBadge(top.a)}${top.a.status === "ملغاة" ? `<span class="repealed-note">لا تُعتمد كحكم سارٍ</span>` : ""}</div>` : ""}
          ${incompleteNote(top.law)}${review(top.a)}
          <div class="quote">«${esc(top.a.text)}»</div>
          <div class="explain-label">الشرح (بمفتاحك) — شرح مساعد مولّد وقد يخطئ، النص أعلاه هو المعتمد</div>
          <div class="explain">${esc(text)}</div>
          <div class="source"><span class="source-badge">${I.book} المصدر: ${esc(sourceLine(top.law))} — ${esc(top.law.gazette || "")}</span></div>
          ${more}
          <div class="row-actions" style="margin-top:14px">
            <button class="pill" data-act="discuss" data-law="${esc(top.law.id)}" data-num="${top.a.number}">ناقش المادة</button>
            <button class="pill" data-act="rulings">أحكام مشابهة</button>
            <button class="pill" data-go="${esc(articleHash(top))}">افتح المادة</button>
          </div></section>`;
      } catch (err) {
        const note = err && err.message === "foreign-article"
          ? "حذفت الشرح الذكي لأنه ذكر مادة غير موجودة في النصوص المسترجعة، وعرضت الشرح المحلي من النص. النص أعلاه هو المعتمد."
          : "تعذّر الاتصال بـGemini بمفتاحك، فعرضت الشرح المحلي من النص. تأكد من المفتاح والاتصال.";
        return answerCard(top, q, others) + `<section class="answer plain">ملاحظة: ${esc(note)}</section>`;
      }
    }
    return answerCard(top, q, others);
  }
}

/* ---------- التوجيه ---------- */
function route() {
  if (!dataReady) return;
  const hash = location.hash || "#/";
  const [path, qs] = hash.slice(1).split("?");
  const parts = path.split("/").filter(Boolean);
  const params = new URLSearchParams(qs || "");
  if (!parts.length) return viewHome();
  if (parts[0] === "search") return viewSearch(params);
  if (parts[0] === "assistant") return viewAssistant(params);
  if (parts[0] === "law" && parts[1]) {
    if (parts[2] === "section") return viewSection(parts[1], +parts[3]);
    if (parts[2] === "article") return viewArticle(parts[1], +parts[3]);
    if (parts[2] === "all") return viewAll(parts[1]);
    return viewLaw(parts[1]);
  }
  viewHome();
}
window.addEventListener("hashchange", () => { if (dataReady) route(); });

/* تحميل البيانات بعد رسم الهيكل الأول حتى لا يحجب data.js (نحو 2MB) الرسم؛
   يعمل من file:// أيضاً لأنه سكربت محلي لا fetch */
function start() {
  const finish = () => { setLaws(window.LAWS); dataReady = true; route(); };
  if (Array.isArray(window.LAWS)) { finish(); return; }
  const load = () => {
    const script = document.createElement("script");
    script.src = "data.js";
    script.onload = finish;
    script.onerror = () => {
      const note = document.getElementById("loading-note");
      if (note) note.textContent = "تعذّر تحميل نصوص القوانين (data.js). تأكد أن ملفات الموقع كاملة في نفس المجلد ثم حدّث الصفحة.";
    };
    document.body.appendChild(script);
  };
  // إتاحة رسم الهيكل أولاً
  requestAnimationFrame(() => requestAnimationFrame(load));
}
start();
