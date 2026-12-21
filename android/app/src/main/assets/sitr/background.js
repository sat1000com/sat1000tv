"use strict";
// Shield: blocks ads/trackers and every hidden request to Google; settings come from the app.
let cfg = { ads: true, google: true, proxyYt: true, inst: "", allow: [], mine: [] };
let hosts = new Set();
const counts = {};
let dirty = false, port = null;

const GOOGLE = new Set(["google.com","googleapis.com","gstatic.com","google-analytics.com","googletagmanager.com",
  "googletagservices.com","googlesyndication.com","googleadservices.com","doubleclick.net","googleusercontent.com",
  "ggpht.com","youtube.com","youtube-nocookie.com","youtu.be","ytimg.com","googlevideo.com","recaptcha.net",
  "firebaseio.com","app-measurement.com","crashlytics.com","2mdn.net","admob.com","withgoogle.com","gvt1.com","gvt2.com",
  "appspot.com","firebaseapp.com","googleoptimize.com","google.dev","goo.gl"]);
const YT = ["youtube.com", "youtube-nocookie.com", "youtu.be"];
// What a YouTube page needs to play when the person opens it directly.
const YT_NEEDS = ["youtube.com", "ytimg.com", "googlevideo.com", "ggpht.com", "gstatic.com", "fonts.googleapis.com",
  "youtubei.googleapis.com", "jnn-pa.googleapis.com", "yt3.googleusercontent.com", "youtube-nocookie.com"];
const AD_HOSTS = ["doubleclick.net","googlesyndication.com","googleadservices.com","google-analytics.com",
  "googletagmanager.com","googletagservices.com","2mdn.net","app-measurement.com"];

const host = u => { try { return new URL(u).hostname.toLowerCase().replace(/^www\./, ""); } catch (e) { return ""; } };
const under = (h, list) => list.some(d => h === d || h.endsWith("." + d));
function inSet(h, set) {
  while (h.includes(".")) { if (set.has(h)) return true; h = h.slice(h.indexOf(".") + 1); }
  return false;
}
const isGoogle = h => inSet(h, GOOGLE) || /(^|\.)google\.(com?\.)?[a-z]{2,3}$/.test(h);

const tops = {}; // tabId -> host of the page in the tab
function topHost(d) {
  const a = d.frameAncestors;
  if (a && a.length) return host(a[a.length - 1].url);
  return d.documentUrl ? host(d.documentUrl) : (tops[d.tabId] || host(d.originUrl || ""));
}
function count(h) { counts[h] = (counts[h] || 0) + 1; dirty = true; }

// Per site: outside hosts blocked (b) and let through (a). Kept in memory only, for the person's own report.
let report = {}, touched = new Set();
const base = h => { const p = h.split("."); return p.slice(/^(com?|net|org|gov|edu|gen)$/.test(p[p.length - 2]) && p[p.length - 1].length === 2 ? -3 : -2).join("."); };
function note(top, h, kind) {
  if (!top || !h || base(top) === base(h)) return;
  const r = report[top] || (report[top] = { b: {}, a: {} });
  if (!(h in r[kind]) && Object.keys(r[kind]).length >= 80) return;
  r[kind][h] = (r[kind][h] || 0) + 1; touched.add(top);
}

