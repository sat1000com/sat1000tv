"use strict";
// Runs inside YouTube pages: removes the ad entries from the player data before the player reads them.
(() => {
  const KEYS = ["adPlacements", "adSlots", "playerAds", "adBreakHeartbeatParams"];
  const clean = o => {
    if (o && typeof o === "object") for (const x of [o, o.playerResponse, Array.isArray(o) ? o[0]?.playerResponse : null])
      if (x && typeof x === "object") for (const k of KEYS) if (k in x) { try { delete x[k]; } catch (e) {} }
    return o;
  };
  const parse = JSON.parse;
  JSON.parse = function (...a) { return clean(parse.apply(this, a)); };
  const json = Response.prototype.json;
  Response.prototype.json = function () { return json.call(this).then(clean); };
  let first;
  try { Object.defineProperty(window, "ytInitialPlayerResponse", { configurable: true, get: () => first, set: v => { first = clean(v); } }); } catch (e) {}
  // If an ad still starts, press its skip button.
  setInterval(() => { if (document.querySelector(".ad-showing")) document.querySelector(".ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern")?.click(); }, 500);
})();
