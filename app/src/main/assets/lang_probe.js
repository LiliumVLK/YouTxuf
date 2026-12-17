(function () {
  try {
    var out = [], seen = {}, n = 0;
    out.push('url ' + location.pathname + location.search.slice(0, 30) + ' · idioma página ' + (document.documentElement.lang || '?') + ' · idioma app ' + (window.__garbiLang || '?'));
    var host = function (e) {
      var a = [];
      for (var p = e; p && p !== document.body && a.length < 2; p = p.parentElement) {
        var t = p.tagName.toLowerCase();
        if (t.indexOf('-') > 0 && !/^(yt-touch|c3-icon|yt-icon|yt-attributed|yt-core|yt-img)/.test(t)) a.push(t + (p.id ? '#' + p.id : ''));
      }
      return a.join(' < ');
    };
    /* estas zonas se recogen aunque la app las tenga escondidas (pinta las suyas encima) */
    var KEEP = 'ytm-slim-video-action-bar-renderer, ytm-slim-owner-renderer, ytm-subscribe-button-renderer, subscribe-button-view-model, like-button-view-model, dislike-button-view-model, segmented-like-dislike-button-view-model, reel-action-bar-view-model, ytm-reel-player-overlay-renderer, bottom-sheet-layout, .bottom-sheet-layout, ytm-menu-popup-renderer, yt-page-header-renderer, ytm-c4-tabbed-header-renderer, yt-flexible-actions-view-model, ytm-slim-video-metadata-section-renderer';
    var vis = function (e) { var r = e.getBoundingClientRect(); return r.width > 4 && r.height > 4 && r.bottom > 0 && r.top < innerHeight; };
    var add = function (kind, e, txt) {
      txt = String(txt || '').replace(/\s+/g, ' ').trim();
      if (!txt || txt.length > 70 || n > 240) return;
      var own = e.closest && e.closest('[id^="garbi"]') ? ' (app)' : '';
      var k = kind + '|' + host(e) + '|' + txt; if (seen[k]) return; seen[k] = 1; n++;
      out.push(kind + own + ' [' + host(e) + '] ' + txt);
    };
    var q = document.querySelectorAll('button, a, [role="button"], [role="menuitem"], [role="tab"], textarea, input, h1, h2, h3, .ytAttributedStringHost, .YtmCommentRendererUnsupportedText');
    for (var i = 0; i < q.length; i++) {
      var e = q[i]; if (!vis(e) && !(e.closest && e.closest(KEEP))) continue;
      var al = e.getAttribute('aria-label'), ph = e.getAttribute('placeholder');
      if (al) add('aria', e, al);
      if (ph) add('hueco', e, ph);
      var t = e.textContent || '';
      if (/^(BUTTON|H1|H2|H3)$/.test(e.tagName) || e.getAttribute('role')) { if (t.length <= 40) add('texto', e, t); }
      else if (e.tagName === 'A') { if (t.length <= 28) add('texto', e, t); }
      else if (!e.firstElementChild && t.length <= 28) add('texto', e, t);
    }
    return out.join('\n');
  } catch (e) { return 'ERROR ' + e + ' · ' + location.href; }
})()