// What the person blocked by hand: a whole host, or one address without its query.
const byMe = (u, h) => cfg.mine.length > 0 && (under(h, cfg.mine) || cfg.mine.includes(u.split(/[?#]/)[0]));

function judge(d) {
  const h = host(d.url);
  if (d.type === "main_frame") {
    // An advert opened by a page in place of, or on top of, what the person asked for.
    const from = host(d.originUrl || "");
    if (cfg.ads && from && base(from) !== base(h) && !cfg.allow.includes(from) && (byMe(d.url, h) || inSet(h, hosts) || Filters.blocks(d.url, "main_frame", d.originUrl))) {
      if (port) port.postMessage({ popup: h, from });
      return { cancel: true };
    }
    tops[d.tabId] = h; counts[h] = 0; dirty = true; return {}; }
  const top = topHost(d);
  if (cfg.allow.includes(top)) return {};
  if (byMe(d.url, h)) { count(top); return { cancel: true }; }
  if (d.type === "sub_frame" && cfg.proxyYt && cfg.inst && under(h, YT)) {
    const m = d.url.match(/\/embed\/([\w-]{11})/);
    if (m) { count(top); return { redirectUrl: cfg.inst + "/embed/" + m[1] + "?local=true" }; }
  }
  if (cfg.google && isGoogle(h)) {
    const direct = under(top, YT) && !cfg.proxyYt && under(h, YT_NEEDS);
    const own = isGoogle(top) && !under(top, YT) && !under(h, AD_HOSTS);
    if (!direct && !own) { count(top); return { cancel: true }; }
    return {};
  }
  if (cfg.ads && ((inSet(h, hosts) && h !== top && !top.endsWith("." + h)) || Filters.blocks(d.url, d.type, d.documentUrl || d.originUrl))) { count(top); return { cancel: true }; }
  return {};
}

// Whole video files or live playlists on the page, so they can be sent to a television. Player fragments are skipped.
const videos = {};
function spot(d) {
  if (!/^https?:/.test(d.url) || /[?&](range|bytestart|sq)=|\/range\/|\.(ts|m4s|jpe?g|png|css|js)(\?|$)/i.test(d.url)) return;
  if (d.type !== "media" && !/\.(mp4|m3u8|webm|mkv|mov)(\?|$)/i.test(d.url)) return;
  const t = topHost(d), l = videos[t] || (videos[t] = []);
  if (l.includes(d.url)) return;
  l.unshift(d.url); if (l.length > 6) l.pop();
  if (port) port.postMessage({ videos });
}

browser.webRequest.onBeforeRequest.addListener(d => {
  const v = judge(d);
  if (d.type === "main_frame") { if (!v.cancel && videos[host(d.url)]) { delete videos[host(d.url)]; port && port.postMessage({ videos }); } }
  else if (!v.cancel) spot(d);
  if (d.type !== "main_frame") note(topHost(d), host(d.url), v.cancel || v.redirectUrl ? "b" : "a");
  return v;
}, { urls: ["http://*/*", "https://*/*", "ws://*/*", "wss://*/*"] }, ["blocking"]);

setInterval(() => {
  if (dirty && port) { dirty = false; port.postMessage({ counts }); }
  if (touched.size && port) {
    const out = {}; touched.forEach(t => { if (report[t]) out[t] = report[t]; });
    touched.clear(); port.postMessage({ report: out });
  }
}, 700);

browser.runtime.onMessage.addListener((m, s) => {
  if (m && m.on) return Promise.resolve(!!cfg.ads && !!s.tab && !cfg.allow.includes(tops[s.tab.id] || host(s.url)));
  if (!m || !m.hide || !s.tab || !cfg.ads) return;
  const top = s.frameId === 0 ? host(s.url) : (tops[s.tab.id] || host(s.tab.url || s.url));
  if (cfg.allow.includes(top)) return;
  const code = Filters.css(s.url, m.extra);
  if (code) return browser.tabs.insertCSS(s.tab.id, { frameId: s.frameId, code, cssOrigin: "user", runAt: "document_start" }).catch(() => {});
});

const WEEK = 7 * 864e5;
let refreshing = false;
async function refreshLists(force) {
  if (refreshing || (!force && Date.now() - listDate < WEEK)) return;
  refreshing = true;
  try { listDate = await Filters.refresh(); port.postMessage({ lists: listDate, fresh: !!force }); }
  catch (e) { if (force) port.postMessage({ lists: listDate, failed: true }); }
  refreshing = false;
}
let listDate = 0;

async function start() {
  try { listDate = await Filters.load(); } catch (e) { console.error(e); }
  const t = await (await fetch(browser.runtime.getURL("hosts.txt"))).text();
  hosts = new Set(t.split("\n"));
  port = browser.runtime.connectNative("sitr");
  port.onMessage.addListener(m => {
    if (m.refresh) { refreshLists(true); return; }
    if (m.clear) { report = {}; touched.clear(); return; }
    cfg = Object.assign(cfg, m); port.postMessage({ ready: true, hosts: hosts.size, lists: listDate });
    setTimeout(refreshLists, 20000); });
}
start();
