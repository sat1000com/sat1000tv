// Bundled into engine.js: the request/cosmetic filter engine and its weekly list refresh.
import { FiltersEngine, Request } from "@ghostery/adblocker";
const RAW = "https://raw.githubusercontent.com/";
const LISTS = [
  RAW + "uBlockOrigin/uAssetsCDN/main/thirdparties/easylist.txt",
  RAW + "uBlockOrigin/uAssetsCDN/main/thirdparties/easyprivacy.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/filters.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/filters-2026.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/quick-fixes.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/filters-mobile.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/privacy.txt",
  RAW + "uBlockOrigin/uAssets/master/filters/unbreak.txt",
  RAW + "easylist/listear/master/Liste_AR.txt",
  RAW + "AdguardTeam/FiltersRegistry/master/filters/filter_13_Turkish/filter.txt",
  RAW + "AdguardTeam/FiltersRegistry/master/filters/filter_11_Mobile/filter.txt"];
const OPT = { enableCompression: false, enableHtmlFiltering: false, loadExtendedSelectors: false };
export const build = texts => FiltersEngine.parse(texts.join("\n"), OPT);

function db(mode, f) {
  return new Promise((ok, no) => {
    const o = indexedDB.open("sitr", 1);
    o.onupgradeneeded = () => o.result.createObjectStore("k");
    o.onerror = () => no(o.error);
    o.onsuccess = () => { const t = o.result.transaction("k", mode), r = f(t.objectStore("k")); t.oncomplete = () => { ok(r.result); o.result.close(); }; t.onerror = () => no(t.error); };
  });
}
let engine = null, when = 0;
export async function load() {
  try {
    const s = await db("readonly", k => k.get("engine"));
    if (s) { engine = FiltersEngine.deserialize(s.bin); when = s.when; return when; }
  } catch (e) { /* older format or no storage: use the copy inside the app */ }
  engine = FiltersEngine.deserialize(new Uint8Array(await (await fetch(browser.runtime.getURL("engine.bin"))).arrayBuffer()));
  when = await (await fetch(browser.runtime.getURL("engine.json"))).json();
  return when;
}
export async function refresh() {
  const texts = [];
  for (const u of LISTS) {
    const r = await fetch(u, { cache: "no-store", credentials: "omit" });
    const t = r.ok ? await r.text() : "";
    if (t.length < 5000 || !t.startsWith("!") && !t.startsWith("[")) throw new Error("bad list " + u);
    texts.push(t);
  }
  const e = build(texts); engine = e; when = Date.now();
  await db("readwrite", k => k.put({ bin: e.serialize(), when }, "engine")).catch(() => {});
  return when;
}
const TYPE = { imageset: "image", xmlhttprequest: "xmlhttprequest", main_frame: "main_frame", sub_frame: "sub_frame" };
export function blocks(url, type, source) {
  if (!engine) return false;
  const r = engine.match(Request.fromRawDetails({ url, type: TYPE[type] || type, sourceUrl: source }));
  return r.match;
}
export function css(url, extra) {
  if (!engine) return "";
  const h = new URL(url).hostname;
  const c = engine.getCosmeticsFilters({ url, hostname: h, domain: Request.fromRawDetails({ url }).domain, classes: extra?.classes || [], ids: extra?.ids || [], hrefs: extra?.hrefs || [],
    getInjectionRules: false, getExtendedRules: false, getBaseRules: !extra, getRulesFromHostname: !extra, getRulesFromDOM: !!extra });
  return c.styles;
}
