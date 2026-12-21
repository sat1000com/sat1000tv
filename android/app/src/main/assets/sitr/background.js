"use strict";
// Shield: blocks ads/trackers and every hidden request to Google; settings come from the app.
let cfg = { ads: true, google: true, proxyYt: true, inst: "", allow: [] };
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

browser.webRequest.onBeforeRequest.addListener(d => {
  const h = host(d.url);
  if (d.type === "main_frame") { tops[d.tabId] = h; counts[h] = 0; dirty = true; return {}; }
  const top = topHost(d);
  if (cfg.allow.includes(top)) return {};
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
  if (cfg.ads && inSet(h, hosts) && h !== top && !top.endsWith("." + h)) { count(top); return { cancel: true }; }
  return {};
}, { urls: ["http://*/*", "https://*/*", "ws://*/*", "wss://*/*"] }, ["blocking"]);

setInterval(() => {
  if (dirty && port) { dirty = false; port.postMessage({ counts }); }
}, 700);

async function start() {
  const t = await (await fetch(browser.runtime.getURL("hosts.txt"))).text();
  hosts = new Set(t.split("\n"));
  port = browser.runtime.connectNative("sitr");
  port.onMessage.addListener(m => { cfg = Object.assign(cfg, m); port.postMessage({ ready: true, hosts: hosts.size }); });
}
start();
