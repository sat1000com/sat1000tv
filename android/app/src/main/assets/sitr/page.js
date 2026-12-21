"use strict";
// Hides ad boxes. The background page answers with the rules for this address.
(() => {
  if (!/^https?:$/.test(location.protocol)) return;
  const ask = m => browser.runtime.sendMessage(m).catch(() => null);
  ask({ hide: location.href });
  const seen = new Set(); let timer = 0;
  function scan() {
    timer = 0;
    const classes = [], ids = [], hrefs = [];
    const add = (k, v, to) => { const x = k + v; if (v && v.length < 300 && !seen.has(x) && seen.size < 20000) { seen.add(x); to.push(v); } };
    for (const e of document.querySelectorAll("[class],[id],a[href]")) {
      for (const c of e.classList) add(".", c, classes);
      add("#", e.id, ids);
      if (e.tagName === "A") add("@", e.getAttribute("href"), hrefs);
    }
    if (classes.length || ids.length || hrefs.length) ask({ hide: location.href, extra: { classes, ids, hrefs } });
  }
  const later = () => { if (!timer) timer = setTimeout(scan, 400); };
  new MutationObserver(later).observe(document, { childList: true, subtree: true, attributes: true, attributeFilter: ["class", "id"] });
  document.addEventListener("DOMContentLoaded", scan);
})();

// Facebook hides its adverts under changing names, so posts are recognised by their visible "Sponsored" label.
(() => {
  if (!/(^|\.)facebook\.com$/.test(location.hostname)) return;
  const LABEL = /^(sponsored|مُ?موَّ?ل|إعلان ممو?َّ?ل|sponsorlu|gesponsert|anzeige|sponsorisé|publicidad)$/i;
  const POST = '[role="article"], [aria-posinset], [data-pagelet^="FeedUnit"], [data-tracking-duration-id], article';
  const tidy = s => s.replace(/[\u200b-\u200f\u202a-\u202e\u2060-\u2069\u00ad\ufeff\u{f0000}-\u{ffffd}]/gu, "").split(/[·•\n]/)[0].trim();
  let on = null, timer = 0;
  async function sweep() {
    timer = 0;
    if (on === null) on = await browser.runtime.sendMessage({ on: 1 }).catch(() => false) === true;
    if (!on) return;
    for (const e of document.querySelectorAll("span, a, div")) {
      if (e.childElementCount > 3 || e.dataset.sitr) continue;
      const t = e.textContent; if (!t || t.length > 60) continue;
      if (!LABEL.test(tidy(t))) continue;
      const post = e.closest(POST);
      if (post && post !== document.body) { post.style.setProperty("display", "none", "important"); e.dataset.sitr = "1"; }
    }
  }
  const later = () => { if (!timer) timer = setTimeout(sweep, 350); };
  new MutationObserver(later).observe(document, { childList: true, subtree: true });
})();
