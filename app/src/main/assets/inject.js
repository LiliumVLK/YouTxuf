/* idioma de la app: los textos están escritos en español y __garbiT() los cambia por el del idioma elegido */
if (!window.__garbiT) { try { window.__garbiT = function (s) { var m = window.__garbiTr; return (m && m[s]) || s; }; } catch (e) {} }
if (!window.__garbiLC) window.__garbiLC = function (s) { return s; };
(function () {
  'use strict';
  if (window.__garbi) return;
  try { Object.defineProperty(window, '__garbi', { value: 1 }); } catch (e) { window.__garbi = 1; }
  var B = window.GarbiBridge;
  if (!B) return;
  var host = location.hostname || '';
  var top = false;
  try { top = window === window.top; } catch (e) {}
  var cfg;
  try { cfg = JSON.parse(B.cfg(location.href, top)); } catch (e) { return; }
  /* idioma de la app: los textos están escritos en español y __garbiT() los cambia por el del idioma elegido */
  try { window.__garbiTr = cfg.tr || null; window.__garbiLang = cfg.lang || 'es'; window.__garbiHl = cfg.hl || 'es'; } catch (e) {}
  try { window.__garbiRole = cfg.role; } catch (e) {}
  /* ---------- TEMA CLARO: los estilos de la app están escritos para el oscuro; con el claro se convierten solos
     (los grises se invierten: fondo casi negro → gris muy claro, tarjetas → blanco, texto claro → oscuro) ---------- */
  var LIGHT = !!cfg.light && cfg.role !== 'player';
  /* YouTube elige su tema (claro u oscuro) preguntando al navegador si el sistema está en oscuro. Aquí se le contesta
     según el tema de la APP, no el del móvil, y se le avisa cuando cambias de tema para que se repinte al momento. */
  var mqls = [];
  try {
    if (top && cfg.role !== 'player' && window.matchMedia && !window.__garbiMM) {
      window.__garbiMM = 1;
      var realMM = window.matchMedia.bind(window);
      window.matchMedia = function (q) {
        var s = String(q), m = /^\s*\(\s*prefers-color-scheme\s*:\s*(dark|light)\s*\)\s*$/i.exec(s);
        if (!m) return realMM(q);
        var dark = m[1].toLowerCase() === 'dark', ls = [];
        var o = {
          media: s, onchange: null,
          get matches() { return dark ? !LIGHT : LIGHT; },
          addListener: function (f) { if (f && ls.indexOf(f) < 0) ls.push(f); },
          removeListener: function (f) { var k = ls.indexOf(f); if (k >= 0) ls.splice(k, 1); },
          addEventListener: function (t, f) { if (t === 'change' && f && ls.indexOf(f) < 0) ls.push(f); },
          removeEventListener: function (t, f) { var k = ls.indexOf(f); if (k >= 0) ls.splice(k, 1); },
          dispatchEvent: function () { return true; }
        };
        o.__fire = function () {
          var ev = { matches: o.matches, media: s, type: 'change', target: o, currentTarget: o };
          ls.slice().forEach(function (f) { try { if (typeof f === 'function') f.call(o, ev); else if (f && f.handleEvent) f.handleEvent(ev); } catch (e) {} });
          if (typeof o.onchange === 'function') { try { o.onchange(ev); } catch (e) {} }
        };
        mqls.push(o);
        return o;
      };
    }
  } catch (e) {}
  var lGrey = function (v, a) {
    if (a < .88) return v < 64 ? v : 255 - v;
    if (v <= 0x12) return 0xF2;
    if (v <= 0x22) return 0xFF;
    if (v < 0x50) return 255 - Math.round(v * .62);
    if (v < 0xB0) return 255 - v;
    return Math.max(0x0F, 255 - v);
  };
  var lColors = function (t) {
    return t.replace(/#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b/g, function (m, h) {
      if (h.length === 3) h = h[0] + h[0] + h[1] + h[1] + h[2] + h[2];
      var r = parseInt(h.slice(0, 2), 16), g = parseInt(h.slice(2, 4), 16), b = parseInt(h.slice(4, 6), 16);
      if (Math.max(r, g, b) - Math.min(r, g, b) > 12) return h.toLowerCase() === '3ea6ff' ? '#065fd4' : m;
      var o = lGrey(Math.round((r + g + b) / 3), 1).toString(16); if (o.length < 2) o = '0' + o;
      return '#' + o + o + o;
    }).replace(/rgba\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*([\d.]+)\s*\)/g, function (m, r, g, b, al) {
      r = +r; g = +g; b = +b;
      if (Math.max(r, g, b) - Math.min(r, g, b) > 12) return m;
      var o = lGrey(Math.round((r + g + b) / 3), +al);
      return 'rgba(' + o + ',' + o + ',' + o + ',' + al + ')';
    });
  };
  /* un bloque de reglas CSS: no se toca lo que va encima de una imagen o de un color (texto blanco sobre un velo
     negro o sobre rojo sigue blanco), ni los Shorts ni el reproductor */
  var KEEP_SEL = /shorts|reel|player|video-wrapper|garbi-sscrub|garbi-cover|garbi-np-vid/i;
  var KEEP_BODY = /background(-color)?\s*:[^;}]*(rgba\(\s*0\s*,\s*0\s*,\s*0\s*,\s*(0?\.[3-9]|1)|linear-gradient|radial-gradient|#f00\b|#ff0000|#c00\b|#e8453c|#f4511e|#3ea6ff|#065fd4|#ff0033|red\b)|text-shadow/i;
  var lCss = function (css) {
    return css.replace(/([^{}]*)\{([^{}]*)\}/g, function (m, sel, body) {
      if (KEEP_SEL.test(sel) || KEEP_BODY.test(body)) return m;
      return sel + '{' + lColors(body) + '}';
    });
  };
  /** Para estilos puestos a mano en un elemento («color:#f1f1f1;…»). */
  window.__garbiLC = function (s) { return LIGHT && s ? (KEEP_BODY.test(s) ? s : lColors(s)) : s; };
  var lSeen = new WeakMap(), lOrig = new WeakMap(), lOurs = [];
  /* lo que el conversor deja sin tocar por llevar degradado: la página «Tú», en claro */
  var lExtra = document.createElement('style'); lExtra.id = 'garbilx';
  lExtra.textContent = 'html.garbi-light #garbi-yp{background:#f2f2f2!important;color:#0f0f0f!important}';
  lSeen.set(lExtra, lExtra.textContent);
  var lPut = function () { try { if (!lExtra.isConnected && document.head) document.head.appendChild(lExtra); } catch (e) {} };
  var lSweep = function () {
    try {
      document.documentElement.classList.toggle('garbi-light', LIGHT);
      lPut();
      var ss = document.querySelectorAll('style');
      for (var i = 0; i < ss.length; i++) {
        var st = ss[i], t = st.textContent;
        if (!t || lSeen.get(st) === t) continue;
        if ((st.id || '').indexOf('garbi') !== 0 && t.indexOf('garbi') < 0) { lSeen.set(st, t); continue; }   // estilos de YouTube: ni tocarlos
        lOrig.set(st, t);                                   // tal como lo escribió la app (tema oscuro)
        if (lOurs.indexOf(st) < 0) lOurs.push(st);
        var n = LIGHT ? lCss(t) : t;
        if (n !== t) st.textContent = n;
        lSeen.set(st, n);
      }
    } catch (e) {}
  };
  /** Cambio de tema en caliente (sin recargar): se repintan los estilos de la app y se avisa a YouTube. */
  window.__garbiSetLight = function (v) {
    v = !!v && cfg.role !== 'player';
    if (v === LIGHT) return;
    LIGHT = v;
    try {
      lOurs = lOurs.filter(function (st) { return st.isConnected; });
      lOurs.forEach(function (st) { var o = lOrig.get(st); if (o == null) return; var n = LIGHT ? lCss(o) : o; st.textContent = n; lSeen.set(st, n); });
    } catch (e) {}
    lSweep();
    mqls.forEach(function (o) { try { o.__fire(); } catch (e) {} });
  };
  lSweep();
  setInterval(lSweep, 250);
  try { new MutationObserver(lSweep).observe(document.documentElement, { childList: true, subtree: true }); } catch (e) {}
  if (!cfg.on) return;

  /* ---------- 1. Ocultación cosmética (CSS) ---------- */
  var css = '';
  try { css = B.css(host); } catch (e) {}
  if (cfg.extraCss) css += cfg.extraCss;
  var st = document.createElement('style');
  st.setAttribute('data-g', '1');
  st.textContent = css;
  function putStyle() {
    var parent = document.head || document.documentElement;
    if (!parent) return false;
    if (!st.isConnected) { try { parent.appendChild(st); } catch (e) { return false; } }
    return true;
  }
  if (!putStyle()) {
    var mo0 = new MutationObserver(function () { if (putStyle()) mo0.disconnect(); });
    mo0.observe(document, { childList: true, subtree: true });
  }
  document.addEventListener('DOMContentLoaded', putStyle);

  /* ---------- 2. Ventanas emergentes / popunders ---------- */
  var realOpen = window.open;
  function fakeWin() {
    var noop = function () {};
    return { closed: false, close: noop, focus: noop, blur: noop, postMessage: noop, opener: null,
      location: { href: '', replace: noop, assign: noop }, document: { write: noop, writeln: noop, open: noop, close: noop } };
  }
  var ua = navigator.userActivation;
  window.open = function (u) {
    var active = ua ? ua.isActive : true;
    if (!active) { try { B.popup(String(u || ''), false); } catch (e) {} return fakeWin(); }
    return realOpen.apply(this, arguments);
  };
  try { window.open.toString = function () { return 'function open() { [native code] }'; }; } catch (e) {}

  // Marca los enlaces que el usuario toca de verdad, para distinguirlos de popunders
  document.addEventListener('click', function (e) {
    if (!e.isTrusted) return;
    var t = e.target, a = t && t.closest ? t.closest('a[href]') : null;
    if (a) { try { B.expect(a.href); } catch (x) {} }
  }, true);

  /* ---------- 3. Anti-antiadblock (stubs) ---------- */
  function def(name, val) {
    try { if (!(name in window)) Object.defineProperty(window, name, { configurable: true, get: function () { return val; }, set: function () {} }); } catch (e) {}
  }
  def('canRunAds', true);
  def('canShowAds', true);
  def('isAdBlockActive', false);
  try {
    if (!window.adsbygoogle) { var ag = []; ag.loaded = true; ag.push = function () { return 1; }; window.adsbygoogle = ag; }
  } catch (e) {}
  try {
    if (!window.googletag && typeof Proxy === 'function') {
      var cmd = { push: function () { for (var i = 0; i < arguments.length; i++) { try { arguments[i](); } catch (e) {} } return 1; } };
      var chain = new Proxy(function () {}, {
        get: function (t, p) {
          if (p === 'then' || p === Symbol.toPrimitive) return undefined;
          if (p === 'length') return 0;
          return function () { return chain; };
        },
        apply: function () { return chain; }
      });
      window.googletag = new Proxy({ cmd: cmd, apiReady: true, pubadsReady: true }, {
        get: function (t, p) { if (p in t) return t[p]; if (p === 'then') return undefined; return function () { return chain; }; },
        set: function (t, p, v) { if (p !== 'cmd') t[p] = v; return true; }
      });
    }
  } catch (e) {}
  (function () {
    function Fake() {}
    Fake.prototype = {
      check: function () { return false; }, emitEvent: function () { return this; }, clearEvent: function () {},
      setOption: function () { return this; }, setOptions: function () { return this; },
      on: function (det, fn) { if (!det && typeof fn === 'function') setTimeout(fn, 1); return this; },
      onDetected: function () { return this; },
      onNotDetected: function (fn) { if (typeof fn === 'function') setTimeout(fn, 1); return this; }
    };
    var inst = new Fake();
    def('FuckAdBlock', Fake); def('BlockAdBlock', Fake); def('SniffAdBlock', Fake);
    def('fuckAdBlock', inst); def('blockAdBlock', inst); def('sniffAdBlock', inst);
  })();

  /* ---------- 4. YouTube: quitar anuncios del reproductor ---------- */
  if (cfg.yt) {
    var KEYS = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams', 'adBreakParams'];
    var prune = function (o) {
      if (!o || typeof o !== 'object') return o;
      try {
        for (var i = 0; i < KEYS.length; i++) if (KEYS[i] in o) delete o[KEYS[i]];
        /* Shorts: los anuncios metidos en la secuencia de Shorts se quitan de la lista (nunca llegan a salir) */
        if (Array.isArray(o.entries) && o.entries.length) {
          var ne = o.entries.filter(function (en) {
            if (!en || typeof en !== 'object') return true;
            if (en.adSlotRenderer) return false;
            var rw = en.command && en.command.reelWatchEndpoint;
            if (rw && (rw.adClientParams || (rw.unserializedPrefetchData && rw.unserializedPrefetchData.adSlots))) return false;
            try { var js = JSON.stringify(en); if (js.indexOf('"isAd":true') >= 0 || js.indexOf('adClientParams') >= 0 || js.indexOf('"adSlotRenderer"') >= 0) return false; } catch (e2) {}
            return true;
          });
          if (ne.length && ne.length !== o.entries.length) o.entries = ne;
        }
        if (o.playerResponse) prune(o.playerResponse);
        if (o.response && typeof o.response === 'object') prune(o.response);
        if (Array.isArray(o)) for (var j = 0; j < o.length; j++) prune(o[j]);
      } catch (e) {}
      return o;
    };
    var isMusic = location.hostname === 'music.youtube.com';
    window.__garbiMvt = window.__garbiMvt || {};
    var mvtWalk = function (o, d) {
      if (!o || typeof o !== 'object' || d > 40) return;
      try {
        var vd = o.videoDetails;
        if (vd && vd.videoId && vd.musicVideoType) window.__garbiMvt[vd.videoId] = vd.musicVideoType;
        if (o.videoId && o.watchEndpointMusicSupportedConfigs) {
          var c = o.watchEndpointMusicSupportedConfigs.watchEndpointMusicConfig;
          if (c && c.musicVideoType && !window.__garbiMvt[o.videoId]) window.__garbiMvt[o.videoId] = c.musicVideoType;
        }
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) mvtWalk(o[i], d + 1); }
        else for (var k in o) if (o.hasOwnProperty(k) && o[k] && typeof o[k] === 'object') mvtWalk(o[k], d + 1);
      } catch (e) {}
    };
    /* Publicaciones con varias fotos: la página solo carga las que se ven en el carrusel; aquí se apuntan todas las
       direcciones según llegan los datos de YouTube (las usa el visor de imágenes). */
    var PI = window.__garbiPostImgs = window.__garbiPostImgs || [];
    var postScan = function (o, d) {
      if (!o || typeof o !== 'object' || d > 45) return;
      try {
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) postScan(o[i], d + 1); return; }
        for (var k in o) {
          if (!o.hasOwnProperty(k) || !o[k] || typeof o[k] !== 'object') continue;
          if (/multiimage/i.test(k)) {
            var m = o[k], arr = m.images;
            if (!Array.isArray(arr)) for (var q in m) if (Array.isArray(m[q])) { arr = m[q]; break; }
            var urls = [];
            (arr || []).forEach(function (it) {
              var best = '', bw = -1;
              (function f(x, dd) {
                if (!x || typeof x !== 'object' || dd > 12) return;
                if (Array.isArray(x.thumbnails)) x.thumbnails.forEach(function (th) { if (th && th.url && (th.width || 0) >= bw) { bw = th.width || 0; best = th.url; } });
                else if (Array.isArray(x.sources)) x.sources.forEach(function (th) { if (th && th.url && (th.width || 0) >= bw) { bw = th.width || 0; best = th.url; } });
                for (var z in x) if (x.hasOwnProperty(z) && x[z] && typeof x[z] === 'object') f(x[z], dd + 1);
              })(it, 0);
              if (best) urls.push(best.indexOf('//') === 0 ? 'https:' + best : best);
            });
            if (urls.length > 1) { PI.push(urls); if (PI.length > 300) PI.splice(0, PI.length - 300); }
            continue;
          }
          postScan(o[k], d + 1);
        }
      } catch (e) {}
    };
    /* Shorts de un canal: cada Short de la página de un canal trae en sus datos «de qué fila viene» (sequenceParams).
       La app lo perdía al abrir el Short en su capa, y por eso al deslizar salían Shorts cualesquiera. Aquí se apunta
       (navegación) y se devuelve a YouTube al pedir los siguientes (capa del Short). */
    var RS = window.__garbiReelSeq = window.__garbiReelSeq || {};
    var RSTAT = { con: 0, sin: 0, claves: {} };
    var reelScan = function (o, d) {
      if (!o || typeof o !== 'object' || d > 45) return;
      try {
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) reelScan(o[i], d + 1); return; }
        var rw = o.reelWatchEndpoint;
        if (rw && typeof rw.videoId === 'string') {
          RSTAT.claves[rw.videoId] = Object.keys(rw).join(',');
          if (typeof rw.sequenceParams === 'string') { RSTAT.con++; RS[rw.videoId] = { sp: rw.sequenceParams, p: typeof rw.params === 'string' ? rw.params : '', ep: rw }; } else RSTAT.sin++;
        }
        for (var k in o) if (o.hasOwnProperty(k) && o[k] && typeof o[k] === 'object') reelScan(o[k], d + 1);
      } catch (e) {}
    };
    if (cfg.role === 'browse' && top) {
      var noteAt = 0;
      var noteShort = function (e) {
        try {
          var a = e.target && e.target.closest ? e.target.closest('a[href*="/shorts/"]') : null; if (!a) return;
          var m = (a.getAttribute('href') || '').match(/\/shorts\/([\w-]{11})/); if (!m) return;
          var onChannel = /^\/(@|channel\/|c\/|user\/)/.test(location.pathname), r = RS[m[1]];
          B.noteShortSeq(m[1], onChannel && r ? r.sp : '', onChannel && r ? r.p : '');
          if (!onChannel) { try { B.noteShortNext(m[1], ''); } catch (x) {} }
          if (onChannel && Date.now() - noteAt > 800) {
            noteAt = Date.now();
            var ch = [], x = a; for (var n = 0; x && n < 6; n++, x = x.parentElement) ch.push(x.tagName.toLowerCase() + (typeof x.className === 'string' && x.className.trim() ? '.' + x.className.trim().split(/\s+/)[0] : ''));
            var ids = [].map.call(document.querySelectorAll('a[href*="/shorts/"]'), function (q) { var mm = (q.getAttribute('href') || '').match(/\/shorts\/([\w-]{11})/); return mm ? mm[1] : ''; }).filter(function (v, i2, arr) { return v && arr.indexOf(v) === i2; });
            /* los Shorts que van detrás en la página del canal, con sus datos: son los que saldrán al deslizar */
            var nx = [];
            ids.slice(ids.indexOf(m[1]) + 1, ids.indexOf(m[1]) + 41).forEach(function (id) {
              var ep = RS[id] && RS[id].ep; if (!ep) return;
              var o = {}; ['videoId', 'playerParams', 'thumbnail', 'overlay', 'params', 'loggingContext', 'ustreamerConfig'].forEach(function (k) { if (ep[k] !== undefined) o[k] = ep[k]; });
              nx.push(o);
            });
            try { B.noteShortNext(m[1], JSON.stringify(nx)); } catch (x) {}
            B.noteShortDiag(m[1], 'NAVEGACIÓN · ' + location.pathname + ' · Short ' + m[1] + ' (el ' + (ids.indexOf(m[1]) + 1) + 'º de ' + ids.length + ' en la página)'
              + '\nmarca de fila apuntada: ' + (r ? 'sí (' + r.sp.length + ' letras: ' + r.sp.slice(0, 40) + '… · params «' + r.p + '»)' : 'NO')
              + '\nShorts vistos en los datos: ' + RSTAT.con + ' con marca, ' + RSTAT.sin + ' sin ella · claves del tocado: ' + (RSTAT.claves[m[1]] || 'no está en los datos')
              + '\nenlace: ' + ch.join(' < ')
              + '\nlos 6 siguientes en la página: ' + ids.slice(ids.indexOf(m[1]) + 1, ids.indexOf(m[1]) + 7).join(' '));
          }
        } catch (x) {}
      };
      window.addEventListener('pointerdown', noteShort, true);
      window.addEventListener('touchstart', noteShort, { capture: true, passive: true });
    }
    if (cfg.role === 'watch' && top) (function () {
      var sidNow = function () { var m = location.pathname.match(/^\/shorts\/([\w-]{11})/); return m ? m[1] : ''; };
      var cache = {}, used = {}, LOG = [], t0 = Date.now(), sid0 = sidNow();
      var log = function (s) { LOG.push((Date.now() - t0) + ' ms · ' + s); if (LOG.length > 80) LOG.shift(); };
      var seq = function (sid) {
        if (!sid) return null;
        if (!cache[sid]) { var c = { sq: '', p: '', next: [], i: 0, ids: {} }; try { c.sq = B.shortSeqFor(sid) || ''; c.p = B.shortSeqParams(sid) || ''; var ns = B.shortNextFor(sid) || ''; if (ns) { c.next = jp(ns) || []; c.next.forEach(function (n) { c.ids[n.videoId] = 1; }); } } catch (e) {} cache[sid] = c; }
        return cache[sid];
      };
      var skel = function (o, d) {
        if (!o || typeof o !== 'object') return typeof o === 'string' ? '"' + o.slice(0, 16) + '"' : String(o);
        if (d > 5) return '…';
        if (Array.isArray(o)) return '[' + o.length + (o.length ? ': ' + skel(o[0], d + 1) : '') + ']';
        var ks = Object.keys(o);
        return '{' + ks.slice(0, 12).map(function (k) { return k + (/tracking|thumbnail|logging|context$/i.test(k) ? '' : ':' + skel(o[k], d + 1)); }).join(',') + (ks.length > 12 ? ',…' : '') + '}';
      };
      log('página cargada en ' + location.pathname);
      /* en los datos con los que arranca la página */
      window.__garbiReelFix = function (o, d) {
        if (!o || typeof o !== 'object' || (d || 0) > 45) return;
        try {
          if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) window.__garbiReelFix(o[i], (d || 0) + 1); return; }
          var rw = o.reelWatchEndpoint, sid = sidNow(), c = seq(sid);
          if (rw && typeof rw.videoId === 'string') {
            if (LOG.length < 60) log('en datos: reelWatchEndpoint de ' + rw.videoId + (rw.videoId === sid ? ' (EL ABIERTO)' : '') + ' · claves ' + Object.keys(rw).join(',') + ' · marca ' + (typeof rw.sequenceParams === 'string' ? rw.sequenceParams.slice(0, 24) + '…' : 'NO'));
            if (c && c.sq && rw.videoId === sid) { rw.sequenceParams = c.sq; if (c.p) rw.params = c.p; log('   → cambiada por la del canal'); }
            /* los Shorts «siguientes» que manda YouTube (al azar) se cambian, uno a uno y en orden, por los del canal */
            else if (c && c.next.length && rw.videoId !== sid && !c.ids[rw.videoId]) {
              /* el mismo Short al azar se cambia siempre por el mismo del canal, aunque los datos lleguen por dos caminos */
              c.map = c.map || {};
              var old = rw.videoId, ix = c.map[old];
              if (ix === undefined) { if (c.i >= c.next.length) ix = -1; else ix = c.map[old] = c.i++; }
              if (ix >= 0) {
                var nn = c.next[ix];
                for (var kk in nn) rw[kk] = nn[kk];
                /* la dirección a la que salta al deslizar va aparte: también se cambia (era lo que mandaba) */
                var fixUrl = function (x, dd) {
                  if (!x || typeof x !== 'object' || dd > 6) return;
                  for (var q in x) { if (!x.hasOwnProperty(q)) continue; if (typeof x[q] === 'string') { if (x[q].indexOf(old) >= 0 && q !== 'softRefreshContinuation') x[q] = x[q].split(old).join(nn.videoId); } else if (q !== 'reelWatchEndpoint') fixUrl(x[q], dd + 1); }
                };
                fixUrl(o, 0);
                log('   → ' + old + ' cambiado por el del canal ' + nn.videoId + ' (' + (ix + 1) + '/' + c.next.length + ') · vía ' + (window.__garbiReelSrc || '?') + ' · dirección ahora ' + ((o.commandMetadata && o.commandMetadata.webCommandMetadata && o.commandMetadata.webCommandMetadata.url) || '-'));
              }
            }
          }
          for (var k in o) if (o.hasOwnProperty(k) && o[k] && typeof o[k] === 'object') window.__garbiReelFix(o[k], (d || 0) + 1);
        } catch (e) {}
      };
      window.__garbiReelResp = function (url, o) { try { log('RESPUESTA ' + url.replace(/^https?:\/\/[^/]+/, '').split('?')[0] + ' → ' + skel(o, 0).slice(0, 700)); } catch (e) {} };
      /* y en la primera petición de «los Shorts siguientes» */
      var rf = window.fetch;
      var fix = function (body, url) {
        try {
          var j = jp(body), sid = sidNow(), c = seq(sid);
          log('PETICIÓN ' + url.replace(/^https?:\/\/[^/]+/, '').split('?')[0] + ' · claves ' + Object.keys(j || {}).join(',') + (j && j.sequenceParams ? ' · marca ' + String(j.sequenceParams).slice(0, 24) + '…' : '') + (j && j.videoId ? ' · vídeo ' + j.videoId : '') + (j && j.playerRequest ? ' · playerRequest.videoId ' + (j.playerRequest.videoId || '') : '') + (j && j.params ? ' · params ' + String(j.params).slice(0, 20) : ''));
          if (!j || !c || !c.sq || used[sid] || url.indexOf('reel/reel_watch_sequence') < 0 || typeof j.sequenceParams !== 'string') return null;
          j.sequenceParams = c.sq; used[sid] = 1;
          log('   → marca cambiada por la del canal');
          return JSON.stringify(j);
        } catch (e) { return null; }
      };
      window.fetch = function (input, init) {
        try {
          var url = typeof input === 'string' ? input : (input && input.url) || '';
          if (url.indexOf('/youtubei/') >= 0) {
            if (init && typeof init.body === 'string') { var nb = fix(init.body, url); if (nb) { var i2 = {}; for (var k in init) i2[k] = init[k]; i2.body = nb; return rf.call(this, input, i2); } }
            else if (input && typeof input.clone === 'function' && url.indexOf('/reel/') >= 0) {
              var self = this;
              return input.clone().text().then(function (b) { var nb2 = fix(b, url); return nb2 ? rf.call(self, new Request(input, { body: nb2 }), init) : rf.call(self, input, init); }, function () { return rf.call(self, input, init); });
            } else log('PETICIÓN ' + url.replace(/^https?:\/\/[^/]+/, '').split('?')[0] + ' (cuerpo no legible: ' + (init && init.body ? typeof init.body : 'Request') + ')');
          }
        } catch (e) {}
        return rf.apply(this, arguments);
      };
      try { window.fetch.toString = function () { return 'function fetch() { [native code] }'; }; } catch (e) {}
      try {
        var xo = XMLHttpRequest.prototype.open;
        XMLHttpRequest.prototype.open = function (mth, u) { try { if (String(u).indexOf('/youtubei/') >= 0) log('PETICIÓN (XHR) ' + String(u).replace(/^https?:\/\/[^/]+/, '').split('?')[0]); } catch (e) {} return xo.apply(this, arguments); };
      } catch (e) {}
      /* prueba: 7 s después de abrir un Short tocado en un canal se copia todo lo apuntado (una sola vez) */
      var lastSid = '', pathLog = '';
      setInterval(function () {
        var sid = sidNow();
        if (location.pathname !== pathLog) { pathLog = location.pathname; log('ahora en ' + pathLog); }
        if (!sid || sid === lastSid) return;
        var first = !lastSid; lastSid = sid;
        var dg = ''; try { dg = B.shortDiagFor(sid) || ''; } catch (e) {}
        if (!dg) return;
        setTimeout(function () {
          try {
            var c = seq(sid) || {};
            B.structDump('q', dg + '\n\nCAPA DEL SHORT · abierto ' + sid + (sid === sid0 ? ' con carga nueva de la página' : ' SIN recargar la página (empezó en ' + (sid0 || 'otra página') + ')') + ' · marca del canal recibida: ' + (c.sq ? 'sí' : 'NO') + ' · siguientes del canal recibidos: ' + ((c.next || []).length) + ' (usados ' + (c.i || 0) + ') · Short a la vista ahora: ' + sidNow() + ' · ahora en ' + location.pathname + '\n' + LOG.join('\n'));
          } catch (e) {}
        }, 7000);
      }, 400);
    })();
    var jp = JSON.parse;
    JSON.parse = function (str) {
      var r = prune(jp.apply(this, arguments));
      if (cfg.role === 'browse' && typeof str === 'string' && str.length > 200 && str.indexOf('sequenceParams') >= 0) reelScan(r, 0);
      if (window.__garbiReelFix && typeof str === 'string' && str.length > 200 && str.indexOf('reelWatchEndpoint') >= 0) { window.__garbiReelSrc = 'JSON.parse (' + str.length + ' letras)'; window.__garbiReelFix(r, 0); }
      if (typeof str === 'string' && str.length > 200 && /ultiImage/.test(str)) postScan(r, 0);
      if (typeof str === 'string' && str.length > 200 && window.__garbiCScan && str.indexOf('pdateCommentParams') >= 0) try { window.__garbiCScan(r); } catch (e) {}
      if (isMusic && typeof str === 'string' && str.indexOf('musicVideoType') >= 0) mvtWalk(r, 0);
      return r;
    };
    try { JSON.parse.toString = function () { return 'function parse() { [native code] }'; }; } catch (e) {}
    var rj = Response.prototype.json;
    Response.prototype.json = function () {
      var ru = this.url || '';
      return rj.apply(this, arguments).then(function (o) { prune(o); if (isMusic) mvtWalk(o, 0); if (cfg.role === 'browse') { postScan(o, 0); reelScan(o, 0); } if (window.__garbiReelFix) { window.__garbiReelSrc = 'respuesta ' + ru.replace(/^https?:\/\/[^/]+/, '').split('?')[0]; window.__garbiReelFix(o, 0); } if (window.__garbiReelResp && ru.indexOf('/reel/') >= 0) window.__garbiReelResp(ru, o); if (window.__garbiCScan && /\/youtubei\/v1\/(next|browse)/.test(ru)) try { window.__garbiCScan(o); } catch (e) {} return o; });
    };
    var rt = Response.prototype.text;
    Response.prototype.text = function () {
      return rt.apply(this, arguments).then(function (t) {
        if (t && t.indexOf('"adPlacements"') < 0 && t.indexOf('"playerAds"') < 0 && t.indexOf('"adSlots"') < 0 && t.indexOf('adClientParams') < 0 && t.indexOf('"adSlotRenderer"') < 0) return t;
        try { return JSON.stringify(prune(jp(t))); } catch (e) { return t; }
      });
    };
    try {
      var now = Date.now(), vol = JSON.stringify({ data: JSON.stringify({ volume: 100, muted: false }), expiration: now + 2592000000, creation: now });
      localStorage.setItem('yt-player-volume', vol);
      sessionStorage.setItem('yt-player-volume', JSON.stringify({ data: JSON.stringify({ volume: 100, muted: false }), creation: now }));
    } catch (e) {}
    if (cfg.role === 'watch' && top && window.__garbiReelFix) ['ytInitialReelWatchSequenceResponse', 'ytInitialReelItemWatchResponse'].forEach(function (n) {
      var v;
      try {
        if (window[n]) { v = window[n]; window.__garbiReelSrc = n + ' (ya puesto)'; window.__garbiReelFix(v, 0); }
        Object.defineProperty(window, n, { configurable: true, get: function () { return v; }, set: function (x) { v = x; if (v && typeof v === 'object') { window.__garbiReelSrc = n; window.__garbiReelFix(v, 0); } } });
      } catch (e) {}
    });
    ['ytInitialPlayerResponse', 'ytInitialData'].forEach(function (n) {
      var v;
      try {
        Object.defineProperty(window, n, { configurable: true, get: function () { return v; }, set: function (x) { v = prune(x); if (n === 'ytInitialData' && v && typeof v === 'object') { postScan(v, 0); if (cfg.role === 'browse') reelScan(v, 0); if (window.__garbiReelFix) { window.__garbiReelSrc = n; window.__garbiReelFix(v, 0); } } } });
      } catch (e) {}
    });
    var skip = function () {
      var p = document.querySelector('.ad-showing, .ad-interrupting');
      if (p) {
        var v = p.querySelector('video');
        if (v) {
          v.muted = true;
          try { if (isFinite(v.duration) && v.duration > 0) v.currentTime = v.duration; } catch (e) {}
          try { v.playbackRate = 16; } catch (e) {}
        }
      }
      var btns = document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, .ytp-ad-skip-button-slot button, .ytp-ad-overlay-close-button, button[class*="skip-ad"]');
      for (var i = 0; i < btns.length; i++) { try { btns[i].click(); } catch (e) {} }
    };
    setInterval(skip, 300);
  }

  /* ---------- 4a. Sin microcorte al bloquear el móvil ----------
     El motor del navegador, 10 segundos después de que la página deje de verse (pantalla bloqueada, app en segundo plano),
     desconecta la pista de imagen del vídeo para ahorrar, y ese cambio produce un pequeño corte en el sonido.
     No lo hace si la imagen «se está usando»: basta con dibujar el vídeo cada 2 s en un lienzo de 2×2 que nadie ve. */
  if (cfg.yt) (function () {
    var cv = null, cx = null;
    setInterval(function () {
      try {
        var vs = document.getElementsByTagName('video');
        for (var i = 0; i < vs.length; i++) {
          var v = vs[i];
          if (v.paused || v.ended || v.readyState < 2 || !v.videoWidth) continue;
          if (!cv) { cv = document.createElement('canvas'); cv.width = 2; cv.height = 2; cx = cv.getContext('2d'); }
          if (cx) cx.drawImage(v, 0, 0, 2, 2);
        }
      } catch (e) {}
    }, 2000);
  })();

  /* ---------- 4b. Reproductor: segundo plano, miniventana y control ---------- */
  if (cfg.yt && top) {
    try {
      [Document.prototype, document].forEach(function (o) {
        try { Object.defineProperty(o, 'hidden', { configurable: true, get: function () { return false; } }); } catch (x) {}
        try { Object.defineProperty(o, 'visibilityState', { configurable: true, get: function () { return 'visible'; } }); } catch (x) {}
        try { Object.defineProperty(o, 'hasFocus', { configurable: true, writable: true, value: function () { return true; } }); } catch (x) {}
      });
      Object.defineProperty(document, 'hidden', { configurable: true, get: function () { return false; } });
      Object.defineProperty(document, 'visibilityState', { configurable: true, get: function () { return 'visible'; } });
      Object.defineProperty(document, 'webkitHidden', { configurable: true, get: function () { return false; } });
      Object.defineProperty(document, 'webkitVisibilityState', { configurable: true, get: function () { return 'visible'; } });
      var stopVis = function (e) { e.stopImmediatePropagation(); };
      document.addEventListener('visibilitychange', stopVis, true);
      document.addEventListener('webkitvisibilitychange', stopVis, true);
      window.addEventListener('visibilitychange', stopVis, true);
      window.addEventListener('blur', function (e) { if (e.target === window) e.stopImmediatePropagation(); }, true);
      ['pagehide', 'freeze'].forEach(function (t) { window.addEventListener(t, stopVis, true); document.addEventListener(t, stopVis, true); });
    } catch (e) {}
    var setCls = function (c, on) {
      var de = document.documentElement;
      if (de) de.classList.toggle(c, !!on);
      else setTimeout(function () { setCls(c, on); }, 20);
    };
    var userPaused = false, holdUntil = 0;
    var vid = function () {
      var vs = document.querySelectorAll('video');
      for (var i = 0; i < vs.length; i++) if (vs[i].currentSrc && !vs[i].paused) return vs[i];
      for (var j = 0; j < vs.length; j++) if (vs[j].currentSrc) return vs[j];
      return vs[0] || null;
    };
    var nextId = function (cur) {
      var as = document.querySelectorAll('a[href*="/watch?v="]');
      for (var i = 0; i < as.length; i++) {
        var a = as[i];
        if (a.offsetParent === null || (a.closest && a.closest('#player-container-id,.player-container'))) continue;
        try { var v = new URL(a.href).searchParams.get('v'); if (v && v !== cur) return v; } catch (e) {}
      }
      return '';
    };
    window.__garbiCtl = {
      play: function () { userPaused = false; holdUntil = 0; var v = vid(); if (v) { var p = v.play(); if (p && p.catch) p.catch(function () {}); } },
      pause: function () { userPaused = true; var v = vid(); if (v) v.pause(); },
      toggle: function () { var v = vid(); if (!v) return; if (v.paused) this.play(); else this.pause(); },
      pauseAll: function () { userPaused = true; var vs = document.querySelectorAll('video'); for (var i = 0; i < vs.length; i++) { vs[i].pause(); vs[i].muted = true; } },
      hold: function (ms) { holdUntil = Date.now() + ms; this.pauseAll(); },
      /* Página de vídeo con el reproductor de Garbi encima: el de YouTube queda quieto y en silencio */
      watch: function (on) { setCls('garbi-watch', on); if (on) this.hold(1e12); else { holdUntil = 0; var vs = document.querySelectorAll('video'); for (var i = 0; i < vs.length; i++) vs[i].muted = false; } },
      go: function (id) {
        var as = document.querySelectorAll('a[href*="/watch?v=' + id + '"]');
        for (var i = 0; i < as.length; i++) if (as[i].offsetParent !== null) { as[i].click(); return true; }
        location.href = '/watch?v=' + id; return false;
      },
      seekPlay: function (t) { holdUntil = 0; var v = vid(); if (v) { try { v.currentTime = t; } catch (e) {} v.muted = false; this.play(); } }
    };
    if (cfg.hold && location.pathname.indexOf('/watch') === 0) window.__garbiCtl.watch(true);
    if (location.hostname === 'music.youtube.com') { try { musicCover(); } catch (e) {} try { musicUnblock(); } catch (e) {} }
    else if (cfg.role === 'browse' || cfg.role === 'watch') {
      /* La página de navegación no cambia nunca a la de un vídeo: el vídeo se abre en su capa y la página se queda
         exactamente donde estaba. Desde la página del vídeo, lo que no es un vídeo va a la navegación. */
      var route = function (e) {
        if (!e.isTrusted || e.defaultPrevented && e.type === 'click') return;
        var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
        if (!a) return;
        var u;
        try { u = new URL(a.getAttribute('href'), location.href); } catch (x) { return; }
        if (!/(^|\.)youtube\.com$/.test(u.hostname) || u.hostname === 'music.youtube.com') return;
        var isWatch = u.pathname === '/watch' && !!u.searchParams.get('v');
        var isShort = /^\/shorts\/[\w-]+/.test(u.pathname);
        var onShorts = location.pathname.indexOf('/shorts/') === 0;
        if (isShort) {
          if (cfg.role === 'watch' && onShorts) return;          // dentro de los Shorts, YouTube se encarga
          e.preventDefault(); e.stopImmediatePropagation();
          try { B.openShorts(u.href); } catch (x) {}
          return;
        }
        if (cfg.role === 'browse' && isWatch) {
          e.preventDefault(); e.stopImmediatePropagation();
          try { B.openWatch(u.href); } catch (x) {}
        } else if (cfg.role === 'watch' && !isWatch && !/^\/(redirect|attribution_link)/.test(u.pathname)
                   && u.href.split('#')[0] !== location.href.split('#')[0]) {
          e.preventDefault(); e.stopImmediatePropagation();
          try { B.openBrowse(u.href); } catch (x) {}
        }
      };
      window.addEventListener('click', route, true);
      /* Publicaciones con imagen (las de Inicio, la pestaña de comunidad, la página de la publicación): tocar una imagen
         la abre a pantalla completa sobre negro, con «1 / 4» arriba y una X; se desliza de lado entre las fotos.
         (YouTube en el móvil solo deja deslizar el carrusel pequeño.) */
      if (cfg.role === 'browse' && top) (function () {
        var NS = 'http://www.w3.org/2000/svg', OV = null, prevClose = null;
        var big = function (u) { return /(ggpht|googleusercontent)\.com\//.test(u) && /=s\d+/.test(u) ? u.replace(/=s\d+.*$/, '=s1600-rwa') : u; };
        /* GIF de las publicaciones: YouTube en el móvil pide la imagen como fotograma fijo («-rw», «-k», «-rj»);
           se pide la versión animada («-rwa»). En una imagen normal no cambia nada. */
        var anim = function (u) {
          if (!u || !/(ggpht|googleusercontent)\.com\//.test(u)) return u;
          var i = u.search(/=[swh]\d+/); if (i < 0) return u;
          var t = u.slice(i).replace(/-k(?=-|$)/g, '').replace(/-(rj|rp|no-rj)(?=-|$)/g, '').replace(/-rw(?=-|$)/g, '-rwa');
          return u.slice(0, i) + t;
        };
        window.__garbiGifAnim = anim;
        var gifPass = function () {
          try {
            var l = document.querySelectorAll('ytm-backstage-post-renderer img, ytm-post-renderer img, ytm-shared-post-renderer img, ytm-backstage-image-renderer img, ytm-post-multi-image-renderer img');
            for (var i = 0; i < l.length; i++) {
              var im = l[i], u = im.getAttribute('src') || '';
              if (!u || u.indexOf('data:') === 0 || im.__garbiBad === u || im.closest('ytm-profile-icon, ytm-comment-renderer, ytm-comment-thread-renderer')) continue;
              var a = anim(u); if (a === u) continue;
              (function (im, u, a) {
                im.addEventListener('error', function h() { im.removeEventListener('error', h); if (im.getAttribute('src') === a) { im.__garbiBad = u; im.src = u; } });
                if (im.hasAttribute('srcset')) im.removeAttribute('srcset');
                im.src = a;
              })(im, u, a);
            }
          } catch (e) {}
        };
        setInterval(gifPass, 600);
        var close = function () {
          if (!OV) return false;
          var o = OV; OV = null;
          try { B.imageViewer(false); } catch (x) {}
          window.__garbiCloseSheet = prevClose; prevClose = null;
          try { o.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 130, fill: 'forwards' }).onfinish = function () { o.remove(); }; } catch (x) { o.remove(); }
          setTimeout(function () { if (o.isConnected) o.remove(); }, 300);
          return true;
        };
        var open = function (urls, idx, total) {
          if (OV || !urls.length) return;
          total = Math.max(urls.length, total || 0);
          var all = urls.slice(); while (all.length < total) all.push('');
          var ov = document.createElement('div');
          ov.style.cssText = 'position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483000;background:#000;touch-action:pan-x;overscroll-behavior:contain;-webkit-tap-highlight-color:transparent;-webkit-user-select:none;user-select:none';
          var sc = document.createElement('div');
          sc.className = 'garbi-iv-sc';
          sc.style.cssText = 'position:absolute;left:0;top:0;right:0;bottom:0;display:flex;overflow-x:auto;overflow-y:hidden;scroll-snap-type:x mandatory;overscroll-behavior:contain;touch-action:pan-x';
          var st = document.createElement('style'); st.textContent = '.garbi-iv-sc::-webkit-scrollbar{display:none}@keyframes garbi-ivspin{to{transform:rotate(360deg)}}'; ov.appendChild(st);
          var imgsV = [];
          all.forEach(function (u) {
            var sl = document.createElement('div');
            sl.style.cssText = 'flex:0 0 100%;width:100%;height:100%;scroll-snap-align:center;scroll-snap-stop:always;display:flex;align-items:center;justify-content:center';
            var im = document.createElement('img');
            im.style.cssText = 'display:block;max-width:100%;max-height:100%;width:auto;height:auto;object-fit:contain;border-radius:0;pointer-events:auto';
            im.draggable = false; im.decoding = 'async';
            var setU = function (u2) { var hi = big(u2); im.onerror = function () { if (im.src !== u2) { im.onerror = null; im.src = u2; } }; im.src = hi; im.style.visibility = ''; };
            if (u) setU(u);
            else {          /* aún sin dirección: ruedecilla hasta que se sepa */
              im.style.visibility = 'hidden';
              var sp = document.createElement('div');
              sp.style.cssText = 'position:absolute;width:30px;height:30px;border-radius:50%;border:3px solid rgba(255,255,255,.2);border-top-color:#fff;animation:garbi-ivspin .8s linear infinite';
              sl.style.position = 'relative'; sl.appendChild(sp);
              im.onload = function () { if (sp.parentNode) sp.remove(); };
            }
            imgsV.push({ set: setU, has: !!u });
            sl.appendChild(im); sc.appendChild(sl);
          });
          ov.__fill = function (list) { for (var q = 0; q < list.length && q < imgsV.length; q++) if (!imgsV[q].has && list[q]) { imgsV[q].has = true; imgsV[q].set(list[q]); } };
          var cnt = document.createElement('div');
          cnt.style.cssText = 'position:absolute;top:14px;left:50%;transform:translateX(-50%);background:rgba(255,255,255,.14);color:#fff;font:500 13px/18px Roboto,Arial,sans-serif;padding:5px 13px;border-radius:15px;pointer-events:none;letter-spacing:.3px';
          var xb = document.createElement('div');
          xb.setAttribute('role', 'button'); xb.setAttribute('aria-label', __garbiT('Cerrar'));
          xb.style.cssText = 'position:absolute;top:8px;right:8px;width:42px;height:42px;display:flex;align-items:center;justify-content:center;border-radius:50%;background:rgba(255,255,255,.1)';
          var sv = document.createElementNS(NS, 'svg'); sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', '22'); sv.setAttribute('height', '22');
          var pa = document.createElementNS(NS, 'path'); pa.setAttribute('d', 'M6 6l12 12M18 6L6 18'); pa.setAttribute('stroke', '#fff'); pa.setAttribute('stroke-width', '2'); pa.setAttribute('stroke-linecap', 'round'); pa.setAttribute('fill', 'none');
          sv.appendChild(pa); xb.appendChild(sv);
          var upd = function () { var w = sc.clientWidth || 1, i = Math.max(0, Math.min(all.length - 1, Math.round(sc.scrollLeft / w))); cnt.textContent = (i + 1) + ' / ' + all.length; };
          sc.addEventListener('scroll', upd, { passive: true });
          ov.addEventListener('click', function (e) {
            e.stopPropagation(); e.preventDefault();
            if (e.target.tagName !== 'IMG') close();          /* la X o el negro de alrededor: cerrar */
          });
          ['touchstart', 'touchmove', 'touchend', 'pointerdown', 'pointerup', 'mousedown', 'mouseup'].forEach(function (n) { ov.addEventListener(n, function (e) { e.stopPropagation(); }, { passive: true }); });
          ov.appendChild(sc); ov.appendChild(cnt); ov.appendChild(xb);
          if (all.length < 2) cnt.style.display = 'none';
          document.body.appendChild(ov);
          OV = ov;
          sc.scrollLeft = idx * sc.clientWidth; upd();
          try { ov.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 150 }); } catch (x) {}
          prevClose = window.__garbiCloseSheet;
          window.__garbiCloseSheet = function () { return close(); };       /* el botón «atrás» del móvil cierra el visor */
          try { B.imageViewer(true); } catch (x) {}
        };
        window.addEventListener('click', function (e) {
          if (!e.isTrusted || OV || !e.target || !e.target.closest) return;
          var t0 = e.target;
          var post = t0.closest('ytm-backstage-post-thread-renderer, ytm-backstage-post-renderer, ytm-post-renderer, ytm-shared-post-renderer, ytm-rich-item-renderer');
          if (!post || !post.querySelector('ytm-backstage-post-renderer, ytm-post-renderer, [class*="backstage"], [class*="Backstage"]') && !/backstage|post-renderer/i.test(post.tagName)) return;
          if (t0.closest('a[href], button, [role="button"], ytm-menu-renderer, ytm-poll-renderer, video, ytm-profile-icon, ytm-comment-renderer, ytm-comment-thread-renderer')) return;
          var hit = t0.tagName === 'IMG' ? t0 : null;
          if (!hit) { try { var els = document.elementsFromPoint(e.clientX, e.clientY); for (var k = 0; k < els.length && k < 8; k++) if (els[k].tagName === 'IMG' && post.contains(els[k])) { hit = els[k]; break; } } catch (x) {} }
          if (!hit || hit.closest('ytm-profile-icon, a[href], ytm-comment-renderer')) return;
          var hr = hit.getBoundingClientRect(); if (hr.width < 110 || hr.height < 110) return;
          var imgs = post.querySelectorAll('img'), urls = [], idx = 0;
          for (var i = 0; i < imgs.length; i++) {
            var im = imgs[i]; if (im.closest('ytm-profile-icon, a[href], ytm-comment-renderer, ytm-comment-thread-renderer')) continue;
            var r = im.getBoundingClientRect(), u = im.currentSrc || im.src || im.getAttribute('data-src') || '';
            if (!u || u.indexOf('data:') === 0 || (r.width < 110 && r.height < 110 && im !== hit)) continue;
            if (urls.indexOf(u) >= 0) { if (im === hit) idx = urls.indexOf(u); continue; }
            if (im === hit) idx = urls.length;
            urls.push(u);
          }
          if (!urls.length) return;
          e.preventDefault(); e.stopImmediatePropagation();
          var base = function (u) { return String(u).replace(/^https?:/, '').split('=')[0].split('?')[0]; };
          var hb = base(hit.currentSrc || hit.src), group = null, PIx = window.__garbiPostImgs || [];
          for (var g = PIx.length - 1; g >= 0 && !group; g--) for (var h = 0; h < PIx[g].length; h++) if (base(PIx[g][h]) === hb) { group = PIx[g]; break; }
          if (group && group.length >= urls.length) {
            for (var gi = 0; gi < group.length; gi++) if (base(group[gi]) === hb) { idx = gi; break; }
            open(group.slice(), idx, group.length);
            return;
          }
          /* sin datos: el «1/10» del carrusel dice cuántas hay; las que faltan se cargan moviendo el carrusel por detrás */
          var total = 0, bm = (post.textContent || '').match(/(?:^|\D)\d{1,2}\s*\/\s*(\d{1,2})(?!\d)/);
          if (bm && +bm[1] <= 20) total = +bm[1];
          var ordered = [];
          open(urls, idx, total);
          if (total > urls.length) {
            var scr = null;
            for (var pe = hit.parentElement; pe && pe !== post; pe = pe.parentElement) if (pe.scrollWidth > pe.clientWidth + 20) { scr = pe; break; }
            if (scr) {
              var sl0 = scr.scrollLeft, step = Math.max(80, scr.clientWidth * 0.7), x = 0, ov0 = OV;
              var collect = function () {
                var out = [], seen = {};
                post.querySelectorAll('img').forEach(function (im) {
                  if (im.closest('ytm-profile-icon, a[href], ytm-comment-renderer')) return;
                  var u = im.currentSrc || im.src || ''; if (!u || u.indexOf('data:') === 0) return;
                  var r = im.getBoundingClientRect(); if (r.width < 60 && r.height < 60) return;
                  if (seen[u]) return; seen[u] = 1; out.push(u);
                });
                return out;
              };
              var walk = function () {
                if (OV !== ov0) { scr.scrollLeft = sl0; return; }
                x += step; scr.scrollLeft = x;
                ordered = collect(); if (OV && OV.__fill) OV.__fill(ordered);
                if (x < scr.scrollWidth && ordered.length < total) setTimeout(walk, 140);
                else setTimeout(function () { ordered = collect(); if (OV && OV.__fill) OV.__fill(ordered); scr.scrollLeft = sl0; }, 400);
              };
              setTimeout(walk, 60);
            }
          }
        }, true);
      })();
      if (cfg.role === 'watch') {
        /* vídeo abierto desde un aviso de comentario (&lc=): se abren los comentarios con ese comentario arriba */
        (function () {
          var tries = 0, doneFor = '', lastTry = 0;
          setInterval(function () {
            var lc = new URLSearchParams(location.search).get('lc');
            if (!lc || doneFor === location.search || location.pathname.indexOf('/watch') !== 0) return;
            if (document.body.hasAttribute('engagement-panel-open')) { doneFor = location.search; tries = 0; return; }
            if (Date.now() - lastTry < 1200) return;
            if (++tries > 25) { doneFor = location.search; tries = 0; return; }
            var en = document.querySelector('ytm-comments-entry-point-header-renderer, ytm-comments-entry-point-teaser-renderer, ytm-comment-section-header-renderer');
            if (!en) {
              var cands = document.querySelectorAll('[aria-label*="omentario"], button, [role="button"]');
              for (var i = 0; i < cands.length; i++) { var tx = (cands[i].innerText || cands[i].getAttribute('aria-label') || ''); if (/^\s*(Comentarios|Comments|Commentaires|评论|टिप्पणियां|Iruzkinak)/.test(tx)) { en = cands[i]; break; } }
            }
            if (!en || en.getBoundingClientRect().height <= 0) return;
            lastTry = Date.now();
            var tgt = en.querySelector('button, [role="button"], .comments-entry-point-header, div') || en;
            try {
              var r = tgt.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + Math.min(r.height / 2, 20);
              ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function (t) {
                var E = t.indexOf('pointer') === 0 && window.PointerEvent ? PointerEvent : MouseEvent;
                tgt.dispatchEvent(new E(t, { bubbles: true, cancelable: true, clientX: x, clientY: y, view: window }));
              });
            } catch (e) {}
          }, 400);
        })();
        /* la página no entra nunca en su propia pantalla completa (al girar el móvil, en directos…):
           la pantalla completa es la del reproductor de la app. En modo respaldo sí se permite. */
        window.__garbiNoFs = true;
        ['requestFullscreen', 'webkitRequestFullscreen', 'webkitRequestFullScreen'].forEach(function (k) {
          var orig = Element.prototype[k];
          if (!orig) return;
          Element.prototype[k] = function () {
            if (window.__garbiNoFs) return Promise.resolve();
            return orig.apply(this, arguments);
          };
        });
        try {
          if (screen.orientation && screen.orientation.lock) {
            var ol = screen.orientation.lock.bind(screen.orientation);
            screen.orientation.lock = function () { return window.__garbiNoFs ? Promise.resolve() : ol.apply(null, arguments); };
          }
        } catch (e) {}
        /* tirar hacia abajo desde el título (página arriba del todo) = pantalla completa del reproductor */
        (function () {
          var sx = 0, sy0 = 0, on = false, pulling = false, last = 0;
          var ok = function (e) {
            if (location.pathname.indexOf('/watch') !== 0) return false;
            if ((window.scrollY || document.documentElement.scrollTop || 0) > 2) return false;
            if (document.body && document.body.hasAttribute('engagement-panel-open')) return false;
            var t = e.target;
            if (t && t.closest && t.closest('ytm-engagement-panel, ytm-bottom-sheet-renderer, .bottom-sheet-layout, dialog, tp-yt-paper-dialog, input, textarea, #garbi-plp, #garbi-plb')) return false;
            /* dentro de cualquier lista con desplazamiento propio (el panel de la lista de reproducción, un menú…) el dedo mueve esa lista */
            try { for (var a = t && t.nodeType === 1 ? t : t && t.parentElement; a && a !== document.body && a !== document.documentElement; a = a.parentElement) { if (a.scrollHeight > a.clientHeight + 4 && /auto|scroll/.test(getComputedStyle(a).overflowY)) return false; if (getComputedStyle(a).position === 'fixed' && a.id && a.id.indexOf('garbi') === 0) return false; } } catch (x) {}
            return true;
          };
          window.addEventListener('touchstart', function (e) {
            if (e.touches.length !== 1 || !ok(e)) { on = false; return; }
            on = true; pulling = false; sx = e.touches[0].clientX; sy0 = e.touches[0].clientY; last = 0;
          }, { capture: true, passive: true });
          window.addEventListener('touchmove', function (e) {
            if (!on) return;
            var dx = e.touches[0].clientX - sx, dy = e.touches[0].clientY - sy0;
            if (!pulling) {
              if (Math.abs(dx) > 12 && Math.abs(dx) > Math.abs(dy)) { on = false; return; }
              if (dy < -6) { on = false; return; }               // hacia arriba: la página se desplaza normal
              if (dy > 10) pulling = true; else return;
            }
            e.preventDefault(); e.stopPropagation();
            last = Math.max(0, dy);
            try { B.pull(last); } catch (x) {}
          }, { capture: true, passive: false });
          var end = function (e) {
            if (!on) return;
            on = false;
            if (!pulling) return;
            pulling = false;
            if (e && e.cancelable) { e.preventDefault(); e.stopPropagation(); }
            try { B.pullEnd(last > 80); } catch (x) {}
          };
          window.addEventListener('touchend', end, { capture: true, passive: false });
          window.addEventListener('touchcancel', end, { capture: true, passive: false });
        })();
        /* cerrar el panel de descripción/comentarios con animación de bajada */
        var closing = false;
        var findClose = function (panel) {
          return panel.querySelector('.engagement-panel-section-list-header-button button')
            || panel.querySelector('button[aria-label="Cerrar"], button[aria-label="Close"]')
            || panel.querySelector('.engagement-panel-section-list-header-button');
        };
        window.__garbiClosePanel = function () {
          var panel = document.querySelector('ytm-engagement-panel:not(.is-shorts-style)');
          if (!panel || closing) return;
          var btn = findClose(panel);
          closing = true;
          panel.classList.add('garbi-closing');
          setTimeout(function () {
            closing = false;
            if (btn) btn.click(); else history.back();
            setTimeout(function () { panel.classList.remove('garbi-closing'); }, 60);
          }, 240);
        };
        window.addEventListener('click', function (e) {
          if (!e.isTrusted || closing) return;
          var panel = e.target && e.target.closest ? e.target.closest('ytm-engagement-panel:not(.is-shorts-style)') : null;
          if (!panel) return;
          var btn = findClose(panel);
          if (btn && (btn === e.target || btn.contains(e.target))) {
            e.preventDefault(); e.stopImmediatePropagation();
            window.__garbiClosePanel();
          }
        }, true);
      }
    }
    var cleanSuggest = function () {
      var box = document.querySelector('.yt-searchbox-suggestions-container,.ytSearchboxComponentSuggestionsContainer');
      if (!box) return;
      var els = box.querySelectorAll('a,button,span,div');
      for (var i = 0; i < els.length; i++) {
        var t = (els[i].textContent || '').trim();
        if ((t === 'Quitar' || t === 'Remove' || t === 'Eliminar') && els[i].children.length === 0) els[i].style.setProperty('display', 'none', 'important');
      }
    };
    setInterval(cleanSuggest, 400);
    var nxt = '', nxtAt = 0, gapEl = null;
    setInterval(function () {
      var v = vid();
      var watch = location.pathname.indexOf('/watch') === 0;
      if (Date.now() < holdUntil) { var vs = document.querySelectorAll('video'); for (var k = 0; k < vs.length; k++) { if (!vs[k].paused) vs[k].pause(); vs[k].muted = true; } }
      var st = { p: false, path: location.pathname, t: 0, d: 0, id: '', title: '', next: '', ptop: -1, noFs: window.__garbiNoFs !== false };
      if (location.pathname.indexOf('/shorts/') === 0) {
        /* Shorts: sin el recuadro negro detrás del menú de tres puntos (arriba a la derecha) */
        try {
          var W0 = window.innerWidth;
          [[W0 - 24, 30], [W0 - 24, 50], [W0 - 40, 40], [W0 / 2, 20], [W0 / 2, 50], [60, 30]].forEach(function (pt) {
            var el = document.elementFromPoint(pt[0], pt[1]);
            for (var up = 0; el && up < 7 && el !== document.body; up++, el = el.parentElement) {
              if (el.tagName === 'VIDEO' || el.classList.contains('html5-video-player')) break;
              var r = el.getBoundingClientRect();
              /* bloques pequeños, o la franja de arriba de todo (ancha pero baja) */
              if (r.height > 180 || (r.width > 180 && !(r.top <= 4 && r.height <= 110))) break;
              var bg = getComputedStyle(el).backgroundColor;
              if (bg && bg !== 'transparent' && bg !== 'rgba(0, 0, 0, 0)') {
                el.style.setProperty('background', 'transparent', 'important');
                el.style.setProperty('background-color', 'transparent', 'important');
                el.style.setProperty('box-shadow', 'none', 'important');
              }
            }
          });
        } catch (e) {}
        /* Shorts verticales: el vídeo llena la pantalla (sin franjas negras arriba y abajo en móviles alargados) */
        try {
          var fv = document.querySelectorAll('video');
          for (var fi = 0; fi < fv.length; fi++) {
            var vw1 = fv[fi].videoWidth, vh1 = fv[fi].videoHeight;
            var fill = vw1 > 0 && vh1 > 0 && vw1 / vh1 < 0.66;
            var fvs = fv[fi].style;
            if (fill) {
              /* YouTube encoge el propio vídeo a 9:16 y lo centra (franja negra arriba y abajo): se estira a todo el reproductor */
              var hp = fv[fi].closest('.html5-video-player') || fv[fi].parentElement, sh = fv[fi].closest('shorts-video, #shorts-video, .video-wrapper');
              if (sh && sh.getBoundingClientRect().height > hp.getBoundingClientRect().height + 4) {
                /* el reproductor también viene encogido: se estira hasta el contenedor del Short */
                var shH = Math.round(sh.getBoundingClientRect().height) + 'px';
                if (hp !== fv[fi].parentElement) { hp.style.setProperty('height', shH, 'important'); hp.style.setProperty('top', '0px', 'important'); hp.style.setProperty('margin-top', '0px', 'important'); }
              }
              var pr = hp.getBoundingClientRect();
              if (pr.width > 50 && pr.height > 50) {
                var W2 = Math.round(pr.width) + 'px', H2 = Math.round(pr.height) + 'px';
                if (fvs.width !== W2 || fvs.height !== H2 || fvs.top !== '0px' || fvs.left !== '0px' || fvs.objectFit !== 'cover') {
                  fvs.setProperty('width', W2, 'important'); fvs.setProperty('height', H2, 'important');
                  fvs.setProperty('top', '0px', 'important'); fvs.setProperty('left', '0px', 'important');
                  fvs.setProperty('object-fit', 'cover', 'important'); fvs.setProperty('object-position', 'center center', 'important');
                  var vc = fv[fi].parentElement;
                  if (vc && vc !== hp && vc.classList.contains('html5-video-container')) { vc.style.setProperty('width', '100%', 'important'); vc.style.setProperty('height', '100%', 'important'); vc.style.setProperty('top', '0', 'important'); }
                }
              }
            } else if (fvs.objectFit === 'cover') {
              ['width', 'height', 'top', 'left', 'object-fit', 'object-position'].forEach(function (k) { fvs.removeProperty(k); });
            }
          }
        } catch (e) {}
        /* Shorts: siempre con sonido (YouTube los arranca silenciados) */
        if (Date.now() >= holdUntil) {
          var aw = document.querySelectorAll('video');
          for (var m = 0; m < aw.length; m++) if (!aw[m].paused && (aw[m].muted || aw[m].volume === 0)) { aw[m].muted = false; if (aw[m].volume === 0) aw[m].volume = 1; }
          var pls = document.querySelectorAll('.html5-video-player');
          for (var n = 0; n < pls.length; n++) { try { if (pls[n].isMuted && pls[n].isMuted()) pls[n].unMute(); } catch (e) {} }
          var ub = document.querySelector('.ytp-unmute, ytm-shorts-player-controls .unmute-button, button[aria-label*="ctivar sonido"], button[aria-label*="nmute"]');
          if (ub && ub.offsetParent) try { ub.click(); } catch (e) {}
        }
        /* Shorts: el que está a la vista es el que suena */
        var vs = document.querySelectorAll('video'), sv = null;
        for (var q = 0; q < vs.length; q++) if (!vs[q].paused && vs[q].currentTime > 0) { sv = vs[q]; break; }
        st.id = location.pathname.split('/')[2] || '';
        st.p = !!(sv && !sv.ended);
        st.title = (document.title || '').replace(/ - YouTube$/, '');
        /* dónde está el vídeo del Short (para la ventana flotante) */
        var av = sv;
        if (!av) for (var q2 = 0; q2 < vs.length; q2++) { var r2 = vs[q2].getBoundingClientRect(); if (r2.height > 100 && r2.top > -50 && r2.top < innerHeight / 2) { av = vs[q2]; break; } }
        if (av) {
          var vr = av.getBoundingClientRect(), vw0 = av.videoWidth || 9, vh0 = av.videoHeight || 16;
          /* el rectángulo de la imagen real dentro del elemento (object-fit) */
          var sc = Math.min(vr.width / vw0, vr.height / vh0);
          if (getComputedStyle(av).objectFit === 'cover') sc = Math.max(vr.width / vw0, vr.height / vh0);
          var iw = Math.min(vr.width, vw0 * sc), ih = Math.min(vr.height, vh0 * sc);
          st.vr = [vr.left + (vr.width - iw) / 2, vr.top + (vr.height - ih) / 2, iw, ih];
        }
      } else if (watch) {
        st.id = new URLSearchParams(location.search).get('v') || '';
        st.title = (document.title || '').replace(/ - YouTube$/, '').replace(/ \| YouTube Music$/, '');
        if (Date.now() - nxtAt > 400) { var an = '', pend = false; try { an = window.__garbiAutoNext ? window.__garbiAutoNext(st.id) : ''; pend = !an && !!window.__garbiAutoNextPending && window.__garbiAutoNextPending(); } catch (e) {} nxt = an || (pend ? '' : nextId(st.id)); nxtAt = Date.now(); if (nxt && !an) { try { sessionStorage.setItem('garbiNxtFb', nxt); } catch (e) {} } }
        st.next = nxt;
        var pc = document.querySelector('#player-container-id') || document.querySelector('.player-container') || document.querySelector('#player');
        if (pc) { var r = pc.getBoundingClientRect(); st.ptop = r.top; st.ph = r.height; }
        /* dónde empieza de verdad el contenido (título) bajo el reproductor */
        var cands = document.querySelectorAll('ytm-slim-video-information-renderer,ytm-slim-video-metadata-section-renderer,.slim-video-information-renderer,'
          + 'ytm-video-description-header-renderer,.watch-below-the-player,ytm-single-column-watch-next-results-renderer,ytm-item-section-renderer');
        var ct = -1, ctEl = null;
        for (var ci = 0; ci < cands.length; ci++) {
          var rr = cands[ci].getBoundingClientRect();
          if (rr.height > 4 && rr.width > 100) {
            var nat = rr.top - (parseFloat(cands[ci].dataset.garbiGap || '0') || 0);
            if (ct < 0 || nat < ct - 0.5) { ct = nat; ctEl = cands[ci]; }
          }
        }
        st.ctop = ct;
        /* si YouTube deja el título debajo del reproductor de la app (pasa en directos), bajar el contenido */
        var pbv = parseFloat(document.documentElement.style.getPropertyValue('--garbi-pb')) || 0;
        var syNow = window.scrollY || document.documentElement.scrollTop || 0;
        if (ctEl && pbv > 0 && syNow < 2 && !document.body.hasAttribute('engagement-panel-open')) {
          var gap = Math.max(0, Math.round(pbv - ct));
          if (gap > 120) gap = 0;
          if (String(gap) !== (ctEl.dataset.garbiGap || '0')) {
            if (gapEl && gapEl !== ctEl) { gapEl.style.removeProperty('margin-top'); delete gapEl.dataset.garbiGap; }
            if (gap > 0) { ctEl.style.setProperty('margin-top', gap + 'px', 'important'); ctEl.dataset.garbiGap = String(gap); }
            else { ctEl.style.removeProperty('margin-top'); delete ctEl.dataset.garbiGap; }
            gapEl = ctEl;
          }
        }
        st.panel = !!(document.body && document.body.hasAttribute('engagement-panel-open'));
        st.pbok = !!document.documentElement.style.getPropertyValue('--garbi-pb');
        st.sy = window.scrollY || document.documentElement.scrollTop || 0;
        if (v) { st.t = v.currentTime || 0; st.d = isFinite(v.duration) ? v.duration : 0; st.p = !v.paused && !v.ended; }
      }
      st.vw = window.innerWidth;
      try { B.state(JSON.stringify(st)); } catch (e) {}
    }, 300);
  }

  /* ---------- 4b2. Barra inferior: Inicio · Notificaciones · Shorts · Tú (sin Suscripciones) ---------- */
  if (cfg && cfg.role === 'browse' && /(^|\.)m\.youtube\.com$/.test(location.hostname)) {
    var BELL = 'M12 21.5c1.1 0 2-.9 2-2h-4c0 1.1.9 2 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V3.5c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 4.86 6 7.42 6 10.5v5l-2 2v1h16v-1l-2-2zm-2 1H8v-6c0-2.48 1.51-4.5 4-4.5s4 2.02 4 4.5v6z';
    /* YouTube móvil no tiene notificaciones: se leen las de tu cuenta (como en el ordenador) y se muestran aquí */
    var NP = null, npCont = null, npBusy = false;
    var sha1 = function (str) {
      return crypto.subtle.digest('SHA-1', new TextEncoder().encode(str)).then(function (b) {
        return [].map.call(new Uint8Array(b), function (x) { return ('0' + x.toString(16)).slice(-2); }).join('');
      });
    };
    var cookie = function (n) { var m = document.cookie.match('(?:^|; )' + n + '=([^;]*)'); return m ? decodeURIComponent(m[1]) : ''; };
    /* las peticiones las hace la app (con tu sesión), no la página */
    var apiWait = {}, apiSeq = 0;
    window.__garbiApiCb = function (id, body, code) {
      var w = apiWait[id]; delete apiWait[id];
      if (!w) return;
      if (code === 401 || code === 403) { w.rej('nologin'); return; }
      try { w.res(JSON.parse(body)); } catch (e) { w.rej('err'); }
    };
    var ycfg = function () {
      var yc = {};
      try {
        ['DATASYNC_ID', 'USER_SESSION_ID', 'DELEGATED_SESSION_ID', 'SESSION_INDEX', 'VISITOR_DATA', 'LOGGED_IN'].forEach(function (k) {
          var v = window.ytcfg && ytcfg.get(k); if (v !== undefined && v !== null) yc[k] = String(v);
        });
        var ic = window.ytcfg && ytcfg.get('INNERTUBE_CONTEXT');
        if (ic && ic.client) { if (ic.client.visitorData && !yc.VISITOR_DATA) yc.VISITOR_DATA = ic.client.visitorData; if (ic.client.clientVersion) yc.MWEB_VER = ic.client.clientVersion; }
      } catch (e) {}
      return JSON.stringify(yc);
    };
    var yt = function (path, body, client) {
      return new Promise(function (res, rej) {
        if (!B || !B.ytApi) { rej('err'); return; }
        var id = 'q' + (++apiSeq);
        apiWait[id] = { res: res, rej: rej };
        try { B.ytApi(id, path, JSON.stringify(body), client, ycfg()); } catch (e) { delete apiWait[id]; rej('err'); }
        setTimeout(function () { if (apiWait[id]) { delete apiWait[id]; rej('err'); } }, 20000);
      });
    };
    var txt = function (t) { if (!t) return ''; if (t.simpleText) return t.simpleText; if (t.runs) return t.runs.map(function (r) { return r.text; }).join(''); return ''; };
    var thumb = function (t) { try { var l = t.thumbnails; return l[l.length - 1].url; } catch (e) { return ''; } };
    var collect = function (o, out) {
      if (!o || typeof o !== 'object') return;
      if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) collect(o[i], out); return; }
      if (o.multiPageMenuNotificationSectionRenderer) {
        var tt = txt(o.multiPageMenuNotificationSectionRenderer.sectionTitle);
        if (tt) out.items.push({ __title: tt });
      }
      if (o.itemSectionHeaderRenderer || o.sectionHeaderRenderer) {
        var hr = o.itemSectionHeaderRenderer || o.sectionHeaderRenderer, t2 = txt(hr.title || hr.text);
        if (t2) out.items.push({ __title: t2 });
      }
      if (o.chipCloudChipRenderer) {
        var ch = o.chipCloudChipRenderer, ep = ch.navigationEndpoint || {};
        out.chips.push({ text: txt(ch.text), sel: !!ch.isSelected, params: (ep.browseEndpoint && ep.browseEndpoint.params) || '', bid: (ep.browseEndpoint && ep.browseEndpoint.browseId) || '' });
      }
      if (o.continuationItemRenderer) {
        try {
          var ce = o.continuationItemRenderer.continuationEndpoint;
          if (ce.getNotificationMenuEndpoint) out.cont = { menu: ce.getNotificationMenuEndpoint.ctoken };
          else if (ce.continuationCommand) out.cont = { browse: ce.continuationCommand.token };
        } catch (e) {}
      }
      var n = o.notificationRenderer || o.notificationMultiActionRenderer || o.compactNotificationRenderer;
      if (!n && o.shortMessage && (o.sentTimeText || o.sentTime)) n = o;
      if (n) { out.items.push(n); return; }
      for (var k in o) if (o[k] && typeof o[k] === 'object') collect(o[k], out);
    };
    var parse = function (j) { var out = { items: [], cont: null, chips: [] }; collect(j, out); return out; };
    var hasItems = function (out) { return out.items.some(function (x) { return !x.__title; }); };
    var npMode = null, npParams = '';
    /* 1º la bandeja completa de la app (todas, comentarios, menciones); si no, la del ordenador */
    var fetchFirst = function (params) {
      var bb = { browseId: 'FEnotifications_inbox' }; if (params) bb.params = params;
      var tries = [
        function () { return yt('browse', bb, 'WEB').then(function (j) { return { j: j, mode: 'WEB' }; }); },
        function () { return yt('notification/get_notification_menu', { notificationsMenuRequestType: 'NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX' }, 'WEB').then(function (j) { return { j: j, mode: 'MENU' }; }); }
      ];
      if (npMode === 'MENU' && !params) tries = [tries[1]];
      var i = 0, firstErr = null, last = null, diag = [];
      var next = function () {
        if (i >= tries.length) { if (last) last.diag = diag.join(' | '); return last ? Promise.resolve(last) : Promise.reject(firstErr || 'err'); }
        return tries[i++]().then(function (r) {
          var out = parse(r.j); r.out = out; last = r; diag.push(r.mode + ': ' + JSON.stringify(r.j).slice(0, 160));
          if (hasItems(out)) return r;
          return next();
        }, function (e) { if (!firstErr) firstErr = e; return next(); });
      };
      return next();
    };
    var npStyle = function () {
      if (document.getElementById('garbi-np-css')) return;
      var st = document.createElement('style'); st.id = 'garbi-np-css';
      st.textContent = '.garbi-ico-hid{display:none!important}html.garbi-np-on ytm-pivot-bar-item-renderer:not(.garbi-notif),html.garbi-np-on ytm-pivot-bar-item-renderer:not(.garbi-notif) *{color:#aaa!important}html.garbi-np-on .garbi-notif,html.garbi-np-on .garbi-notif *{color:#f1f1f1!important}'
        + '#garbi-np{position:fixed;left:0;right:0;top:0;z-index:2147483000;box-sizing:border-box;background:#0f0f0f;color:#f1f1f1;overflow-y:auto;-webkit-overflow-scrolling:touch;'
        + 'font-family:Roboto,Arial,sans-serif;animation:garbiNpIn .22s cubic-bezier(.2,0,0,1)}'
        + '@keyframes garbiNpIn{from{opacity:0;transform:translateY(12px)}to{opacity:1;transform:none}}'
        + '#garbi-np h1{font-size:20px;font-weight:500;margin:0;padding:18px 16px 10px}'
        + '.gnp-chips{display:flex;gap:8px;padding:4px 16px 8px;overflow-x:auto}'
        + '.gnp-chip{flex:none;padding:7px 14px;border-radius:8px;background:#272727;color:#f1f1f1;font-size:14px}'
        + '.gnp-chip.on{background:#f1f1f1;color:#0f0f0f}'
        + '.gnp-sec{font-size:16px;color:#aaa;padding:18px 16px 6px}'
        + '.gnp-it{display:flex;gap:12px;padding:12px 16px;align-items:flex-start;-webkit-tap-highlight-color:rgba(255,255,255,.08)}'
        + '.gnp-dot{width:4px;height:4px;border-radius:2px;background:#3ea6ff;margin-top:18px;flex:none}.gnp-dot.r{background:transparent}'
        + '.gnp-av{width:40px;height:40px;border-radius:50%;flex:none;background:#272727;object-fit:cover}'
        + '.gnp-tx{flex:1;min-width:0}.gnp-m{font-size:14px;line-height:20px;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden}'
        + '.gnp-t{font-size:12px;color:#aaa;margin-top:4px}.gnp-th{width:112px;height:63px;border-radius:8px;object-fit:cover;flex:none;background:#272727}'
        + '.gnp-msg{color:#aaa;font-size:14px;text-align:center;padding:60px 32px;line-height:21px}'
        + '.gnp-sp{width:28px;height:28px;margin:40px auto;border:2px solid rgba(255,255,255,.15);border-top-color:#fff;border-radius:50%;animation:garbiSp .8s linear infinite}'
        + '@keyframes garbiSp{to{transform:rotate(360deg)}}';
      (document.head || document.documentElement).appendChild(st);
    };
    var layoutNp = function () {
      if (!NP) return;
      var bar = document.querySelector('ytm-pivot-bar-renderer');
      var bh = bar ? Math.max(0, innerHeight - bar.getBoundingClientRect().top) : 0;
      /* con las barras de la app, el panel llega hasta el borde (las barras lo tapan) y deja hueco dentro */
      var nb = document.documentElement.classList.contains('garbi-nb');
      if (nb) bh = 0;
      NP.style.bottom = bh + 'px';
      NP.style.paddingBottom = nb ? '64px' : '';
      var hd = document.querySelector('ytm-mobile-topbar-renderer, header.mobile-topbar-header, #header-bar');
      var ht = 0;
      if (hd) { var hr = hd.getBoundingClientRect(); if (hr.height > 0 && hr.bottom > 0 && hr.top < 80) ht = hr.bottom; }
      var nt = document.documentElement.classList.contains('garbi-nt');
      if (nt) ht = 0;
      NP.style.top = ht + 'px';
      NP.style.paddingTop = nt ? '52px' : '';
    };
    /* adónde lleva un aviso: vídeo, Short, publicación… y si es de un comentario, a ese comentario */
    var npUrl = function (n) {
      var found = { url: '', vid: '', lc: '' };
      var scan = function (o, d) {
        if (!o || typeof o !== 'object' || d > 12) return;
        for (var k in o) {
          var v = o[k];
          if (typeof v === 'string') {
            if (k === 'url' && v.charAt(0) === '/' && !found.url && v.indexOf('/youtubei/') !== 0) found.url = v;
            else if (k === 'videoId' && !found.vid) found.vid = v;
            else if (/^(linkedCommentId|commentId|lc|highlightedCommentId|parentCommentId)$/.test(k) && !found.lc) found.lc = v;
            if (!found.lc) {
              /* el id del comentario puede venir dentro de un texto codificado (params) */
              var mm = v.match(/\b(Ug[A-Za-z0-9_-]{20,})/);
              if (!mm && v.length > 20 && /^[A-Za-z0-9_%=-]+$/.test(v)) {
                try { var dec = atob(decodeURIComponent(v).replace(/-/g, '+').replace(/_/g, '/')); mm = dec.match(/(Ug[A-Za-z0-9_-]{20,})/); } catch (e) {}
              }
              if (mm) found.lc = mm[1];
            }
          } else if (v && typeof v === 'object') scan(v, d + 1);
        }
      };
      scan(n.navigationEndpoint, 0);
      if (!found.url && !found.vid) scan(n, 0);
      var u = found.url;
      if (!u && found.vid) u = '/watch?v=' + found.vid;
      if (!u) return '';
      var m = u.match(/[?&]lc=([^&]+)/);
      if (!m && found.lc && u.indexOf('/watch') === 0) u += '&lc=' + encodeURIComponent(found.lc);
      /* ¿es de un comentario? (respuestas, «Me gusta» a tu comentario, menciones…) → solo el cajón de comentarios */
      var msg = (txt(n.shortMessage) || '').replace(/[\s\u00a0\u202f]+/g, ' ');
      var ep = ''; try { ep = JSON.stringify(n.navigationEndpoint || {}); } catch (e) {}
      var isC = /omment/i.test(ep) || !!found.lc || /me ?gusta|respond|coment|menci|reply|replied|liked|like|j.aime|répon|回复|जवाब|erantzu|commentaire|评论|टिप्पणी|iruzkin|mention|赞|提及|पसंद|उल्लेख|gustatzen|aipa/i.test(msg);
      /* los Shorts también tienen comentarios: /shorts/ID → mismo cajón */
      var sm = u.match(/^\/shorts\/([\w-]{6,})/);
      if (isC && sm) u = '/watch?v=' + sm[1];
      if (isC && u.indexOf('/watch') === 0) {
        u += '&garbi_c=1';
        try {
          var ne0 = n.navigationEndpoint || {}, ks = Object.keys(ne0).filter(function (k) { return k !== 'clickTrackingParams'; });
          var inner0 = ks.map(function (k) { return k + (ne0[k] && typeof ne0[k] === 'object' ? '{' + Object.keys(ne0[k]).join(',') + '}' : ''); }).join(';');
          u += '&gk=' + encodeURIComponent(inner0.slice(0, 300)) + '&glc=' + (found.lc ? '1' : '0');
        } catch (e) {}
        /* el texto citado: lo que va tras los dos puntos (sin comillas de ningún tipo) */
        var ci = msg.indexOf(':');
        var sn = (ci >= 0 ? msg.slice(ci + 1) : '').replace(/^[\s"'“”«»„‟＂‘’]+/, '').replace(/[\s"'“”«»„‟＂‘’]+$/, '').replace(/(…|\.\.\.)\s*$/, '').trim();
        if (sn.length > 50) sn = sn.slice(0, 50);
        if (sn.length >= 6) u += '&gq=' + encodeURIComponent(sn);
        if (/respond|replied|reply|répon|回复|जवाब|erantzu/i.test(msg)) u += '&gr=1';
      }
      return u;
    };
    var addItems = function (list, box) {
      list.forEach(function (n) {
        if (n.__title) { var hh = document.createElement('div'); hh.className = 'gnp-sec'; hh.textContent = n.__title; box.appendChild(hh); return; }
        var url = npUrl(n);
        var it = document.createElement('div'); it.className = 'gnp-it';
        var dot = document.createElement('div'); dot.className = 'gnp-dot' + (n.read ? ' r' : '');
        var av = document.createElement('img'); av.className = 'gnp-av'; av.alt = ''; av.loading = 'lazy';
        /* imagen que no carga (o sin imagen): no se enseña nada, ni el icono roto ni el círculo gris */
        av.addEventListener('error', function () { av.style.visibility = 'hidden'; av.removeAttribute('src'); });
        var avSrc = thumb(n.thumbnail); if (avSrc) av.src = avSrc; else av.style.visibility = 'hidden';
        var tx = document.createElement('div'); tx.className = 'gnp-tx';
        var m = document.createElement('div'); m.className = 'gnp-m'; m.textContent = txt(n.shortMessage);
        var t = document.createElement('div'); t.className = 'gnp-t'; t.textContent = txt(n.sentTimeText);
        tx.appendChild(m); tx.appendChild(t);
        it.appendChild(dot); it.appendChild(av); it.appendChild(tx);
        var hkey = (txt(n.shortMessage) || '').slice(0, 80);
        try { if ((JSON.parse(localStorage.getItem('garbiNpHidden') || '[]')).indexOf(hkey) >= 0) return; } catch (e) {}
        var vt = thumb(n.videoThumbnail);
        if (vt) { var th = document.createElement('img'); th.className = 'gnp-th'; th.alt = ''; th.loading = 'lazy'; th.addEventListener('error', function () { th.style.visibility = 'hidden'; th.removeAttribute('src'); }); th.src = vt; it.appendChild(th); }
        var mb = document.createElement('div');
        mb.style.cssText = window.__garbiLC('width:32px;height:40px;display:flex;align-items:flex-start;justify-content:center;flex:none;color:#f1f1f1;margin-right:-8px');
        var msv = document.createElementNS('http://www.w3.org/2000/svg', 'svg'); msv.setAttribute('viewBox', '0 0 24 24'); msv.setAttribute('width', '20'); msv.setAttribute('height', '20'); msv.style.fill = 'currentColor';
        var mpa = document.createElementNS('http://www.w3.org/2000/svg', 'path'); mpa.setAttribute('d', 'M12 16.5c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5-1.5-.67-1.5-1.5.67-1.5 1.5-1.5zM10.5 12c0 .83.67 1.5 1.5 1.5s1.5-.67 1.5-1.5-.67-1.5-1.5-1.5-1.5.67-1.5 1.5zm0-6c0 .83.67 1.5 1.5 1.5s1.5-.67 1.5-1.5-.67-1.5-1.5-1.5-1.5.67-1.5 1.5z');
        msv.appendChild(mpa); mb.appendChild(msv);
        mb.addEventListener('click', function (e) {
          e.stopPropagation(); e.preventDefault();
          if (!window.__garbiMenu) return;
          window.__garbiMenu('', [
            { t: __garbiT('Ocultar esta notificación'), ic: 'M12 6c3.79 0 7.17 2.13 8.82 5.5-.59 1.22-1.42 2.27-2.41 3.12l1.41 1.41c1.39-1.23 2.49-2.77 3.18-4.53C21.27 7.11 17 4 12 4c-1.27 0-2.49.2-3.64.57l1.65 1.65C10.66 6.09 11.32 6 12 6zm-1.07 1.14L13 9.21c.57.25 1.03.71 1.28 1.28l2.07 2.07c.08-.34.14-.7.14-1.07C16.5 9.01 14.48 7 12 7c-.37 0-.72.05-1.07.14zM2.01 3.87l2.68 2.68C3.06 7.83 1.77 9.53 1 11.5 2.73 15.89 7 19 12 19c1.52 0 2.98-.29 4.32-.82l3.42 3.42 1.41-1.41L3.42 2.45 2.01 3.87zm7.5 7.5 2.61 2.61c-.04.01-.08.02-.12.02-1.38 0-2.5-1.12-2.5-2.5 0-.05.01-.08.01-.13zm-3.4-3.4 1.75 1.75c-.23.55-.36 1.15-.36 1.78 0 2.48 2.02 4.5 4.5 4.5.63 0 1.23-.13 1.77-.36l.98.98c-.88.24-1.8.38-2.75.38-3.79 0-7.17-2.13-8.82-5.5.7-1.43 1.72-2.61 2.93-3.53z', fn: function () {
              try { var h = JSON.parse(localStorage.getItem('garbiNpHidden') || '[]'); h.push(hkey); localStorage.setItem('garbiNpHidden', JSON.stringify(h.slice(-300))); } catch (x) {}
              it.style.transition = 'opacity .2s, max-height .25s'; it.style.overflow = 'hidden'; it.style.maxHeight = it.offsetHeight + 'px';
              requestAnimationFrame(function () { it.style.opacity = '0'; it.style.maxHeight = '0'; it.style.paddingTop = it.style.paddingBottom = '0'; });
              setTimeout(function () { it.remove(); }, 300);
              try { B.snack(__garbiT('Notificación ocultada')); } catch (x) {}
            } },
            { t: __garbiT('Desactivar las notificaciones de este tipo'), ic: 'M20 18.69 7.84 6.14 5.27 3.49 4 4.76l2.8 2.8v.01c-.52.99-.8 2.16-.8 3.42v5l-2 2v1h13.73l2 2L21 19.72l-1-1.03zM12 22c1.11 0 2-.89 2-2h-4c0 1.11.89 2 2 2zm6-7.32V11c0-3.08-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68c-.15.03-.29.08-.42.12-.1.03-.2.07-.3.11h-.01c-.01 0-.01 0-.02.01-.23.09-.46.2-.68.31 0 0-.01 0-.01.01L18 14.68z', fn: function () { try { B.notifKindOff(txt(n.shortMessage) || ''); } catch (x) {} } },
            { t: __garbiT('Configuración de notificaciones'), ic: 'M12 15.5A3.5 3.5 0 0 1 8.5 12 3.5 3.5 0 0 1 12 8.5a3.5 3.5 0 0 1 3.5 3.5 3.5 3.5 0 0 1-3.5 3.5m7.43-2.53c.04-.32.07-.64.07-.97 0-.33-.03-.66-.07-1l2.11-1.63c.19-.15.24-.42.12-.64l-2-3.46c-.12-.22-.39-.31-.61-.22l-2.49 1c-.52-.39-1.06-.73-1.69-.98l-.37-2.65A.506.506 0 0 0 14 2h-4c-.25 0-.46.18-.5.42l-.37 2.65c-.63.25-1.17.59-1.69.98l-2.49-1c-.22-.09-.49 0-.61.22l-2 3.46c-.13.22-.07.49.12.64L4.57 11c-.04.34-.07.67-.07 1 0 .33.03.65.07.97l-2.11 1.66c-.19.15-.25.42-.12.64l2 3.46c.12.22.39.3.61.22l2.49-1.01c.52.4 1.06.74 1.69.99l.37 2.65c.04.24.25.42.5.42h4c.25 0 .46-.18.5-.42l.37-2.65c.63-.26 1.17-.59 1.69-.99l2.49 1.01c.22.08.49 0 .61-.22l2-3.46c.12-.22.07-.49-.12-.64l-2.11-1.66z', fn: function () { try { B.openNotifSettings(); } catch (x) {} } }
          ]);
        });
        it.appendChild(mb);
        it.addEventListener('click', function () {
          if (!url) return;
          /* vídeos y comentarios: directo a la app, sin pasar por YouTube */
          if (url.indexOf('/watch') === 0) { try { B.openWatch(location.origin + url); return; } catch (e) {} }
          if (url.indexOf('/shorts/') === 0) { try { B.openShorts(location.origin + url); return; } catch (e) {} }
          var a = document.createElement('a'); a.href = url; a.style.display = 'none';
          (document.querySelector('ytm-app') || document.body).appendChild(a);
          a.click(); setTimeout(function () { a.remove(); }, 500);
          if (!/^\/(watch|shorts\/)/.test(url)) closeNotifs();
        });
        box.appendChild(it);
      });
    };
    var loadMore = function () {
      if (!npCont || npBusy || !NP) return;
      npBusy = true;
      var c = npCont; npCont = null;
      var p = c.menu ? yt('notification/get_notification_menu', { ctoken: c.menu }, 'WEB') : yt('browse', { continuation: c.browse }, npMode === 'MWEB' ? 'MWEB' : 'WEB');
      p.then(function (j) {
        var out = parse(j);
        if (NP) addItems(out.items, NP.querySelector('.gnp-list'));
        npCont = out.cont; npBusy = false;
      }).catch(function () { npBusy = false; });
    };
    var closeNotifs = function () { if (NP) { NP.remove(); NP = null; document.documentElement.classList.remove('garbi-npon'); try { B.npOpen(false); } catch (e) {} } markTab(); };
    window.__garbiNotifs = function () { openNotifs(); };
    window.__garbiCloseNotifs = function () { var was = !!NP; closeNotifs(); return was; };
    /* página recién cargada: aquí no hay panel de avisos abierto. Si la app creía que sí (se recargó la página con el
       panel abierto), se le dice que no, o se quedaría con la barra de «Notificaciones» puesta en todas las páginas */
    try { if (top) B.npOpen(false); } catch (e) {}
    var BELL_ON = 'M10 20h4c0 1.1-.9 2-2 2s-2-.9-2-2zm10-2.65V19H4v-1.65l2-1.88v-5.15C6 7.4 7.56 5.1 10 4.34v-.38c0-1.42 1.49-2.5 2.99-1.76.65.32 1.01 1.03 1.01 1.76v.39c2.44.75 4 3.06 4 5.98v5.15l2 1.87z';
    var HOME_OFF = 'M12 4.44l7 6.09V20h-4v-6H9v6H5v-9.47l7-6.09M12 3.11 4 10.07V21h6v-6h4v6h6V10.07l-8-6.96z';
    var SUBS_OFF = 'M10 18v-6l5 3-5 3zm7-15H7v1h10V3zm3 3H4v1h16V6zm2 3H2v12h20V9zM3 10h18v10H3V10z';
    var svgIco = function (d, cls) {
      var box = document.createElement('span'); box.className = cls;
      box.style.cssText = 'display:block;width:24px;height:24px;margin:0 auto;color:inherit';
      var sv = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
      sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', '24'); sv.setAttribute('height', '24');
      sv.style.cssText = 'display:block;width:24px;height:24px;fill:currentColor';
      var pa = document.createElementNS('http://www.w3.org/2000/svg', 'path'); pa.setAttribute('d', d);
      sv.appendChild(pa); box.appendChild(sv); return box;
    };
    /* con el panel de notificaciones abierto, la campana es la pestaña marcada y las demás salen como no seleccionadas */
    var markTab = function () {
      var bar = document.querySelector('ytm-pivot-bar-renderer'); if (!bar) return;
      var nt = bar.querySelector('.garbi-notif');
      if (nt) {
        var t = nt.querySelector('[role="tab"]');
        if (t && t.getAttribute('aria-selected') !== (NP ? 'true' : 'false')) t.setAttribute('aria-selected', NP ? 'true' : 'false');
        var p = nt.querySelector('svg path'); var want = NP ? BELL_ON : BELL;
        if (p && p.getAttribute('d') !== want) p.setAttribute('d', want);
        nt.style.color = NP ? window.__garbiLC('#f1f1f1') : '';
      }
      document.documentElement.classList.toggle('garbi-np-on', !!NP);
      [].slice.call(bar.querySelectorAll(':scope > ytm-pivot-bar-item-renderer:not(.garbi-notif)')).forEach(function (it) {
        var tab = it.querySelector('[role="tab"]');
        var sel = tab && tab.getAttribute('aria-selected') === 'true';
        var txt = (it.innerText || '').trim().toLowerCase();
        var d = it.querySelector('.pivot-w2w') || txt.indexOf('inicio') === 0 ? HOME_OFF : (it.querySelector('.pivot-subs') || txt.indexOf('suscrip') === 0 ? SUBS_OFF : null);
        var mine = it.querySelector('.garbi-off-ico');
        /* YouTube tiene dos iconos por pestaña (relleno = seleccionada, contorno = no seleccionada) y deja uno oculto:
           con el panel abierto se intercambian, así sale exactamente su icono de contorno */
        if (mine) mine.remove();
        var icos = [].slice.call(it.querySelectorAll('c3-icon, yt-icon')).filter(function (x) { return !x.parentElement.closest('c3-icon, yt-icon'); });
        var swap = !!(NP && sel && icos.length === 2);
        if (swap) {
          var vis = icos.filter(function (x) { return !x.classList.contains('garbi-ico-show') && (x.classList.contains('garbi-ico-hid') || getComputedStyle(x).display !== 'none'); })[0];
          var other = icos[0] === vis ? icos[1] : icos[0];
          if (vis && other) {
            if (!vis.classList.contains('garbi-ico-hid')) {
              var disp = getComputedStyle(vis).display;
              other.style.setProperty('display', disp === 'none' ? 'inline-flex' : disp, 'important');
              other.classList.add('garbi-ico-show');
              vis.classList.add('garbi-ico-hid');
            }
          }
        } else {
          [].slice.call(it.querySelectorAll('.garbi-ico-hid')).forEach(function (x) { x.classList.remove('garbi-ico-hid'); });
          [].slice.call(it.querySelectorAll('.garbi-ico-show')).forEach(function (x) { x.classList.remove('garbi-ico-show'); x.style.removeProperty('display'); });
        }
        it.style.color = NP ? window.__garbiLC('#aaa') : '';
        if (tab) { tab.style.color = NP ? window.__garbiLC('#aaa') : ''; tab.style.opacity = ''; }
      });
    };
    var openNotifs = function () {
      if (NP) { NP.scrollTop = 0; return; }
      npStyle();
      NP = document.createElement('div'); NP.id = 'garbi-np';
      var h = document.createElement('h1'); h.textContent = __garbiT('Notificaciones'); NP.appendChild(h);
      var list = document.createElement('div'); list.className = 'gnp-list'; NP.appendChild(list);
      var sp = document.createElement('div'); sp.className = 'gnp-sp'; NP.appendChild(sp);
      document.body.appendChild(NP);
      document.documentElement.classList.add('garbi-npon');
      if (!document.getElementById('garbi-npfix')) {
        var fx = document.createElement('style'); fx.id = 'garbi-npfix';
        fx.textContent = 'html.garbi-npon,html.garbi-npon body{overflow:hidden!important;overscroll-behavior:none!important}'
          + '#garbi-np{overscroll-behavior:contain!important}html.garbi-nt #garbi-np>h1{display:none!important}';
        (document.head || document.documentElement).appendChild(fx);
      }
      try { B.npOpen(true); } catch (e) {}
      layoutNp(); markTab();
      try { history.pushState({ garbiNp: 1 }, ''); } catch (e) {}
      NP.addEventListener('scroll', function () { if (NP && NP.scrollTop + NP.clientHeight > NP.scrollHeight - 600) loadMore(); });
      loadInbox('');
    };
    var loadInbox = function (params) {
      if (!NP) return;
      var list = NP.querySelector('.gnp-list');
      while (list.firstChild) list.removeChild(list.firstChild);
      var old = NP.querySelector('.gnp-msg'); if (old) old.remove();
      var olddg = NP.querySelector('.gnp-dg'); if (olddg) olddg.remove();
      var sp = NP.querySelector('.gnp-sp');
      if (!sp) { sp = document.createElement('div'); sp.className = 'gnp-sp'; NP.appendChild(sp); }
      npCont = null;
      fetchFirst(params).then(function (r) {
        sp.remove();
        if (!NP) return;
        npMode = r.mode;
        var out = r.out;
        /* filtros (Todas · Comentarios · Menciones) si YouTube los da */
        var chipsBox = NP.querySelector('.gnp-chips');
        if (out.chips.length && !chipsBox) {
          chipsBox = document.createElement('div'); chipsBox.className = 'gnp-chips';
          NP.insertBefore(chipsBox, list);
        }
        if (chipsBox) {
          while (chipsBox.firstChild) chipsBox.removeChild(chipsBox.firstChild);
          out.chips.forEach(function (c, ci) {
            var el = document.createElement('div');
            var on = params ? c.params === params : (c.sel || ci === 0 && !out.chips.some(function (z) { return z.sel; }));
            el.className = 'gnp-chip' + (on ? ' on' : ''); el.textContent = c.text;
            el.addEventListener('click', function () { if (!on) { npParams = c.params; loadInbox(c.params); } });
            chipsBox.appendChild(el);
          });
        }
        if (!hasItems(out)) {
          var e = document.createElement('div'); e.className = 'gnp-msg'; e.textContent = __garbiT('No tienes notificaciones.');
          var dg = document.createElement('div'); dg.className = 'gnp-dg'; dg.style.cssText = window.__garbiLC('font-size:10px;color:#555;padding:0 24px;word-break:break-all');
          dg.textContent = 'info ' + (r.diag || '');
          NP.appendChild(e); NP.appendChild(dg); return;
        }
        /* sin filtros de YouTube: Todas · Comentarios · Menciones, y por días (Hoy · Esta semana · Anteriores) */
        if (!out.chips.length) {
          var lc = NP.querySelector('.gnp-chips');
          if (!lc) { lc = document.createElement('div'); lc.className = 'gnp-chips'; NP.insertBefore(lc, list); }
          var kinds = [['all', __garbiT('Todas')], ['com', __garbiT('Comentarios')], ['men', __garbiT('Menciones')]];
          var cur = window.__garbiNpKind || 'all';
          var draw = function () {
            while (lc.firstChild) lc.removeChild(lc.firstChild);
            kinds.forEach(function (k) {
              var c = document.createElement('div'); c.className = 'gnp-chip' + (k[0] === cur ? ' on' : ''); c.textContent = k[1];
              c.addEventListener('click', function () { if (k[0] !== cur) { cur = window.__garbiNpKind = k[0]; draw(); fill(); NP.scrollTop = 0; } });
              lc.appendChild(c);
            });
          };
          var msgOf = function (n) { return txt(n.shortMessage) || ''; };
          var section = function (n) {
            var t = (txt(n.sentTimeText) || '').toLowerCase(), m = /(\d+)/.exec(t), v = m ? +m[1] : 1;
            /* «Importante»: sin leer y de hace poco (como en la app, arriba del todo) */
            if (!n.read && /segundo|minuto|hora|second|minute|hour/.test(t) && n.__imp) return __garbiT('Importante');
            if (/segundo|minuto|hora|second|minute|hour/.test(t)) return __garbiT('Hoy');
            if (/día|dia|day/.test(t) && v < 7) return __garbiT('Esta semana');
            return __garbiT('Anteriores');
          };
          var fill = function () {
            while (list.firstChild) list.removeChild(list.firstChild);
            var e0 = NP.querySelector('.gnp-msg'); if (e0) e0.remove();
            var its = out.items.filter(function (n) {
              if (n.__title) return false;
              var m = msgOf(n);
              if (cur === 'com') return /coment|respond|mencion|me gusta|corazón|corazon|repl|comment|like|j.aime|cœur|mention|répon|回复|जवाब|erantzu|commentaire|评论|टिप्पणी|iruzkin|赞|提及|पसंद|उल्लेख|gustatzen|aipa/i.test(m);
              if (cur === 'men') return /mencion|mention/i.test(m);
              return true;
            });
            if (!its.length) {
              var em = document.createElement('div'); em.className = 'gnp-msg';
              em.style.cssText = 'padding-top:120px';
              var at = document.createElement('div'); at.textContent = '@'; at.style.cssText = window.__garbiLC('font-size:96px;color:#3f3f3f;line-height:1;margin-bottom:24px');
              em.appendChild(at); em.appendChild(document.createTextNode(cur === 'men' ? __garbiT('Todavía no hay menciones') : __garbiT('Todavía no hay notificaciones aquí')));
              NP.appendChild(em); return;
            }
            var grouped = [], last = '';
            // hasta 3 avisos sin leer de hoy van a «Importante»
            var nimp = 0;
            its.forEach(function (n) { n.__imp = false; if (!n.read && nimp < 3 && /segundo|minuto|hora|second|minute|hour/.test((txt(n.sentTimeText) || '').toLowerCase())) { n.__imp = true; nimp++; } });
            var ordered = its.filter(function (n) { return n.__imp; }).concat(its.filter(function (n) { return !n.__imp; }));
            ordered.forEach(function (n) { var sct = section(n); if (sct !== last) { grouped.push({ __title: sct }); last = sct; } grouped.push(n); });
            addItems(grouped, list);
          };
          draw(); fill();
          npCont = cur === 'all' ? out.cont : null;
          return;
        }
        addItems(out.items, list); npCont = out.cont;
      }).catch(function (err) {
        sp.remove();
        if (!NP) return;
        var e = document.createElement('div'); e.className = 'gnp-msg';
        e.textContent = err === 'nologin' ? __garbiT('Inicia sesión en tu cuenta de YouTxuf (en «Tú») para ver tus notificaciones.') : __garbiT('No se han podido cargar las notificaciones. Inténtalo de nuevo en un momento.');
        NP.appendChild(e);
      });
    };
    window.addEventListener('popstate', function () { if (NP) closeNotifs(); });
    /* el botón de campana: se atiende antes que YouTube, que si no lo trata como «Suscripciones» */
    var npDown = null, npOpenedAt = 0;
    ['touchstart', 'touchend', 'pointerdown', 'pointerup', 'mousedown', 'mouseup', 'click'].forEach(function (ev) {
      window.addEventListener(ev, function (e) {
        var t = e.target && e.target.closest && e.target.closest('.garbi-notif');
        if (!t) return;
        e.stopImmediatePropagation();          /* YouTube no se entera del toque */
        if (ev === 'pointerdown') npDown = { x: e.clientX, y: e.clientY };
        if (ev === 'pointerup') {
          if (!npDown || Math.abs(e.clientX - npDown.x) + Math.abs(e.clientY - npDown.y) < 24) { npOpenedAt = Date.now(); openNotifs(); }
          npDown = null;
        }
        if (ev === 'click') {
          e.preventDefault();
          if (Date.now() - npOpenedAt > 800) openNotifs();   /* por si el móvil no manda pointerup */
        }
      }, true);
    });
    window.addEventListener('resize', layoutNp);
    document.addEventListener('click', function (e) {
      if (!NP) return;
      var it = e.target.closest && e.target.closest('ytm-pivot-bar-item-renderer');
      if (it && !it.classList.contains('garbi-notif')) closeNotifs();
    }, true);
    var fixBar = function () {
      try {
      var bar = document.querySelector('ytm-pivot-bar-renderer');
      if (!bar) return;
      var items = [].slice.call(bar.querySelectorAll(':scope > ytm-pivot-bar-item-renderer'));
      var find = function (cls, txt) {
        for (var i = 0; i < items.length; i++) {
          var it = items[i];
          if (it.classList.contains('garbi-notif')) continue;
          if (it.querySelector('.' + cls)) return it;
          var t = (it.innerText || '').trim().toLowerCase();
          if (txt && t.indexOf(txt) === 0) return it;
        }
        return null;
      };
      var home = find('pivot-w2w', 'inicio'), shortsIt = find('pivot-shorts', 'shorts'), subs = find('pivot-subs', 'suscrip'),
          you = find('pivot-you', 'tú');
      /* barra: Inicio · Suscripciones · Notificaciones (sin Shorts ni Tú; Tú solo si no hay sesión, para poder entrar) */
      var hide = function (el, on) { if (el) { if (on) el.style.setProperty('display', 'none', 'important'); else el.style.removeProperty('display'); } };
      /* barra: Inicio · Suscripciones · Notificaciones · Tú (sin Shorts) */
      hide(shortsIt, true);
      hide(you, false);
      if (subs) subs.style.removeProperty('display');
      var src = subs || home;
      var notif = bar.querySelector(':scope > .garbi-notif');
      if (!notif && src) {
        notif = src.cloneNode(true);
        notif.classList.add('garbi-notif');
        notif.style.removeProperty('display');
        var tab = notif.querySelector('[role="tab"]');
        if (tab) { tab.className = 'pivot-bar-item-tab garbi-notif-tab'; tab.setAttribute('aria-selected', 'false'); }
        var allIc = notif.querySelectorAll('c3-icon, yt-icon');
        var oldIc = allIc[0];
        for (var ri = 1; ri < allIc.length; ri++) allIc[ri].remove();
        var bellBox = document.createElement('span');
        bellBox.style.cssText = 'display:block;width:24px;height:24px;margin:0 auto;color:inherit';
        var bsvg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        bsvg.setAttribute('viewBox', '0 0 24 24'); bsvg.setAttribute('width', '24'); bsvg.setAttribute('height', '24');
        bsvg.style.cssText = 'display:block;width:24px;height:24px;fill:currentColor';
        var bp = document.createElementNS('http://www.w3.org/2000/svg', 'path');
        bp.setAttribute('d', BELL);
        bsvg.appendChild(bp); bellBox.appendChild(bsvg);
        if (oldIc && oldIc.parentNode) oldIc.parentNode.replaceChild(bellBox, oldIc);
        else if (tab) tab.insertBefore(bellBox, tab.firstChild);
        var walker = document.createTreeWalker(notif, NodeFilter.SHOW_TEXT, null);
        var tn, done = false;
        while ((tn = walker.nextNode())) { if (tn.nodeValue.trim()) { tn.nodeValue = done ? '' : __garbiT('Notificaciones'); done = true; } }
      }
      var after = subs || home;
      if (after && notif && after.nextElementSibling !== notif) bar.insertBefore(notif, after.nextElementSibling);
      markTab();
      if (location.pathname.indexOf('/feed/notifications') === 0) location.replace('/');
      } catch (e) {}
    };
    setInterval(fixBar, 500);
    /* página «Tú»: acceso a las descargas de la app */
    setInterval(function () {
      var onYou = /^\/feed\/(you|library|account)/.test(location.pathname) || /^\/@?me$/.test(location.pathname);
      var ex = document.getElementById('garbi-dlrow');
      if (document.documentElement.classList.contains('garbi-youpg') || /SAPISID=/.test(document.cookie)) onYou = false;
      if (!onYou) { if (ex) ex.remove(); return; }
      if (ex && document.body.contains(ex)) return;
      var host = document.querySelector('ytm-browse ytm-section-list-renderer, ytm-browse .page-container, ytm-browse, #app');
      if (!host) return;
      var box = document.createElement('div'); box.id = 'garbi-dlrow';
      function mk(d, title, sub, fn) {
        var row = document.createElement('div');
        row.style.cssText = window.__garbiLC('display:flex;align-items:center;gap:20px;padding:14px 16px;margin:8px 12px;border-radius:12px;background:#272727;color:#f1f1f1;font:500 15px Roboto,Arial,sans-serif;-webkit-tap-highlight-color:transparent');
        var sv = document.createElementNS('http://www.w3.org/2000/svg', 'svg'); sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', '24'); sv.setAttribute('height', '24'); sv.style.fill = '#f1f1f1';
        var pa = document.createElementNS('http://www.w3.org/2000/svg', 'path'); pa.setAttribute('d', d); sv.appendChild(pa);
        var tx = document.createElement('div'); tx.style.flex = '1';
        var t1 = document.createElement('div'); t1.textContent = title;
        var t2 = document.createElement('div'); t2.textContent = sub; t2.style.cssText = window.__garbiLC('font-weight:400;font-size:12.5px;color:#aaa;margin-top:2px');
        tx.appendChild(t1); tx.appendChild(t2);
        row.appendChild(sv); row.appendChild(tx);
        row.addEventListener('click', function (e) { e.preventDefault(); e.stopPropagation(); try { fn(); } catch (x) {} }, true);
        box.appendChild(row);
      }
      mk('M17 18v1H6v-1h11zm-.5-6.6-.7-.7-3.8 3.7V4h-1v10.4l-3.8-3.8-.7.7 5 5 5-4.9z', __garbiT('Descargas'), __garbiT('Vídeos y música descargados con la app'), function () { B.openDownloads(); });
      mk('M12 9.5A2.5 2.5 0 1 0 12 14.5 2.5 2.5 0 0 0 12 9.5zm0 4a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm8.1-2.3-1.6-1.2.2-1.9-1.9-.4-.9-1.7-1.8.7L12.6 5h-1.2l-1.5 1.5-1.8-.7-.9 1.7-1.9.4.2 1.9-1.6 1.2v1.6l1.6 1.2-.2 1.9 1.9.4.9 1.7 1.8-.7 1.5 1.5h1.2l1.5-1.5 1.8.7.9-1.7 1.9-.4-.2-1.9 1.6-1.2zm-1 .9-1.5 1.1.2 1.8-1.5.3-.8 1.5-1.7-.6L12.4 18h-.8l-1.4-1.4-1.7.6-.8-1.5-1.5-.3.2-1.8-1.5-1.1v-.6l1.5-1.1-.2-1.8 1.5-.3.8-1.5 1.7.6L11.6 6h.8l1.4 1.4 1.7-.6.8 1.5 1.5.3-.2 1.8 1.5 1.1z', __garbiT('Ajustes de la app'), __garbiT('Calidad, patrocinios, «No me gusta», avisos…'), function () { B.openAppSettings(); });
      host.insertBefore(box, host.firstChild);
    }, 600);

    /* mantener pulsado el logo de YouTube de arriba: elegir la animación de entrada */
    (function () {
      var lt = 0, fired = false, sx = 0, sy = 0;
      var isLogo = function (el) { return el && el.closest && el.closest('ytm-home-logo, .mobile-topbar-logo, .mobile-topbar-header-endpoint, ytm-mobile-topbar-renderer a[href="/"]'); };
      window.addEventListener('pointerdown', function (e) {
        if (!isLogo(e.target)) return;
        fired = false; sx = e.clientX; sy = e.clientY;
        clearTimeout(lt);
        lt = setTimeout(function () { fired = true; try { B.splashMenu(); } catch (x) {} }, 600);
      }, true);
      window.addEventListener('pointermove', function (e) { if (Math.abs(e.clientX - sx) + Math.abs(e.clientY - sy) > 12) clearTimeout(lt); }, true);
      window.addEventListener('pointerup', function () { clearTimeout(lt); }, true);
      window.addEventListener('pointercancel', function () { clearTimeout(lt); }, true);
      window.addEventListener('click', function (e) { if (fired && isLogo(e.target)) { e.preventDefault(); e.stopPropagation(); fired = false; } }, true);
      window.addEventListener('contextmenu', function (e) { if (isLogo(e.target)) e.preventDefault(); }, true);
    })();

    /* filtros de búsqueda (solo en la página de resultados) */
    (function () {
      var SVGNS = 'http://www.w3.org/2000/svg';
      var TYPES = [[__garbiT('Todo'), 0], [__garbiT('Vídeos'), 1], [__garbiT('Canales'), 2], [__garbiT('Listas de reproducción'), 3], [__garbiT('Películas'), 4]];
      var DURS = [[__garbiT('Cualquiera'), 0], [__garbiT('Menos de 3 minutos'), 4], [__garbiT('De 3 a 20 minutos'), 5], [__garbiT('Más de 20 minutos'), 2]];
      var DATES = [[__garbiT('Cualquier momento'), 0], [__garbiT('Última hora'), 1], [__garbiT('Hoy'), 2], [__garbiT('Esta semana'), 3], [__garbiT('Este mes'), 4], [__garbiT('Este año'), 5]];
      var SORTS = [[__garbiT('Relevancia'), 0], [__garbiT('Fecha de subida'), 2], [__garbiT('Número de visualizaciones'), 3], [__garbiT('Valoración'), 1]];
      var FEATS = [[__garbiT('En directo'), 8], ['4K', 14], ['HD', 4], [__garbiT('Subtítulos'), 5], ['Creative Commons', 6], ['360°', 15], ['VR180', 26], ['3D', 7], ['HDR', 25], [__garbiT('Ubicación'), 23], [__garbiT('Comprado'), 9]];

      /* ---- parámetro sp (protobuf en base64) */
      var varint = function (n, out) { while (n > 127) { out.push((n & 127) | 128); n >>>= 7; } out.push(n); };
      var encode = function (st) {
        var f = [];
        var put = function (field, v) { if (v) { varint(field << 3, f); varint(v, f); } };
        put(1, st.date); put(2, st.type); put(3, st.dur);
        FEATS.forEach(function (x) { if (st.feats[x[1]]) put(x[1], 1); });
        var out = [];
        if (st.sort) { varint(1 << 3, out); varint(st.sort, out); }
        if (f.length) { out.push(0x12); varint(f.length, out); out = out.concat(f); }
        if (!out.length) return '';
        var bin = ''; out.forEach(function (b) { bin += String.fromCharCode(b); });
        return btoa(bin);
      };
      var decode = function (sp) {
        var st = { type: 0, dur: 0, date: 0, sort: 0, feats: {} };
        try {
          var b = atob(decodeURIComponent(sp || '')), a = [];
          for (var i = 0; i < b.length; i++) a.push(b.charCodeAt(i));
          var rd = function (arr, pos) { var r = 0, sh = 0, c; do { c = arr[pos.i++]; r |= (c & 127) << sh; sh += 7; } while (c & 128); return r; };
          var walk = function (arr, cb) { var pos = { i: 0 }; while (pos.i < arr.length) { var tag = rd(arr, pos), fn = tag >>> 3, wt = tag & 7; if (wt === 0) cb(fn, rd(arr, pos)); else if (wt === 2) { var l = rd(arr, pos); cb(fn, arr.slice(pos.i, pos.i + l)); pos.i += l; } else break; } };
          walk(a, function (fn, v) {
            if (fn === 1 && typeof v === 'number') st.sort = v;
            if (fn === 2 && typeof v !== 'number') walk(v, function (g, w) {
              if (typeof w !== 'number') return;
              if (g === 1) st.date = w; else if (g === 2) st.type = w; else if (g === 3) st.dur = w; else st.feats[g] = !!w;
            });
          });
        } catch (e) {}
        return st;
      };

      var params = function () { var u = new URL(location.href); return { q: u.searchParams.get('search_query') || '', sp: u.searchParams.get('sp') || '' }; };
      var svgIcon = function (d, size) {
        var sv = document.createElementNS(SVGNS, 'svg'); sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', size); sv.setAttribute('height', size);
        sv.style.cssText = 'display:block;fill:currentColor';
        var p = document.createElementNS(SVGNS, 'path'); p.setAttribute('d', d); sv.appendChild(p); return sv;
      };
      var TUNE = 'M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z';
      var CHEV = 'M7.41 8.59 12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z';

      var css = function () {
        if (document.getElementById('garbi-sf-css')) return;
        var st = document.createElement('style'); st.id = 'garbi-sf-css';
        st.textContent = '#garbi-sf-btn{width:40px;height:40px;flex:0 0 40px;border-radius:50%;border:0;background:transparent;color:#f1f1f1;display:flex;align-items:center;justify-content:center;margin:0 2px;padding:0;-webkit-tap-highlight-color:transparent}'
          + '#garbi-sf-btn:active{background:rgba(255,255,255,.12)}#garbi-sf-btn.on{color:#3ea6ff}'
          + '#garbi-sf{position:fixed;inset:0;z-index:2147483000;background:rgba(0,0,0,.6);display:flex;align-items:center;justify-content:center;opacity:0;transition:opacity .15s;font-family:Roboto,"YouTube Sans",Arial,sans-serif;-webkit-tap-highlight-color:transparent}'
          + '#garbi-sf.show{opacity:1}'
          + '#garbi-sf .c{width:calc(100% - 86px);max-width:420px;max-height:88vh;overflow:auto;background:#000;border-radius:2px;box-sizing:border-box;color:#f1f1f1;box-shadow:0 8px 24px rgba(0,0,0,.6)}'
          + '#garbi-sf .in{padding:9px 24px 0 24px}'
          + '#garbi-sf h2{font-size:17px;line-height:22px;margin-top:18px!important;font-weight:500;margin:0 0 12px;letter-spacing:0;padding-top:0}'
          + '#garbi-sf .r{display:flex;align-items:center;min-height:46px;position:relative}'
          + '#garbi-sf .l{flex:0 0 96px;color:#aaa;font-size:12px;line-height:15px;padding-right:14px;box-sizing:border-box}'
          + '#garbi-sf .v{flex:1;min-width:0;font-size:13px;line-height:20px;display:flex;align-items:center;justify-content:space-between;color:#f1f1f1}'
          + '#garbi-sf .v span{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}#garbi-sf .v svg{flex:0 0 18px;margin:0 4px 0 2px}'
          + '#garbi-sf .ft{color:#aaa;font-size:12px;line-height:16px;margin:26px 0 13px}'
          + '#garbi-sf .chips{display:flex;flex-wrap:wrap;gap:7px 8px}'
          + '#garbi-sf .chip{box-sizing:border-box;height:31px;line-height:29px;border:1px solid #3ea6ff;background:#1b2a3d;color:#3ea6ff;border-radius:16px;padding:0 12px;font-size:12px;font-weight:500;white-space:nowrap}'
          + '#garbi-sf .chip.sel{background:#3ea6ff;color:#0f0f0f}'
          + '#garbi-sf .hr{height:1px;background:#e8e8e8;margin-top:32px}'
          + '#garbi-sf .bt{display:flex;justify-content:flex-end;align-items:center;gap:34px;padding:0 21px;height:69px}'
          + '#garbi-sf .bt div{color:#3ea6ff;font-size:12.5px;font-weight:500;padding:10px 0}#garbi-sf .bt div:active{opacity:.6}'
          + '#garbi-sf-dd{position:fixed;z-index:2147483001;background:#282828;border-radius:12px;padding:8px 0;min-width:180px;max-width:calc(100% - 32px);box-shadow:0 4px 18px rgba(0,0,0,.55);opacity:0;transform:scale(.96);transform-origin:top right;transition:opacity .12s,transform .12s;font-family:Roboto,Arial,sans-serif}'
          + '#garbi-sf-dd.show{opacity:1;transform:none}'
          + '#garbi-sf-dd div{color:#f1f1f1;font-size:14px;padding:0 18px;height:40px;line-height:40px;white-space:nowrap;display:flex;align-items:center;gap:14px}'
          + '#garbi-sf-dd div:active{background:rgba(255,255,255,.1)}#garbi-sf-dd svg{flex:0 0 20px}';
        document.head.appendChild(st);
      };
      var CHEVO = function () {
        var sv = document.createElementNS(SVGNS, 'svg'); sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', 18); sv.setAttribute('height', 18);
        sv.style.cssText = window.__garbiLC('display:block;fill:none;stroke:#f1f1f1;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round');
        var p = document.createElementNS(SVGNS, 'path'); p.setAttribute('d', 'M5 8.5l7 7 7-7'); sv.appendChild(p); return sv;
      };
      var dropdown = function (anchor, opts, cur, done) {
        var old = document.getElementById('garbi-sf-dd'); if (old) old.remove();
        var dd = document.createElement('div'); dd.id = 'garbi-sf-dd';
        opts.forEach(function (op) {
          var it = document.createElement('div');
          var ck = document.createElementNS(SVGNS, 'svg'); ck.setAttribute('viewBox', '0 0 24 24'); ck.setAttribute('width', 20); ck.setAttribute('height', 20);
          ck.style.cssText = window.__garbiLC('display:block;fill:none;stroke:#f1f1f1;stroke-width:2;stroke-linecap:round;stroke-linejoin:round;visibility:' + (op[1] === cur ? 'visible' : 'hidden'));
          var cp = document.createElementNS(SVGNS, 'path'); cp.setAttribute('d', 'M5 12.5l4.5 4.5L19 7.5'); ck.appendChild(cp);
          it.appendChild(ck);
          var tx = document.createElement('span'); tx.textContent = op[0]; it.appendChild(tx);
          it.addEventListener('click', function (e) { e.stopPropagation(); done(op); shut(); });
          dd.appendChild(it);
        });
        var shut = function () { dd.classList.remove('show'); setTimeout(function () { dd.remove(); }, 130); document.removeEventListener('click', outside, true); };
        var outside = function (e) { if (!dd.contains(e.target)) { e.stopPropagation(); e.preventDefault(); shut(); } };
        document.body.appendChild(dd);
        var r = anchor.getBoundingClientRect(), h = dd.offsetHeight, w = dd.offsetWidth;
        var top = r.bottom + 2; if (top + h > innerHeight - 8) top = Math.max(8, r.top - h - 2);
        dd.style.top = top + 'px'; dd.style.left = Math.max(16, Math.min(innerWidth - w - 16, r.right - w)) + 'px';
        requestAnimationFrame(function () { dd.classList.add('show'); });
        setTimeout(function () { document.addEventListener('click', outside, true); }, 0);
      };

      var close = function () {
        var dd0 = document.getElementById('garbi-sf-dd'); if (dd0) dd0.remove();
        var o = document.getElementById('garbi-sf'); if (!o) return;
        o.classList.remove('show'); setTimeout(function () { o.remove(); }, 170);
      };

      var open = function () {
        css(); close();
        var pr = params(), st = decode(pr.sp);
        var o = document.createElement('div'); o.id = 'garbi-sf';
        o.addEventListener('click', function (e) { if (e.target === o) close(); });
        var c = document.createElement('div'); c.className = 'c'; o.appendChild(c);
        var inn = document.createElement('div'); inn.className = 'in'; c.appendChild(inn);
        var h = document.createElement('h2'); h.textContent = __garbiT('Filtros de búsqueda'); inn.appendChild(h);
        var sel = function (label, opts, key) {
          var r = document.createElement('div'); r.className = 'r';
          var l = document.createElement('div'); l.className = 'l'; l.textContent = label; r.appendChild(l);
          var v = document.createElement('div'); v.className = 'v';
          var t = document.createElement('span'); v.appendChild(t); v.appendChild(CHEVO()); r.appendChild(v);
          var cur = opts.filter(function (op) { return op[1] === st[key]; })[0] || opts[0];
          t.textContent = cur[0];
          v.addEventListener('click', function (e) {
            e.stopPropagation();
            dropdown(v, opts, st[key], function (op) { st[key] = op[1]; t.textContent = op[0]; });
          });
          inn.appendChild(r);
        };
        sel(__garbiT('Tipo'), TYPES, 'type');
        sel(__garbiT('Duración'), DURS, 'dur');
        sel(__garbiT('Fecha de subida'), DATES, 'date');
        sel(__garbiT('Prioridad'), SORTS, 'sort');
        var ft = document.createElement('div'); ft.className = 'ft'; ft.textContent = __garbiT('Características'); inn.appendChild(ft);
        var ch = document.createElement('div'); ch.className = 'chips'; inn.appendChild(ch);
        FEATS.forEach(function (f) {
          var b = document.createElement('div'); b.className = 'chip' + (st.feats[f[1]] ? ' sel' : ''); b.textContent = f[0];
          b.addEventListener('click', function () { st.feats[f[1]] = !st.feats[f[1]]; b.classList.toggle('sel', !!st.feats[f[1]]); });
          ch.appendChild(b);
        });
        var hr = document.createElement('div'); hr.className = 'hr'; c.appendChild(hr);
        var bt = document.createElement('div'); bt.className = 'bt'; c.appendChild(bt);
        var cancel = document.createElement('div'); cancel.textContent = __garbiT('Cancelar'); cancel.addEventListener('click', close); bt.appendChild(cancel);
        var ok = document.createElement('div'); ok.textContent = __garbiT('Aplicar'); bt.appendChild(ok);
        ok.addEventListener('click', function () {
          var sp = encode(st);
          close();
          if (sp === pr.sp) return;
          location.href = '/results?search_query=' + encodeURIComponent(pr.q) + (sp ? '&sp=' + encodeURIComponent(sp) : '');
        });
        document.body.appendChild(o);
        requestAnimationFrame(function () { o.classList.add('show'); });
      };
      window.__garbiSearchFilters = open;

      /* el botón de filtros que YouTube pone dentro de la caja de búsqueda abre nuestro recuadro
         (en vez de su fila de desplegables «Todo / Cualquier momento») */
      var isFilterBtn = function (el) {
        var b = el && el.closest && el.closest('button, [role="button"], a');
        if (!b || b.closest('#garbi-sf')) return null;
        var lab = (b.getAttribute('aria-label') || b.getAttribute('title') || '').toLowerCase();
        if (/filtro|filter/.test(lab)) return b;
        if (b.closest('ytm-searchbox, .ytSearchboxComponentHost, .searchbox-input-wrapper, .mobile-topbar-header-content') && b.querySelector('svg') && /filtro|filter/.test((b.outerHTML || '').slice(0, 600).toLowerCase())) return b;
        return null;
      };
      var swallow = function (e) {
        if (location.pathname !== '/results') return;
        var b = isFilterBtn(e.target);
        if (!b) return;
        e.preventDefault(); e.stopPropagation(); e.stopImmediatePropagation();
        if (e.type === 'click') open();
      };
      ['click', 'pointerdown', 'mousedown'].forEach(function (ev) { window.addEventListener(ev, swallow, true); });
      /* si aun así YouTube saca su fila de desplegables, se oculta */
      setInterval(function () {
        var old = document.getElementById('garbi-sf-btn'); if (old) old.remove();
        if (location.pathname !== '/results') { if (document.getElementById('garbi-sf')) close(); return; }
        /* barra «Acerca de estos resultados» fuera */
        var tw = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null), tn;
        while ((tn = tw.nextNode())) {
          if (!/^\s*(acerca de estos resultados|about these results)\s*$/i.test(tn.nodeValue)) continue;
          var el = tn.parentElement, best = null;
          for (var up = 0; el && up < 8 && el !== document.body; up++, el = el.parentElement) {
            var rr = el.getBoundingClientRect();
            if (rr.height > 0 && rr.height < 140) best = el; else if (rr.height >= 140) break;
          }
          if (best && best.style.display !== 'none') best.style.setProperty('display', 'none', 'important');
        }
        [].slice.call(document.querySelectorAll('ytm-search-filter-chip-bar-renderer, ytm-search-sub-menu-renderer, .search-filter-chip-bar, ytm-search-header-renderer select')).forEach(function (x) {
          var row = x.tagName === 'SELECT' ? (x.closest('ytm-search-header-renderer') || x.parentElement) : x;
          if (row && row.style.display !== 'none') row.style.setProperty('display', 'none', 'important');
        });
      }, 400);
    })();

    /* tirar hacia abajo en Inicio (arriba del todo) para recargar y ver contenido nuevo */
    (function () {
      var ptr = null, ico = null, sy = 0, sx = 0, pulling = false, dist = 0, busy = false, armed = false;
      var TH = 90, MAX = 150;
      var mk = function () {
        if (ptr) return;
        var st = document.createElement('style');
        st.textContent = '#garbi-ptr{position:fixed;left:50%;top:0;width:40px;height:40px;margin-left:-20px;border-radius:50%;background:#282828;'
          + 'box-shadow:0 2px 6px rgba(0,0,0,.5);z-index:2147483000;display:flex;align-items:center;justify-content:center;pointer-events:none;opacity:0;'
          + 'transform:translateY(-50px)}#garbi-ptr svg{width:24px;height:24px}#garbi-ptr.spin svg{animation:garbiPtr .8s linear infinite}'
          + '@keyframes garbiPtr{to{transform:rotate(360deg)}}';
        document.head.appendChild(st);
        ptr = document.createElement('div'); ptr.id = 'garbi-ptr';
        var sv = document.createElementNS('http://www.w3.org/2000/svg', 'svg'); sv.setAttribute('viewBox', '0 0 24 24');
        var c = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
        c.setAttribute('cx', '12'); c.setAttribute('cy', '12'); c.setAttribute('r', '8'); c.setAttribute('fill', 'none');
        c.setAttribute('stroke', window.__garbiLC('#f1f1f1')); c.setAttribute('stroke-width', '2.5'); c.setAttribute('stroke-linecap', 'round');
        c.setAttribute('stroke-dasharray', '38 60');
        sv.appendChild(c); ptr.appendChild(sv); ico = sv;
        document.body.appendChild(ptr);
      };
      var top0 = function () { var se = document.scrollingElement || document.documentElement; return (se.scrollTop || window.scrollY || 0) <= 0; };
      var onHome = function () { return location.pathname === '/' && !NP; };
      var show = function (d) {
        mk();
        var k = Math.min(d / TH, 1);
        ptr.style.transition = 'none';
        ptr.style.opacity = String(Math.min(1, k * 1.2));
        ptr.style.transform = 'translateY(' + (Math.min(d, MAX) * 0.9 + 60) + 'px)';
        ico.style.transform = 'rotate(' + (d * 2.4) + 'deg)';
        ico.firstChild.setAttribute('stroke-dasharray', (8 + 30 * k) + ' 60');
        ptr.classList.toggle('ready', d >= TH);
      };
      var hide = function () {
        if (!ptr) return;
        ptr.style.transition = 'transform .2s ease, opacity .2s ease';
        ptr.style.opacity = '0'; ptr.style.transform = 'translateY(-50px)';
      };
      window.addEventListener('touchstart', function (e) {
        armed = false; pulling = false; dist = 0;
        if (busy || e.touches.length !== 1 || !onHome() || !top0()) return;
        sy = e.touches[0].clientY; sx = e.touches[0].clientX; armed = true;
      }, { passive: true, capture: true });
      window.addEventListener('touchmove', function (e) {
        if (!armed || busy) return;
        var dy = e.touches[0].clientY - sy, dx = e.touches[0].clientX - sx;
        if (!pulling) {
          if (Math.abs(dx) > 12 && Math.abs(dx) > Math.abs(dy)) { armed = false; return; }   /* deslizamiento horizontal (chips, carruseles) */
          if (dy < -4 || !top0()) { armed = false; return; }
          if (dy > 10) pulling = true; else return;
        }
        dist = Math.max(0, (dy - 10) * 0.6);
        show(dist);
        if (e.cancelable) e.preventDefault();
      }, { passive: false, capture: true });
      var end = function () {
        if (!pulling) { armed = false; return; }
        pulling = false; armed = false;
        if (dist >= TH) {
          busy = true;
          ptr.style.transition = 'transform .2s ease';
          ptr.style.transform = 'translateY(' + (TH * 0.9 + 60) + 'px)';
          ico.firstChild.setAttribute('stroke-dasharray', '38 60');
          ptr.classList.add('spin');
          try { B.homeReload(); setTimeout(function () { busy = false; hide(); ptr.classList.remove('spin'); }, 400); } catch (e2) { location.reload(); }
        } else hide();
      };
      /* contenido nuevo de Inicio cargado: se avisa para quitar la pantalla negra */
      var rdy = setInterval(function () {
        if (location.pathname !== '/') return;
        if (document.querySelector('ytm-rich-item-renderer img[src], ytm-shorts-lockup-view-model img[src], ytm-video-with-context-renderer img[src]')) {
          clearInterval(rdy); try { B.homeReady(); } catch (e3) {}
        }
      }, 120);
      setTimeout(function () { clearInterval(rdy); try { B.homeReady(); } catch (e3) {} }, 10000);
      window.addEventListener('touchend', end, true);
      window.addEventListener('touchcancel', function () { pulling = false; armed = false; hide(); }, true);
    })();
    document.addEventListener('DOMContentLoaded', fixBar);
  }

  /* ---------- 4b3. Solo comentarios (desde una notificación) ---------- */
  if (cfg && cfg.role === 'comments') {
    (function () {
      /* YouTube reescribe la dirección al cargar y borra nuestros datos (texto del aviso, si es respuesta):
         se guardan al principio */
      /* chat de un directo (los directos no tienen comentarios): solo hay que avisar de que ya está pintado */
      if (location.pathname.indexOf('/live_chat') === 0) {
        /* ancho de móvil y sin zoom: que no se pinte como en un ordenador ni se amplíe sola al escribir */
        var vp = function () {
          if (!document.head) return false;
          var m = document.querySelector('meta[name="viewport"]');
          if (!m) { m = document.createElement('meta'); m.name = 'viewport'; document.head.appendChild(m); }
          m.content = 'width=device-width, initial-scale=1, minimum-scale=1, maximum-scale=1, user-scalable=no';
          var st = document.createElement('style');
          st.textContent = 'html,body{overflow-x:hidden!important;max-width:100vw!important}yt-live-chat-app,yt-live-chat-renderer{min-width:0!important;width:100%!important}' +
            'yt-live-chat-text-message-renderer,yt-live-chat-paid-message-renderer{font-size:14px!important;padding-top:5px!important;padding-bottom:5px!important}' +
            'yt-live-chat-text-input-field-renderer{font-size:16px!important}';     /* con 16 px Android no amplía la página al tocar la caja */
          document.head.appendChild(st);
          return true;
        };
        if (!vp()) { var vpIv = setInterval(function () { if (vp()) clearInterval(vpIv); }, 30); }
        var lcN = 0, lcIv = setInterval(function () {
          lcN++;
          var app = document.querySelector('yt-live-chat-renderer, yt-live-chat-app');
          var ok = app && (document.querySelector('yt-live-chat-item-list-renderer, yt-live-chat-message-renderer, yt-live-chat-text-message-renderer') || lcN > 16);
          if (ok || lcN > 40) { clearInterval(lcIv); document.documentElement.classList.add('garbi-cready'); try { B.commentsReady(); } catch (e) {} }
        }, 250);
        return;
      }
      var Q0 = location.search;
      try {
        var prev = sessionStorage.getItem('garbi_q');
        if (new URLSearchParams(Q0).get('gq') || new URLSearchParams(Q0).get('gr')) sessionStorage.setItem('garbi_q', Q0);
        else if (prev && new URLSearchParams(prev).get('v') === new URLSearchParams(Q0).get('v')) Q0 = prev;
      } catch (e) {}
      var Q = function () { return new URLSearchParams(Q0); };
      var opened = false, tries = 0, lastTry = 0, marked = false, scrolls = 0, lastScroll = 0, lcTries = 0, openedAt = 0, revealed = false;
      /* la tapa negra de la app no se quita hasta que el comentario (o la respuesta) está ya colocado arriba */
      var reveal = function () { if (revealed) return; revealed = true; try { B.commentsReady(); } catch (e) {} };
      var tap = function (el) {
        var r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + Math.min(r.height / 2, 20);
        ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function (t) {
          var E = t.indexOf('pointer') === 0 && window.PointerEvent ? PointerEvent : MouseEvent;
          el.dispatchEvent(new E(t, { bubbles: true, cancelable: true, clientX: x, clientY: y, view: window }));
        });
      };
      /* ---- DIAGNÓSTICO (temporal): qué encuentra la app en el cajón ---- */
      setInterval(function () {
        if (opened && !revealed && Date.now() - openedAt > (Q().get('gr') === '1' ? 6000 : 3500)) reveal();   /* por si no se encuentra: no se hace esperar más */
        /* el vídeo de la página nunca suena */
        var vs = document.querySelectorAll('video');
        for (var i = 0; i < vs.length; i++) { if (!vs[i].paused) vs[i].pause(); vs[i].muted = true; }
        if (!document.body) return;
        var open = document.body.hasAttribute('engagement-panel-open') || !!document.querySelector('ytm-engagement-panel ytm-comment-thread-renderer, ytm-engagement-panel ytm-comment-renderer');
        if (open) {
          if (!opened) { opened = true; openedAt = Date.now(); document.documentElement.classList.add('garbi-cready'); var q0 = Q(); if (!q0.get('gq') && !q0.get('lc')) reveal(); }
          /* el comentario del aviso: se busca por su texto y se sube el primero de la lista
             (si es una respuesta: tu comentario y, justo debajo, esa respuesta) */
          if (!marked) {
            var qs = Q(), gq = qs.get('gq') || '', isReply = qs.get('gr') === '1';
            var norm = function (t) { return (t || '').replace(/[\s  ]+/g, ' ').replace(/[“”«»"'‘’…]/g, '').trim().toLowerCase(); };
            var want = norm(gq).slice(0, 28);
            var TSEL = 'ytm-comment-thread-renderer, [class*="comment-thread"]';
            var CSEL = 'ytm-comment-renderer, ytm-comment-view-model, [class*="comment-renderer"], [class*="comment-view-model"]';
            var panel = document.querySelector('ytm-engagement-panel') || document.body;
            var findText = function () {
              var tw = document.createTreeWalker(panel, NodeFilter.SHOW_TEXT, null), tn2;
              while ((tn2 = tw.nextNode())) {
                var pe = tn2.parentElement;
                if (!pe || (tn2.nodeValue || '').trim().length < 3) continue;
                if (pe.closest('#garbi-np, ytm-comments-entry-point-teaser-renderer, ytm-comments-entry-point-header-renderer, ytm-single-column-watch-next-results-renderer, .watch-below-the-player, .garbi-hl-label, script, style')) continue;
                var blk = pe;
                for (var up = 0; up < 4 && blk && blk !== panel; up++, blk = blk.parentElement) {
                  if (norm(blk.innerText || blk.textContent).indexOf(want) >= 0) return blk;
                  if (blk.matches && (blk.matches(CSEL) || blk.matches(TSEL))) break;
                }
              }
              return null;
            };
            /* tu foto (la del cuadro «Añade un comentario») para reconocer tus comentarios */
            var avKey = function (src) { return (src || '').replace(/=s\d+.*$/, '').replace(/\/s\d+-[^/]*\//, '/'); };
            var me = document.querySelector('ytm-comment-simplebox-renderer img, ytm-engagement-panel [class*="simplebox"] img, ytm-engagement-panel .comment-simplebox img');
            if (!me) {
              /* la foto que está junto a «Añade un comentario…» */
              var ph = [].slice.call(panel.querySelectorAll('button, [role="button"], div, span')).filter(function (x) { return /^Añade un comentario|^Add a comment|^Ajoute[zr]? un commentaire|^添加评论|^टिप्पणी जोड़ें|^Gehitu iruzkin/i.test((x.innerText || '').trim()); })[0];
              for (var pu = ph; pu && pu !== panel && !me; pu = pu.parentElement) me = pu.querySelector('img');
            }
            var meKey = me ? avKey(me.src) : '';
            var mineThreads = function () {
              return [].slice.call(panel.querySelectorAll(TSEL)).filter(function (t) {
                var im = t.querySelector('img'); return meKey && im && avKey(im.src) === meKey;
              });
            };
            /* oculta las otras respuestas y deja un botón «Mostrar más respuestas» para volver a verlas */
            var hideRest = function (keep, list, scope) {
              var hid = [];
              list.forEach(function (x) { if (keep.indexOf(x) < 0 && !keep.some(function (k) { return x.contains(k); }) && x.style.display !== 'none') { x.style.display = 'none'; hid.push(x); } });
              /* los botones propios de YouTube de ese hilo se esconden mientras tanto */
              if (scope) [].slice.call(scope.querySelectorAll('button, [role="button"]')).forEach(function (b) {
                var t = (b.innerText || b.getAttribute('aria-label') || '').trim();
                if (/respuesta|repl|répon|回复|जवाब|erantzu/i.test(t) && !/^(responder|reply|répondre|回复|जवाब दें|erantzun)$/i.test(t) && !keep.some(function (k) { return k.contains(b); }) && b.style.display !== 'none') { b.style.display = 'none'; hid.push(b); }
              });
              if (!hid.length) return;
              var last = keep[keep.length - 1];
              if (!last || !last.parentNode || (last.nextElementSibling && last.nextElementSibling.classList.contains('garbi-more'))) return;
              var mb = document.createElement('div');
              mb.className = 'garbi-more'; mb.setAttribute('role', 'button'); mb.textContent = 'Mostrar más respuestas';
              mb.style.cssText = window.__garbiLC('font-size:15px;font-weight:500;color:#f1f1f1;padding:14px 12px 14px 56px;cursor:pointer;visibility:visible!important;-webkit-tap-highlight-color:transparent');
              mb.addEventListener('click', function (ev) {
                ev.preventDefault(); ev.stopPropagation();
                hid.forEach(function (x) { x.style.display = ''; });
                mb.remove();
              }, true);
              last.parentNode.insertBefore(mb, last.nextSibling);
            };
            var label = function (el, text) {
              if (el.previousElementSibling && el.previousElementSibling.classList.contains('garbi-hl-label')) return;
              var l = document.createElement('div'); l.className = 'garbi-hl-label'; l.textContent = text;
              el.parentNode.insertBefore(l, el);
            };
            /* 1º por el id del comentario (lc): cada comentario enlaza su hora con …&lc=ID */
            var lcv = qs.get('lc') || '', byLc = function (id) {
              if (!id) return null;
              var as = panel.querySelectorAll('a[href*="lc="]');
              for (var ai = 0; ai < as.length; ai++) {
                var m2 = (as[ai].getAttribute('href') || '').match(/[?&]lc=([^&#]+)/);
                if (m2 && decodeURIComponent(m2[1]) === id) return as[ai];
              }
              return null;
            };
            var hit = null;
            /* Lo más rápido: con un aviso de comentario, YouTube ya coloca ese comentario el primero de la lista
               (con su etiqueta «Comentario destacado» / «Respuesta destacada»). Si el primero es ese, no hay nada que buscar. */
            if (lcv) {
              var f0 = panel.querySelector(TSEL);
              if (f0) {
                var cms = [].slice.call(f0.querySelectorAll(CSEL)); if (!cms.length) cms = [f0];
                var bdg = cms.filter(function (c0) { return /(comentario|respuesta) destacad|highlighted (comment|reply)|mise? en avant|精选|हाइलाइट|nabarmendu/i.test((c0.innerText || '').slice(0, 400)); });
                var bdr = bdg.filter(function (c0) { return /respuesta destacad|highlighted reply|réponse mise en avant|精选回复|हाइलाइट किया गया जवाब|erantzun nabarmendu/i.test((c0.innerText || '').slice(0, 400)); });
                if (bdg.length) hit = isReply && bdr.length ? bdr[bdr.length - 1] : bdg[0];
                else if (!isReply && meKey) { var im0 = f0.querySelector('img'); if (im0 && avKey(im0.src) === meKey) hit = cms[0]; }   /* tu comentario, arriba del todo */
              }
            }
            /* YouTube móvil no siempre pone esos enlaces: si no hay ninguno, se busca por el texto */
            if (!hit && lcv && panel.querySelector('a[href*="lc="]')) {
              var pid = lcv.split('.')[0], isRep = lcv.indexOf('.') > 0;
              var pa = byLc(pid), ra = isRep ? byLc(lcv) : null;
              if (isRep && ra) hit = ra;
              else if (!isRep && pa) hit = pa;
              else if (isRep && pa && Date.now() - lastScroll > 250) {
                /* la respuesta aún no está cargada: se abren (y amplían) las respuestas de TU comentario */
                var pth = pa.closest(TSEL);
                var rb = pth ? [].slice.call(pth.querySelectorAll('button, [role="button"]')).filter(function (x) {
                  var t3 = (x.innerText || x.getAttribute('aria-label') || '').trim(); return /respuesta|repl|répon|回复|जवाब|erantzu/i.test(t3) && !/^(responder|reply|répondre|回复|जवाब दें|erantzun)$/i.test(t3);
                }) : [];
                var b3 = rb[rb.length - 1];
                if (b3 && (+(b3.dataset.garbiN || 0)) < 25) { b3.dataset.garbiN = +(b3.dataset.garbiN || 0) + 1; lastScroll = Date.now(); try { tap(b3); } catch (e) { b3.click(); } }
                if (++lcTries < 60) return;
              }
              if (!hit && !pa && ++lcTries < 15) {
                /* tu comentario todavía no ha salido: bajar la lista */
                if (Date.now() - lastScroll > 300) {
                  lastScroll = Date.now();
                  var a0 = panel.querySelector(TSEL), e0 = a0;
                  while (e0 && e0 !== document.body && !(e0.scrollHeight > e0.clientHeight + 10 && /auto|scroll/.test(getComputedStyle(e0).overflowY))) e0 = e0.parentElement;
                  if (e0 && e0 !== document.body) e0.scrollTop += e0.clientHeight * 1.5;
                }
                return;
              }
            }
            if (!hit && want.length >= 6) hit = findText();
            if (hit && isReply && !(hit.closest(CSEL) || hit).closest(TSEL)) {
              /* respuestas abiertas en su propia vista: tu comentario arriba y solo esta respuesta debajo */
              var rc = hit.closest(CSEL) || hit;
              var cs = [].slice.call(panel.querySelectorAll(CSEL)).filter(function (x) { return x.getBoundingClientRect().height > 0 || x === rc; });
              var parentC = cs[0] !== rc ? cs[0] : null;
              if (parentC && parentC.parentNode && rc.parentNode) {
                if (parentC.nextSibling !== rc) parentC.parentNode.insertBefore(rc, parentC.nextSibling);
                hideRest([parentC, rc], cs, null);
              }
              label(rc, __garbiT('Respuesta destacada'));
              rc.classList.add('garbi-mine');
              marked = true;
              try { (parentC || rc).scrollIntoView({ block: 'start' }); } catch (e) {}
              setTimeout(reveal, 120);
              return;
            }
            if (hit) {
              var com = hit.closest(CSEL) || hit;
              var thread = com.closest(TSEL) || com;
              var isTop = !thread.contains(com) || thread === com || thread.querySelector(CSEL) === com;
              /* subir el hilo arriba del todo */
              var first = panel.querySelector(TSEL);
              if (first && first !== thread && first.parentNode) first.parentNode.insertBefore(thread, first);
              if (isTop) {
                label(thread, __garbiT('Comentario destacado'));
                com.classList.add('garbi-mine');
              } else {
                /* respuesta: tu comentario arriba y solo esa respuesta debajo */
                var all = thread.querySelectorAll(CSEL);
                hideRest([all[0], com], [].slice.call(all, 1), thread);
                label(com, __garbiT('Respuesta destacada'));
                com.classList.add('garbi-mine');
              }
              marked = true;
              try { (panel.querySelector('.garbi-hl-label') || thread).scrollIntoView({ block: 'start' }); } catch (e) {}
              var sc0 = thread; while (sc0 && sc0 !== document.body && !(sc0.scrollHeight > sc0.clientHeight + 10 && /auto|scroll/.test(getComputedStyle(sc0).overflowY))) sc0 = sc0.parentElement;
              if (sc0 && sc0 !== document.body) sc0.scrollTop = 0;
              setTimeout(reveal, 120);
            } else if (want.length >= 6) {
              /* respuesta: se abren las respuestas de TUS comentarios (y «Mostrar más respuestas») */
              if (isReply && Date.now() - lastScroll > 250) {
                var ths = mineThreads(), clicked = false, lim = 12;
                /* si no se reconocen tus comentarios, se prueba con todos, de arriba abajo (pocas veces cada uno) */
                if (!ths.length) { ths = [].slice.call(panel.querySelectorAll(TSEL)).slice(0, 25); lim = 2; }
                for (var ti = 0; ti < ths.length && !clicked; ti++) {
                  var bts = ths[ti].querySelectorAll('button, [role="button"]');
                  for (var bi = 0; bi < bts.length; bi++) {
                    var tx = (bts[bi].innerText || bts[bi].getAttribute('aria-label') || '').trim();
                    if (/respuesta|repl|répon|回复|जवाब|erantzu/i.test(tx) && !/^(responder|reply|répondre|回复|जवाब दें|erantzun)$/i.test(tx) && (bts[bi].dataset.garbiN || 0) < lim) {
                      bts[bi].dataset.garbiN = (+(bts[bi].dataset.garbiN || 0) + 1);
                      try { tap(bts[bi]); } catch (e) { try { bts[bi].click(); } catch (x) {} }
                      clicked = true; lastScroll = Date.now(); break;
                    }
                  }
                }
                if (clicked) return;
              }
              if (++scrolls < 30 && Date.now() - lastScroll > 300) {
                /* todavía no ha salido: se baja la lista para que carguen más */
                lastScroll = Date.now();
                var any = panel.querySelector(TSEL) || panel.querySelector(CSEL), el = any;
                while (el && el !== document.body && !(el.scrollHeight > el.clientHeight + 10 && /auto|scroll/.test(getComputedStyle(el).overflowY))) el = el.parentElement;
                if (el && el !== document.body) el.scrollTop += el.clientHeight * 1.5; else window.scrollBy(0, innerHeight * 1.5);
              }
            }
          }
          return;
        }
        if (opened) { try { B.closeComments(); } catch (e) {} opened = false; return; }   /* lo has cerrado tú */
        if (Date.now() - lastTry < 600 || ++tries > 60) return;
        var en = document.querySelector('ytm-comments-entry-point-header-renderer, ytm-comments-entry-point-teaser-renderer, ytm-comment-section-header-renderer');
        if (!en) {
          var cands = document.querySelectorAll('button, [role="button"]');
          for (var j = 0; j < cands.length; j++) if (/^\s*(Comentarios|Comments|Commentaires|评论|टिप्पणियां|Iruzkinak)/.test(cands[j].innerText || cands[j].getAttribute('aria-label') || '')) { en = cands[j]; break; }
        }
        if (!en || en.getBoundingClientRect().height <= 0) return;
        lastTry = Date.now();
        try { tap(en.querySelector('button, [role="button"]') || en); } catch (e) {}
      }, 150);
    })();
  }

  /* ---------- 4b-bis. Comentarios con el diseño «Corazón al lado» ----------
     El «me gusta» pasa a ser un corazón a la derecha con su número; debajo del texto quedan «Responder» y el menú;
     «— Ver N respuestas» alineado con el texto; el comentario del aviso, con una franja roja.
     Solo son estilos: no se mueve ni se cambia nada de la página, así que los toques siguen funcionando igual. */
  if (cfg.yt && top && (cfg.role === 'comments' || cfg.role === 'watch')) (function () {
    var TH = 'ytm-comment-thread-renderer';
    /* estilos escritos sobre la estructura real de la lista de comentarios de YouTube móvil (diciembre de 2026) */
    var CSS5 = "ytm-engagement-panel .engagement-panel-section-list-header{display:flex!important;flex-direction:row!important;flex-wrap:nowrap!important;align-items:center!important;justify-content:flex-start!important;padding:2px 6px 4px 16px!important;min-height:0!important;height:auto!important;margin:0!important;position:relative!important}ytm-engagement-panel .engagement-panel-section-list-header-badge-wrapper{flex:1 1 auto!important;display:flex!important;flex-direction:row!important;flex-wrap:nowrap!important;align-items:center!important;justify-content:flex-start!important;min-width:0!important;min-height:0!important;height:auto!important;width:auto!important;margin:0!important;padding:0!important;position:static!important;transform:none!important;text-align:left!important}ytm-engagement-panel .engagement-panel-section-list-title-and-context-wrapper{flex:0 1 auto!important;display:flex!important;flex-direction:row!important;align-items:baseline!important;justify-content:flex-start!important;gap:8px!important;margin:0!important;padding:0!important;min-height:0!important;height:auto!important;width:auto!important;position:static!important;transform:none!important;text-align:left!important;left:auto!important;right:auto!important;top:auto!important}ytm-engagement-panel .engagement-panel-section-list-header h2{margin:0!important;padding:0!important;position:static!important;text-align:left!important;width:auto!important}ytm-engagement-panel .engagement-panel-section-list-header-title{font-size:17px!important;line-height:22px!important}ytm-engagement-panel .engagement-panel-section-list-header-context{font-size:13px!important;line-height:22px!important;font-weight:400!important;color:#aaa!important}ytm-engagement-panel .engagement-panel-section-list-header .garbi-ci{display:flex!important;align-items:center!important;justify-content:center!important;flex:none!important;width:40px!important;height:40px!important;margin:0 0 0 auto!important;padding:0!important;position:static!important;transform:none!important;top:auto!important}ytm-engagement-panel .engagement-panel-section-list-header-button{margin:0!important;padding:0!important;position:static!important;flex:none!important;align-self:center!important;transform:none!important;top:auto!important;right:auto!important}ytm-engagement-panel ytm-comments-header-renderer{margin:0!important;border:0!important}ytm-engagement-panel .YtmCommentSimpleboxRendererInput:has(>.YtmCommentSimpleboxRendererPlaceholder){border:0!important;background:none!important;padding:0!important;box-shadow:none!important}ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererInput,ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererPlaceholder,ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererInput :not(button):not(button *){border:0!important;outline:0!important;box-shadow:none!important;background:none!important;padding:0!important;border-radius:0!important}ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererInput::before,ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererInput::after,ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererPlaceholder::before,ytm-engagement-panel ytm-comment-simplebox-renderer:not(:has(textarea)) .YtmCommentSimpleboxRendererPlaceholder::after{content:none!important;display:none!important;border:0!important}ytm-engagement-panel .YtmCommentSimpleboxRendererPlaceholder>.YtmCommentSimpleboxRendererReply:focus,ytm-engagement-panel .YtmCommentSimpleboxRendererPlaceholder>.YtmCommentSimpleboxRendererReply:focus-visible{outline:0!important;box-shadow:none!important}ytm-engagement-panel .YtmCommentSimpleboxRendererPlaceholder>.YtmCommentSimpleboxRendererReply{display:block!important;width:100%!important;box-sizing:border-box!important;text-align:left!important;background:#1f1f1f!important;border:0!important;outline:0!important;box-shadow:none!important;border-radius:22px!important;padding:10px 16px!important;margin:0!important;color:#8a8a8a!important;font-size:14.5px!important;line-height:20px!important;white-space:nowrap!important;overflow:hidden!important;text-overflow:ellipsis!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea){display:grid!important;grid-template-columns:auto minmax(0,1fr)!important;column-gap:12px!important;row-gap:8px!important;align-items:start!important;padding:10px 14px!important;margin:0!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput)){display:grid!important;grid-template-columns:auto minmax(0,1fr)!important;column-gap:12px!important;row-gap:8px!important;align-items:start!important;padding:10px 14px!important;margin:0!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea)>ytm-profile-icon{grid-column:1!important;grid-row:1!important;width:36px!important;height:36px!important;margin:0!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput))>ytm-profile-icon{grid-column:1!important;grid-row:1!important;width:36px!important;height:36px!important;margin:0!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea)>ytm-profile-icon img{width:36px!important;height:36px!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput))>ytm-profile-icon img{width:36px!important;height:36px!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea)>.YtmCommentSimpleboxRendererInput{grid-column:2!important;grid-row:1!important;min-width:0!important;width:auto!important;max-width:none!important;margin:0!important;flex:none!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput))>.YtmCommentSimpleboxRendererInput{grid-column:2!important;grid-row:1!important;min-width:0!important;width:auto!important;max-width:none!important;margin:0!important;flex:none!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea)>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput){grid-column:1 / -1!important;grid-row:2!important;min-width:0!important;max-width:100%!important;width:auto!important;margin:0!important;overflow-x:auto!important;justify-self:start!important;position:static!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput))>*:not(ytm-profile-icon):not(.YtmCommentSimpleboxRendererInput){grid-column:1 / -1!important;grid-row:2!important;min-width:0!important;max-width:100%!important;width:auto!important;margin:0!important;overflow-x:auto!important;justify-self:start!important;position:static!important}ytm-engagement-panel ytm-comment-simplebox-renderer.YtmCommentSimpleboxRendererHost:has(textarea) textarea{display:block!important;width:100%!important;max-width:none!important;box-sizing:border-box!important;min-height:44px!important;max-height:150px!important;resize:none!important;margin:0!important;padding:10px 14px!important;background:#1f1f1f!important;border:0!important;border-radius:14px!important;color:#f1f1f1!important;font-size:15px!important;line-height:20px!important;outline:none!important}ytm-engagement-panel .YtmCommentThreadRendererHost{margin:0!important;padding:0!important;border:0!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost{position:relative!important;display:flex!important;align-items:flex-start!important;padding:12px 56px 2px 14px!important;margin:0!important;box-sizing:border-box!important;border:0!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer{flex:none!important;margin:0 12px 0 0!important;padding:0!important;width:36px!important;height:36px!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer ytm-profile-icon,ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer img{width:36px!important;height:36px!important;border-radius:50%!important;margin:0!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererContent{overflow:visible!important;position:static!important;flex:1 1 auto!important;min-width:0!important;display:block!important;text-align:left!important;background:none!important;border:0!important;padding:0!important;margin:0!important;color:inherit!important;font:inherit!important}ytm-engagement-panel .YtmCommentRendererHeader{display:flex!important;align-items:baseline!important;justify-content:flex-start!important;gap:8px!important;margin:0!important;padding:0!important}ytm-engagement-panel .YtmCommentRendererTitle{font-size:13px!important;line-height:17px!important;font-weight:500!important;color:#a8a8a8!important;margin:0!important;min-width:0!important;overflow:hidden!important;text-overflow:ellipsis!important;white-space:nowrap!important}ytm-engagement-panel .YtmCommentRendererPublishedTime{font-size:12px!important;line-height:17px!important;color:#8f8f8f!important;margin:0!important;flex:none!important}ytm-engagement-panel .YtmCommentRendererText{font-size:15px!important;line-height:20px!important;margin:2px 0 0!important;padding:0!important;color:#f1f1f1!important}ytm-engagement-panel .YtmCommentRendererExpand{margin:2px 0 0!important;padding:0!important}ytm-engagement-panel .YtmCommentRendererExpand button{height:auto!important;min-height:0!important;min-width:0!important;padding:2px 0!important;margin:0!important;font-size:13px!important;line-height:18px!important;font-weight:500!important;color:#bdbdbd!important;background:none!important;justify-content:flex-start!important}ytm-engagement-panel .g5-noexp{display:none!important}ytm-engagement-panel .YtmCommentRendererDetails{overflow:visible!important;width:auto!important;position:static!important;display:flex!important;align-items:center!important;justify-content:flex-start!important;gap:14px!important;margin:2px 0 0!important;padding:0!important;min-height:30px!important;height:auto!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons{display:flex!important;align-items:center!important;margin:0!important;padding:0!important;min-width:0!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1){position:absolute!important;right:6px!important;top:10px!important;width:44px!important;flex-direction:column!important;gap:3px!important;padding:4px 0 8px!important;color:#bdbdbd!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1)>c3-icon{display:none!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1)::before{content:\"\";display:block;flex:none;width:22px;height:22px;background:#bdbdbd;-webkit-mask:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='black' stroke-width='1.8' stroke-linejoin='round'%3E%3Cpath d='M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.600-7 10-7 10z'/%3E%3C/svg%3E\") center/contain no-repeat;mask:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='black' stroke-width='1.8' stroke-linejoin='round'%3E%3Cpath d='M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.600-7 10-7 10z'/%3E%3C/svg%3E\") center/contain no-repeat}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1):has(c3-icon[fill-icon=\"true\"])::before{background:#ff0033;-webkit-mask-image:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='black'%3E%3Cpath d='M12 20.500s-7.500-4.700-7.500-10.500a4.500 4.500 0 0 1 7.500-3.200A4.500 4.500 0 0 1 19.500 10c0 5.800-7.500 10.500-7.500 10.500z'/%3E%3C/svg%3E\");mask-image:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='black'%3E%3Cpath d='M12 20.500s-7.500-4.700-7.500-10.500a4.500 4.500 0 0 1 7.500-3.200A4.500 4.500 0 0 1 19.500 10c0 5.800-7.500 10.500-7.500 10.500z'/%3E%3C/svg%3E\")}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1) .YtmCommentRendererCount{font-size:11.5px!important;line-height:14px!important;margin:0!important;padding:0!important;color:#bdbdbd!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1):has(c3-icon[fill-icon=\"true\"]) .YtmCommentRendererCount{color:#ff5c7a!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(2){display:none!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(3){font-size:0!important;line-height:0!important;padding:5px 0!important;width:auto!important;min-width:max-content!important;max-width:none!important;height:auto!important;overflow:visible!important;flex:none!important;flex-direction:row!important;justify-content:flex-start!important;text-indent:0!important;position:static!important;transform:none!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(3)>*{display:none!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(3)::before{content:\"Responder\";display:block;flex:none;white-space:nowrap;font-size:12.5px;line-height:18px;font-weight:500;color:#bdbdbd;margin:0;text-indent:0}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererMenu{margin:0 0 0 auto!important;padding:4px!important;opacity:.6!important;transform:scale(.8)!important;position:static!important}ytm-engagement-panel ytm-comment-replies-renderer{display:block!important;margin:0!important;padding:0!important}ytm-engagement-panel ytm-comment-replies-renderer>.YtmContinuationItemRendererHost{display:block!important;margin:0!important;padding:0!important;min-height:0!important;height:auto!important}ytm-engagement-panel ytm-comment-replies-renderer .YtmContinuationItemRendererButton{display:block!important;margin:0!important;padding:0!important;height:0!important;min-height:0!important;overflow:hidden!important;opacity:0!important;pointer-events:none!important}ytm-engagement-panel .garbi-more{display:none!important}ytm-engagement-panel ytm-comment-thread-renderer.g5-has>ytm-comment-renderer .YtmCommentRendererDetails::after{content:attr(data-g5n);order:1;display:block;flex:none;box-sizing:border-box;min-width:18px;height:20px;line-height:20px;padding-left:23px;margin-left:6px;font-size:12.5px;font-weight:500;color:#bdbdbd;background:url(\"data:image/svg+xml,%3Csvg xmlns=%27http://www.w3.org/2000/svg%27 viewBox=%270 0 24 24%27 fill=%27none%27 stroke=%27%239a9a9a%27 stroke-width=%271.8%27 stroke-linejoin=%27round%27 stroke-linecap=%27round%27%3E%3Cpath d=%27M4 5.5h16v11H10.5L6 20v-3.500H4z%27/%3E%3Cpath d=%27M8 9.500h8M8 12.500h5%27/%3E%3C/svg%3E\") left center/18px 18px no-repeat}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererMenu{order:2!important}@keyframes g5fi{from{opacity:0}}bottom-sheet-container>ytw-scrim{animation:g5fi .22s ease-out}bottom-sheet-container,bottom-sheet-container *,ytw-scrim,ytw-scrim *,#dialog-container,#dialog-container *{-webkit-tap-highlight-color:transparent!important}ytw-scrim button,ytw-scrim button:focus,ytw-scrim button:active,ytw-scrim:focus,ytw-scrim:active{outline:0!important;box-shadow:none!important}ytm-engagement-panel ytm-comment-thread-renderer.g5-closed ytm-comment-replies-renderer{display:none!important}ytm-engagement-panel ytm-comment-replies-renderer .YtmContinuationItemRendererButton>button{display:flex!important;align-items:center!important;justify-content:flex-start!important;width:auto!important;height:auto!important;min-height:0!important;margin:0!important;padding:4px 14px 12px 62px!important;font-size:13px!important;line-height:18px!important;font-weight:500!important;color:#bdbdbd!important;background:none!important;border:0!important;border-radius:0!important}ytm-engagement-panel ytm-comment-replies-renderer .YtmContinuationItemRendererButton>button::before{content:\"—\";margin-right:8px}ytm-engagement-panel ytm-comment-replies-renderer .YtmContinuationItemRendererButton>button>div{margin:0!important;padding:0!important}ytm-engagement-panel .garbi-more{color:#bdbdbd!important;font-size:13px!important;line-height:18px!important;font-weight:500!important;padding:4px 14px 12px 62px!important;margin:0!important;text-align:left!important}ytm-engagement-panel .garbi-more::before{content:\"—\";margin-right:8px}ytm-engagement-panel ytm-comment-replies-renderer ytm-comment-renderer.YtmCommentRendererHost{padding-left:62px!important;padding-top:8px!important}ytm-engagement-panel ytm-comment-replies-renderer ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer,ytm-engagement-panel ytm-comment-replies-renderer ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer ytm-profile-icon,ytm-engagement-panel ytm-comment-replies-renderer ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererIconContainer img{width:26px!important;height:26px!important}ytm-engagement-panel,ytm-engagement-panel *{-webkit-tap-highlight-color:transparent!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererContent{outline:none!important;-webkit-user-select:none!important;user-select:none!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererContent:focus,ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererContent:focus-visible,ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost>.YtmCommentRendererContent:active{outline:none!important;background:none!important;box-shadow:none!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost yt-touch-feedback-shape{display:none!important}ytm-engagement-panel .YtmCommentRendererTitle[is-owner=\"true\"]{color:#0f0f0f!important;padding:1px 8px!important;border-radius:10px!important}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1).g5-on::before{background:#ff0033;-webkit-mask-image:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='black'%3E%3Cpath d='M12 20.500s-7.500-4.700-7.500-10.500a4.500 4.500 0 0 1 7.500-3.200A4.500 4.500 0 0 1 19.500 10c0 5.800-7.500 10.500-7.500 10.500z'/%3E%3C/svg%3E\");mask-image:url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='black'%3E%3Cpath d='M12 20.500s-7.500-4.700-7.500-10.500a4.500 4.500 0 0 1 7.500-3.200A4.500 4.500 0 0 1 19.500 10c0 5.800-7.500 10.500-7.500 10.500z'/%3E%3C/svg%3E\")}ytm-engagement-panel .YtmCommentRendererDetails>.YtmCommentRendererIcons:nth-of-type(1).g5-on .YtmCommentRendererCount{color:#ff5c7a!important}html.g5-auto ytm-bottom-sheet-renderer,html.g5-auto bottom-sheet-container,html.g5-auto .bottom-sheet-container,html.g5-auto [class*=\"BottomSheet\"],html.g5-auto [class*=\"bottom-sheet\"],html.g5-auto ytm-menu-popup-renderer,html.g5-auto [class*=\"MenuPopup\"],html.g5-auto .g5-sheet{opacity:0!important;transition:none!important;animation:none!important}html.g5-auto ytw-scrim,html.g5-auto [class*=\"Scrim\"],html.g5-auto [class*=\"scrim\"],html.g5-auto [class*=\"overlay-backdrop\"],html.g5-auto c3-overlay{opacity:0!important;background:transparent!important;transition:none!important;animation:none!important}ytm-engagement-panel ytm-comment-renderer.YtmCommentRendererHost.garbi-mine{background:linear-gradient(90deg,rgba(255,0,51,.17),rgba(255,0,51,0) 85%)!important;border-left:3px solid #ff0033!important;border-radius:0!important;margin:4px 0!important;padding-left:11px!important;padding-bottom:4px!important}ytm-engagement-panel ytm-comment-replies-renderer ytm-comment-renderer.YtmCommentRendererHost.garbi-mine{padding-left:59px!important}ytm-engagement-panel .garbi-hl-label{font-size:11.5px!important;font-weight:500!important;color:#ff5c7a!important;padding:8px 14px 2px!important}";
    /* cuadro de responder: abajo y a todo el ancho, para que el teclado no lo tape */
    var CSSR = "#dialog-container.dialog-container:has(textarea.YtmCommentReplyDialogRendererInput){align-items:flex-end!important;justify-content:center!important;left:0!important;right:0!important;width:auto!important;max-width:none!important;margin:0!important;padding:0 8px 8px!important;box-sizing:border-box!important}#dialog-container.dialog-container:has(textarea.YtmCommentReplyDialogRendererInput)>dialog{flex:1 1 auto!important;width:auto!important;max-width:none!important;min-width:0!important;margin:0!important;border-radius:18px!important;max-height:calc(100% - 16px)!important}#dialog-container.dialog-container:has(textarea.YtmCommentReplyDialogRendererInput) dialog-layout{width:100%!important;max-width:none!important;box-sizing:border-box!important}textarea.YtmCommentReplyDialogRendererInput{display:block!important;width:100%!important;max-width:none!important;box-sizing:border-box!important;height:76px!important;min-height:56px!important;max-height:120px!important;resize:none!important;margin:0!important;padding:10px 14px!important;background:#1f1f1f!important;border:0!important;border-radius:14px!important;color:#f1f1f1!important;font-size:15px!important;line-height:20px!important;outline:none!important}";
    if (cfg.c5) (function put() {
      var par = document.head || document.documentElement;
      if (!par) { setTimeout(put, 30); return; }
      if (document.getElementById('garbi-c5')) return;
      var st = document.createElement('style'); st.id = 'garbi-c5';
      var all5 = (CSS5 + CSSR).split('content:"Responder"').join('content:"' + __garbiT('Responder').replace(/["\\]/g, '') + '"');
      st.textContent = window.__garbiLC ? window.__garbiLC(all5) : all5;
      par.appendChild(st);
    })();

    /* Para YouTube el comentario entero es un botón que abre un menú (Responder · Me gusta · No me gusta · Denunciar):
       los iconos no se pueden tocar por separado. Al tocar el corazón o «Responder», la app deja que se abra ese menú,
       sin que se vea, y pulsa por ti la opción que toca. Si no la encuentra, el menú se muestra como siempre. */
    if (cfg.c5) (function () {
      var busy = false;
      function txt(e) { return (e.innerText || e.textContent || '').replace(/\s+/g, ' ').trim(); }
      function findItem(re, not, com) {
        var els = document.querySelectorAll('button, [role="menuitem"], [role="button"], [role="option"], ytm-menu-service-item-renderer, ytm-menu-navigation-item-renderer, ytm-menu-item, a');
        var best = null;
        for (var i = 0; i < els.length; i++) {
          var e = els[i]; if (com && com.contains(e)) continue;
          if (e.closest('ytm-comment-thread-renderer, ytm-comment-simplebox-renderer, .engagement-panel-section-list-header')) continue;
          var t = txt(e); if (!t || t.length > 40 || !re.test(t) || (not && not.test(t))) continue;
          var r = e.getBoundingClientRect(); if (r.height < 8 || r.width < 20) continue;
          if (!best || e.contains(best) === false && best.contains(e)) best = e;      /* el más interior que sea «pulsable» */
        }
        return best;
      }
      function press(el) {
        var r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2;
        ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function (n) {
          var E = n.indexOf('pointer') === 0 && window.PointerEvent ? PointerEvent : MouseEvent;
          el.dispatchEvent(new E(n, { bubbles: true, cancelable: true, clientX: x, clientY: y, view: window }));
        });
      }
      /* Menús de abajo: la tarjeta sube deslizándose al abrirse y baja al cerrarse tocando fuera.
         Se anima la tarjeta misma (la caja que se ve), no su envoltorio: animar el envoltorio la dejaba por debajo
         del fondo oscuro y el menú salía oscurecido. Sin «fill»: al acabar no queda nada puesto. */
      function sheetBox(bc) {
        var c = bc.querySelector('[class*="BottomSheetLayoutBottomSheetContent"], [class*="bottom-sheet-content"], [role="menuitem"], button.menu-item-button');
        if (!c) { var bs = bc.querySelectorAll('button'); for (var i = 0; i < bs.length; i++) if (!bs[i].closest('ytw-scrim') && bs[i].getBoundingClientRect().height > 8) { c = bs[i]; break; } }
        if (!c || c.closest('ytw-scrim')) return null;
        var el = c, best = null;
        for (var n = 0; el && el !== bc && n < 12; n++, el = el.parentElement) {
          var r = el.getBoundingClientRect();
          if (r.height < 20 || r.height > innerHeight - 6) break;      /* envoltorio vacío o de pantalla entera: ya no es la tarjeta */
          best = el;
        }
        return best;
      }
      function openBc() {
        var all = document.querySelectorAll('bottom-sheet-container');
        for (var i = 0; i < all.length; i++) { try { if (getComputedStyle(all[i]).display !== 'none' && all[i].querySelector('ytw-scrim')) return all[i]; } catch (x) {} }
        return null;
      }
      var wasOpen = false;
      var onSheet = function () {
        var now = document.body && document.body.hasAttribute('bottom-sheet-open');
        if (now === wasOpen) return; wasOpen = now;
        if (!now || document.documentElement.classList.contains('g5-auto')) return;
        var tries = 0, go = function () {
          var bc = openBc(), sh = bc && sheetBox(bc);
          if (!sh) { if (++tries < 6) requestAnimationFrame(go); return; }
          try {
            var d = Math.max(60, innerHeight - sh.getBoundingClientRect().top + 12);
            sh.animate([{ transform: 'translateY(' + d + 'px)' }, { transform: 'translateY(0)' }], { duration: 240, easing: 'cubic-bezier(.2,.8,.2,1)' });
          } catch (x) {}
        };
        go();
      };
      try { new MutationObserver(onSheet).observe(document.body, { attributes: true, attributeFilter: ['bottom-sheet-open'] }); } catch (x) {}
      window.addEventListener('click', function (e) {
        if (!e.isTrusted || !e.target || !e.target.closest) return;
        var sc = e.target.closest('bottom-sheet-container>ytw-scrim'); if (!sc) return;
        var bc = sc.parentElement, tg = e.target;
        e.stopImmediatePropagation(); e.preventDefault();
        if (bc.__g5out) return;
        bc.__g5out = true;
        var an = [], sh = sheetBox(bc);
        try {
          if (sh) an.push(sh.animate([{ transform: 'translateY(0)' }, { transform: 'translateY(' + Math.max(60, innerHeight - sh.getBoundingClientRect().top + 12) + 'px)' }], { duration: 170, easing: 'cubic-bezier(.4,0,1,1)', fill: 'forwards' }));
          an.push(sc.animate([{ opacity: getComputedStyle(sc).opacity }, { opacity: 0 }], { duration: 170, easing: 'ease-in', fill: 'forwards' }));
        } catch (x) {}
        setTimeout(function () {
          try { press(tg); } catch (x) {}
          setTimeout(function () {
            var open = false; try { open = getComputedStyle(bc).display !== 'none' && bc.getBoundingClientRect().height > 0 && document.body.hasAttribute('bottom-sheet-open'); } catch (x) {}
            if (open && /bottom-sheet/.test(location.hash)) { try { history.back(); } catch (x) {} }
            setTimeout(function () { an.forEach(function (a) { try { a.cancel(); } catch (x) {} }); bc.__g5out = false; }, open ? 200 : 0);
          }, 260);
        }, 165);
      }, true);

      /* ¿hay respuestas ya a la vista en ese hilo? */
      function shown(rr) {
        var cs = rr.querySelectorAll('ytm-comment-renderer');
        for (var i = 0; i < cs.length; i++) if (cs[i].getBoundingClientRect().height > 4) return true;
        return false;
      }
      /* pulsa el botón escondido de «más respuestas» del hilo (el de la app, si lo hay, o el de YouTube) */
      function more(th) {
        var gm = th.querySelector('.garbi-more'); if (gm) { gm.click(); return true; }
        var mbs = th.querySelectorAll('ytm-comment-replies-renderer .YtmContinuationItemRendererButton>button');
        for (var mi = 0; mi < mbs.length; mi++) if (mbs[mi].style.display !== 'none') { press(mbs[mi]); return true; }
        return false;
      }
      var lastMore = 0;
      setInterval(function () {
        var ths = document.querySelectorAll('ytm-engagement-panel ytm-comment-thread-renderer');
        for (var i = 0; i < ths.length; i++) {
          var th = ths[i], rr = th.querySelector('ytm-comment-replies-renderer');
          var det = th.querySelector(':scope>ytm-comment-renderer .YtmCommentRendererDetails'); if (!det) continue;
          /* el pictograma: solo si el comentario tiene respuestas; con su número, si YouTube lo da */
          var ics = det.querySelectorAll(':scope>.YtmCommentRendererIcons'), n = ics.length > 2 ? (ics[2].textContent || '').replace(/\s+/g, ' ').trim() : '';
          if (!/[1-9]/.test(n) || n.length > 8) n = '';
          var has = !!(rr && rr.querySelector('ytm-comment-renderer, .YtmContinuationItemRendererButton, .garbi-more')) || !!n;
          if (th.classList.contains('g5-has') !== has) th.classList.toggle('g5-has', has);
          if (det.getAttribute('data-g5n') !== n) det.setAttribute('data-g5n', n);
          /* hilo abierto: las respuestas siguientes se cargan solas al llegar al final de las que hay */
          if (rr && th.classList.contains('g5-open') && Date.now() - lastMore > 1200 && shown(rr)) {
            var mb = rr.querySelector('.YtmContinuationItemRendererButton>button');
            if (mb && mb.style.display !== 'none') { var r = mb.getBoundingClientRect(); var nrep = rr.querySelectorAll('ytm-comment-renderer').length; if (th.__g5cnt !== nrep && r.width > 0 && r.top > 0 && r.top < innerHeight + 250) { th.__g5cnt = nrep; lastMore = Date.now(); press(mb); } }
          }
        }
      }, 500);
      window.addEventListener('click', function (e) {
        if (!e.isTrusted || !e.target || !e.target.closest) return;
        var content = e.target.closest('ytm-engagement-panel ytm-comment-renderer .YtmCommentRendererContent'); if (!content) return;
        /* los tres puntos, «Leer más» y los enlaces del texto (minutos, menciones) funcionan como siempre */
        if (e.target.closest('.YtmCommentRendererMenu, .YtmCommentRendererExpand, a[href]')) return;
        var ic = e.target.closest('.YtmCommentRendererDetails>.YtmCommentRendererIcons'), idx = -1;
        if (ic) idx = [].slice.call(ic.parentElement.children).filter(function (x) { return x.classList.contains('YtmCommentRendererIcons'); }).indexOf(ic);
        /* tocar el texto o cualquier otra parte del comentario ya no abre el menú: solo los tres puntos */
        if (busy || (idx !== 0 && idx !== 2)) {
          e.stopImmediatePropagation(); e.preventDefault();
          /* tocar el comentario abre sus respuestas (pulsando el «Mostrar más respuestas» escondido de su hilo);
             volver a tocarlo las recoge, y otra vez las enseña tal cual estaban */
          if (!busy && idx < 0) try {
            var th = content.closest('ytm-comment-thread-renderer');
            var rr = th && th.querySelector('ytm-comment-replies-renderer');
            var isReply = !!(rr && rr.contains(content));
            if (!th) { /* nada */ }
            else if (th.classList.contains('g5-closed')) { if (!isReply) { th.classList.remove('g5-closed'); th.classList.add('g5-open'); } }
            else if (!isReply && rr && shown(rr)) { th.classList.add('g5-closed'); th.classList.remove('g5-open'); }
            else if (!isReply) { th.classList.add('g5-open'); more(th); }
          } catch (x) {}
          return;
        }
        var com = ic.closest('ytm-comment-renderer');
        var re = idx === 0 ? /me gusta|\blike|unlike/i : /^respond|^reply/i, not = idx === 0 ? /^no me gusta|^dislike|^denunci/i : null;      /* «Ya no me gusta» (quitar el me gusta) sí vale; «No me gusta» no */
        var liked = ic.classList.contains('g5-on') || !!ic.querySelector('c3-icon[fill-icon="true"]');
        window.__garbiPressed = '(aún nada)';
        if (idx === 2) { try { window.__garbiReplyProbe(); } catch (x) {} }
        busy = true;
        document.documentElement.classList.add('g5-auto');
        var t0 = Date.now(), done = false;
        var end = function (wait) { setTimeout(function () { document.documentElement.classList.remove('g5-auto'); busy = false; }, wait); };
        var iv = setInterval(function () {
          if (done) return;
          var it = null;
          try {          /* 1.º por el tipo de fila del menú de YouTube: «Responder» es la de navegación y «Me gusta» el primer conmutador */
            var rows = document.querySelectorAll(idx === 0 ? '.bottom-sheet-comment-menu-item ytm-toggle-menu-service-item-renderer, bottom-sheet-layout ytm-toggle-menu-service-item-renderer' : '.bottom-sheet-comment-menu-item ytm-menu-navigation-item-renderer, bottom-sheet-layout ytm-menu-navigation-item-renderer');
            for (var ri = 0; ri < rows.length && !it; ri++) { var rb = rows[ri].getBoundingClientRect(); if (rb.width > 20 && rb.height > 10) it = rows[ri].querySelector('button, a, [role="menuitem"]') || rows[ri]; }
          } catch (x) {}
          if (!it) try { it = findItem(re, not, com); } catch (x) {}
          if (it) {
            done = true; clearInterval(iv);
            try { window.__garbiPressed = (Date.now() - t0) + ' ms → ' + window.__garbiDesc(it); if (cfg.rtest) B.replyLog('LA APP PULSA: ' + window.__garbiPressed + (it.href ? ' href=' + it.href : '')); } catch (x) {}
            try { press(it); } catch (x) {}
            try { window.__garbiHealthRep && __garbiHealthRep('commentMenu', true, ''); } catch (x) {}
            if (idx === 0) ic.classList.toggle('g5-on', !liked);
            end(450);
          } else if (Date.now() - t0 > 1400) { done = true; clearInterval(iv); window.__garbiPressed = 'NO ENCONTRADO en 1,4 s'; try { window.__garbiHealthRep && __garbiHealthRep('commentMenu', false, 'no aparece «' + (idx === 0 ? 'Me gusta' : __garbiT('Responder')) + '» en el menú del comentario'); } catch (x) {} end(0); }     /* no se ha encontrado: se enseña el menú */
        }, 40);
      }, true);
    })();

    /* cuadro flotante para responder a un comentario: se localiza por su campo de texto (no por nombres internos).
       La «tarjeta» es el trozo más pequeño que contiene el campo y sus dos botones (más su marco, si lo tiene). */
    function replyCard() {
      var tas = document.querySelectorAll('textarea');
      for (var i = 0; i < tas.length; i++) {
        var ta = tas[i]; if (ta.closest('ytm-comment-simplebox-renderer')) continue;
        if (!/ReplyDialog/i.test(String(ta.className || '')) && !/respuesta|reply|respond|répon|回复|जवाब|erantzu/i.test((ta.getAttribute('placeholder') || '') + ' ' + (ta.getAttribute('aria-label') || ''))) continue;
        var el = ta.parentElement, n = 0;
        while (el && el !== document.body && n++ < 8 && el.querySelectorAll('button').length < 2) el = el.parentElement;
        if (!el || el === document.body || el.querySelectorAll('button').length > 4 || el.querySelector('ytm-comment-thread-renderer')) return null;
        /* su marco: mientras el padre sea casi del mismo tamaño y no contenga nada más */
        for (var k = 0; k < 3; k++) {
          var p = el.parentElement; if (!p || p === document.body || p.querySelector('ytm-comment-thread-renderer') || p.querySelectorAll('button').length > 4) break;
          var a = el.getBoundingClientRect(), b = p.getBoundingClientRect();
          if (b.width > a.width + 64 || b.height > a.height + 90) break;
          el = p;
        }
        return { card: el, ta: ta };
      }
      return null;
    }
    /* MODO DE PRUEBA del cuadro de responder: al tocar «Responder» se apunta, en tres momentos, cómo está la página
       (tamaños, qué hay en cada punto de la pantalla, estado del cuadro y de su fondo) para averiguar por qué se queda en negro. */
    window.__garbiReplyProbe = function () {
      if (!cfg.rtest) return;
      var shots = window.__garbiShots = [];
      window.__garbiTapAt = Date.now();
      try { B.replyTap(); } catch (e) {}
      var d = function (el) {
        if (!el) return 'NO EXISTE';
        var cs = getComputedStyle(el), r = el.getBoundingClientRect();
        return '<' + el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') + '.' + String(el.className && el.className.baseVal === undefined ? el.className : '').trim().split(/\s+/).slice(0, 4).join('.') + '>'
          + ' pos=' + cs.position + ' disp=' + cs.display + ' vis=' + cs.visibility + ' op=' + cs.opacity + ' z=' + cs.zIndex + ' tf=' + (cs.transform === 'none' ? '-' : cs.transform.slice(0, 40))
          + ' top=' + cs.top + ' bottom=' + cs.bottom + ' bg=' + cs.backgroundColor.replace(/\s/g, '') + ' ov=' + cs.overflowY + ' ai=' + cs.alignItems
          + ' rect=' + Math.round(r.left) + ',' + Math.round(r.top) + ' ' + Math.round(r.width) + 'x' + Math.round(r.height);
      };
      var at = function (x, y) {
        var e = document.elementFromPoint(x, y), out = [];
        for (var n = 0; e && n < 4; n++, e = e.parentElement) out.push(e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + '.' + String(e.className && e.className.baseVal === undefined ? e.className : '').trim().split(/\s+/).slice(0, 2).join('.'));
        return Math.round(x) + ',' + Math.round(y) + ': ' + (out.join(' < ') || 'NADA');
      };
      var shot = function (tag) {
        try {
          var vv = window.visualViewport, W = innerWidth, H = innerHeight, dc = document.getElementById('dialog-container');
          var dg = dc && dc.querySelector('dialog'), ta = document.querySelector('textarea.YtmCommentReplyDialogRendererInput'), sc = dc && dc.querySelector('ytw-scrim');
          var L = ['== ' + tag + ' · ventana ' + W + 'x' + H + ' · visual ' + (vv ? Math.round(vv.width) + 'x' + Math.round(vv.height) + ' off ' + Math.round(vv.offsetTop) + ' page ' + Math.round(vv.pageTop) + ' esc ' + vv.scale : '-')
            + ' · scroll ' + Math.round(scrollX) + ',' + Math.round(scrollY) + ' · html.scrollTop ' + Math.round(document.documentElement.scrollTop) + ' · body.scrollTop ' + Math.round(document.body.scrollTop)];
          L.push('html: ' + document.documentElement.className + ' | ' + d(document.documentElement));
          L.push('body: ' + d(document.body) + ' attrs=' + document.body.getAttributeNames().join(','));
          L.push('panel: ' + d(document.querySelector('ytm-engagement-panel')));
          L.push('panel-fondo: ' + d(document.querySelector('.engagement-panel-section-list-background')));
          L.push('contenedor: ' + d(dc) + (dc ? ' hijos=' + dc.children.length : ''));
          L.push('dialog: ' + d(dg) + (dg ? ' open=' + dg.open + ' modal=' + (dg.matches && dg.matches(':modal')) : ''));
          L.push('campo: ' + d(ta));
          L.push('fondo-oscuro: ' + d(sc));
          L.push('foco: ' + (document.activeElement ? document.activeElement.tagName + '.' + String(document.activeElement.className).slice(0, 50) : '-') + ' · pantalla completa: ' + (document.fullscreenElement ? document.fullscreenElement.tagName : 'no'));
          L.push('puntos → ' + [at(W / 2, 20), at(W / 2, 300), at(W / 2, H / 2), at(W / 2, H - 120), at(W / 2, H - 30), at(20, H - 30)].join(' | '));
          L.push('pulsado por la app: ' + window.__garbiPressed + ' · página ' + document.visibilityState + ' · ' + location.pathname);
          var cnt = function (s) { return document.querySelectorAll(s).length; };
          L.push('cuántos: contenedores ' + cnt('#dialog-container') + ' · dialog ' + cnt('dialog') + ' · campos de respuesta ' + cnt('textarea.YtmCommentReplyDialogRendererInput') + ' · textareas ' + cnt('textarea') + ' · fondos ' + cnt('ytw-scrim') + ' · paneles ' + cnt('ytm-engagement-panel'));
          var sh = document.querySelectorAll('ytm-bottom-sheet-renderer, bottom-sheet-container, .bottom-sheet-container, [class*="BottomSheet"], [class*="bottom-sheet"], ytm-menu-popup-renderer, [class*="MenuPopup"], [class*="Scrim"], [class*="scrim"], c3-overlay, [role=dialog]');
          var sl = []; for (var q = 0; q < sh.length && q < 14; q++) sl.push(d(sh[q]));
          L.push('menús/fondos (' + sh.length + '):\n   ' + sl.join('\n   '));
          /* ¿hay algo invisible por encima? cadena de padres del panel y del cuadro con opacidad/visibilidad raras */
          var odd = [];
          [document.querySelector('ytm-engagement-panel ytm-comment-thread-renderer'), ta, document.getElementById('app')].forEach(function (s0) {
            for (var e = s0; e; e = e.parentElement) { var c = getComputedStyle(e); if (c.opacity !== '1' || c.visibility !== 'visible' || c.display === 'none' || c.filter !== 'none' || c.clipPath !== 'none') odd.push(d(e) + ' filtro=' + c.filter); }
          });
          L.push('padres raros: ' + (odd.length ? '\n   ' + odd.join('\n   ') : 'ninguno'));
          var vd = document.querySelectorAll('video'), vl = []; for (var q2 = 0; q2 < vd.length; q2++) { var vr = vd[q2].getBoundingClientRect(); vl.push(Math.round(vr.left) + ',' + Math.round(vr.top) + ' ' + Math.round(vr.width) + 'x' + Math.round(vr.height) + (vd[q2].paused ? ' pausa' : ' play')); }
          L.push('vídeos: ' + vl.join(' | ') + ' · reproductor: ' + d(document.getElementById('player-container-id')));
          var kids = [].slice.call(document.body.children).filter(function (k) { var r = k.getBoundingClientRect(), cs = getComputedStyle(k); return r.width > 50 && r.height > 50 && cs.display !== 'none' && cs.visibility !== 'hidden'; });
          L.push('hijos visibles de body: ' + kids.slice(0, 14).map(function (k) { var r = k.getBoundingClientRect(), cs = getComputedStyle(k); return k.tagName.toLowerCase() + (k.id ? '#' + k.id : '') + '[' + cs.position + ' z' + cs.zIndex + ' op' + cs.opacity + ' ' + Math.round(r.top) + '+' + Math.round(r.height) + ' ' + cs.backgroundColor.replace(/\s/g, '') + ']'; }).join(' '));
          shots.push(L.join('\n'));
          try { B.replyLog('FOTO ' + L.join('\n')); } catch (e2) {}
        } catch (e) { shots.push('== ' + tag + ' ERROR ' + e); }
      };
      setTimeout(function () { shot('0,3 s'); }, 300);
      setTimeout(function () { shot('1,2 s'); }, 1200);
      setTimeout(function () { shot('2,6 s'); }, 2600);
      window.__garbiReplyState = function () { shot('al pedirlo la app'); return shots.join('\n\n'); };
    };
    /* MODO DE PRUEBA: durante 8 s tras tocar «Responder» se apunta al momento (en la app, no en la página) todo lo que
       pueda sacar a la página de su sitio: toques, envíos de formulario, cambios de página y quién los pide. */
    if (cfg.rtest && top) (function () {
      var on = function () { return window.__garbiTapAt && Date.now() - window.__garbiTapAt < 8000; };
      var log = function (s) { if (!on()) return; try { B.replyLog(s); } catch (e) {} };
      var ds = function (el) { try { return el && el.nodeType === 1 ? window.__garbiDesc(el) + (el.href ? ' href=' + el.href : '') : String(el); } catch (e) { return '?'; } };
      ['click', 'submit', 'touchend'].forEach(function (n) {
        window.addEventListener(n, function (e) { log(n + (e.isTrusted ? ' (dedo)' : ' (programa)') + (e.defaultPrevented ? ' anulado' : '') + ' en ' + ds(e.target)); }, true);
      });
      ['pagehide', 'beforeunload', 'unload'].forEach(function (n) {
        try { window.addEventListener(n, function () { log(n + ' · foco ' + ds(document.activeElement)); }, true); } catch (e) {}
      });
      try {
        if (window.navigation && navigation.addEventListener) navigation.addEventListener('navigate', function (e) {
          var st = ''; try { st = String(new Error().stack || '').split('\n').slice(1, 9).join(' ⟵ ').replace(/https:\/\/[^\s)]*\//g, ''); } catch (x) {}
          log('NAVEGA a ' + (e.destination && e.destination.url) + ' tipo=' + e.navigationType + ' dedo=' + e.userInitiated + ' form=' + !!e.formData + ' mismoDoc=' + (e.destination && e.destination.sameDocument)
            + ' origen=' + (e.sourceElement ? ds(e.sourceElement) : '-') + ' pila: ' + st);
        });
      } catch (e) {}
      try {
        var wo = window.open;
        window.open = function (u) { var st = ''; try { st = String(new Error().stack || '').split('\n').slice(2, 8).join(' ⟵ ').replace(/https:\/\/[^\s)]*\//g, ''); } catch (x) {} log('window.open(' + u + ') pila: ' + st); return wo.apply(this, arguments); };
      } catch (e) {}
    })();
    window.__garbiDesc = function (el) {
      var out = [];
      for (var n = 0, e = el; e && n < 6; n++, e = e.parentElement) out.push(e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + '.' + String(e.className && e.className.baseVal === undefined ? e.className : '').trim().split(/\s+/).slice(0, 3).join('.'));
      var r = el.getBoundingClientRect();
      return '«' + (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 30) + '» ' + Math.round(r.left) + ',' + Math.round(r.top) + ' ' + Math.round(r.width) + 'x' + Math.round(r.height) + ' ' + out.join(' < ');
    };

    /* «Leer más» escondido por YouTube (comentarios cortos) sigue ocupando su hueco: se quita para que no quede un espacio en blanco */
    if (cfg.c5) setInterval(function () {
      try {
        var ex = document.querySelectorAll('ytm-engagement-panel .YtmCommentRendererExpand');
        for (var i = 0; i < ex.length; i++) {
          var e = ex[i], was = e.classList.contains('g5-noexp');
          if (was) e.classList.remove('g5-noexp');
          var cs = getComputedStyle(e), r = e.getBoundingClientRect();
          var hid = cs.visibility === 'hidden' || cs.opacity === '0' || cs.display === 'none' || r.height < 2 || !(e.textContent || '').trim();
          if (hid) e.classList.add('g5-noexp');
        }
      } catch (e2) {}
    }, 700);

    /* diagnóstico: el esqueleto de lo que se ve (etiquetas, clases y rótulos; los textos, recortados), para ajustar el diseño */
    function skeleton(node, maxTh) {
      var c = node.cloneNode(true), i, n;
      var ths = c.querySelectorAll(TH); for (i = maxTh; i < ths.length; i++) ths[i].parentNode.removeChild(ths[i]);
      var sv = c.querySelectorAll('svg, script, style, video'); for (i = 0; i < sv.length; i++) while (sv[i].firstChild) sv[i].removeChild(sv[i].firstChild);
      var all = c.querySelectorAll('*');
      for (i = 0; i < all.length; i++) {
        var at = all[i].attributes;
        for (n = at.length - 1; n >= 0; n--) {
          var nm = at[n].name;
          if (nm === 'src' || nm === 'href' || nm === 'srcset' || nm === 'poster' || (nm.indexOf('data-') === 0 && nm !== 'data-g5')) all[i].removeAttribute(nm);
          else if (at[n].value.length > 70) all[i].setAttribute(nm, at[n].value.slice(0, 70) + '…');
        }
      }
      var tw = document.createTreeWalker(c, NodeFilter.SHOW_TEXT, null), tn;
      while ((tn = tw.nextNode())) { var v = (tn.nodeValue || '').trim(); tn.nodeValue = v.length > 16 ? v.slice(0, 16) + '…' : v; }
      return c.outerHTML.replace(/<!--[\s\S]*?-->/g, '').slice(0, 60000);
    }
    if (cfg.cdump || cfg.sdump) {
      var sent = false, seenAt = 0;
      var iv = setInterval(function () {
        if (sent) return;
        try {
          var node = null, kind = '';
          if (cfg.cdump) {
            var p = document.querySelector('ytm-engagement-panel');
            if (p && p.querySelector(TH)) {
              if (!seenAt) seenAt = Date.now();
              /* se espera a que abras un cuadro de escribir («Añade un comentario…» o «Responder»), como mucho 20 s */
              if (document.querySelector('textarea') || Date.now() - seenAt > 20000) { node = p; kind = 'c'; }
            }
          }
          if (!node && cfg.sdump && location.pathname.indexOf('/shorts') === 0) {
            var o = document.querySelector('ytm-reel-player-overlay-renderer, .reel-player-overlay-actions');
            if (o && o.querySelector('button')) { node = o.closest('shorts-video, ytm-reel-player-renderer, ytm-shorts-player-renderer') || o; kind = 's'; }
          }
          if (!node) return;
          sent = true; clearInterval(iv);
          var k = kind, nd = node;
          setTimeout(function () {
            try {
              var out = skeleton(nd, 2);
              /* si hay abierto un cuadro de escribir fuera de la lista (responder), también: desde su raíz bajo <body> */
              var ta = document.querySelector('textarea');
              if (ta && !nd.contains(ta)) { var r = ta; while (r.parentElement && r.parentElement !== document.body) r = r.parentElement; out = out.slice(0, 40000) + '\n<!-- CUADRO -->\n' + skeleton(r, 0).slice(0, 20000); }
              B.structDump(k, out);
            } catch (e) {}
          }, 1200);
        } catch (e) {}
      }, 500);
    }
  })();


  /* ---------- Shorts: mantener pulsado = 2×, con un segundo dedo = 4× (como en el reproductor de los vídeos) ----------
     Solo pulsando en la imagen: los botones (me gusta, comentarios, compartir, ⋮), los textos con enlace y la barra
     de tiempo hacen lo de siempre. Al soltar vuelve a su velocidad y el toque no pausa el Short. */
  if (cfg.role === 'watch' && top) (function () {
    var timer = 0, on = false, vid = null, rate0 = 1, keep = 0, sx = 0, sy = 0, pill = null, swallow = 0;
    var SKIP = 'button, a[href], [role="button"], [role="slider"], input, textarea, [class*="progress-bar"], [class*="ProgressBar"], [class*="scrubber"], [class*="Scrubber"], ytm-like-button-renderer, ytm-menu-renderer, ytm-bottom-sheet-renderer, bottom-sheet-container, ytm-engagement-panel, [class*="metapanel"], [class*="Metapanel"], [class*="reel-player-header"], .garbi-sdl';
    var videoAt = function (x, y) {
      var vs = document.querySelectorAll('video');
      for (var i = 0; i < vs.length; i++) { var r = vs[i].getBoundingClientRect(); if (r.width > 50 && x >= r.left && x <= r.right && y >= r.top && y <= r.bottom && !vs[i].paused) return vs[i]; }
      return null;
    };
    var showPill = function (txt) {
      if (!pill) {
        pill = document.createElement('div');
        pill.style.cssText = 'position:fixed;top:14px;left:50%;transform:translateX(-50%);z-index:2147483000;background:rgba(0,0,0,.62);color:rgba(255,255,255,.92);font:500 12px/16px Roboto,Arial,sans-serif;letter-spacing:.6px;padding:6px 14px;border-radius:16px;pointer-events:none;transition:opacity .15s';
      }
      pill.textContent = txt;
      if (!pill.isConnected) document.documentElement.appendChild(pill);
      pill.style.opacity = '1';
    };
    var setR = function (r) {
      clearInterval(keep);
      var f = function () { if (vid && Math.abs(vid.playbackRate - r) > 0.01) try { vid.playbackRate = r; } catch (e) {} if (vid && vid.paused) try { vid.play(); } catch (e) {} };
      f(); keep = setInterval(f, 250);
    };
    var stop = function () {
      clearTimeout(timer); timer = 0;
      if (!on) return;
      on = false; clearInterval(keep);
      try { if (vid) vid.playbackRate = rate0; } catch (e) {}
      if (pill) pill.style.opacity = '0';
      swallow = Date.now();            /* el toque que acaba no debe pausar el Short */
    };
    window.addEventListener('touchstart', function (e) {
      if (location.pathname.indexOf('/shorts/') !== 0) return;
      if (on) {
        if (e.touches.length >= 2) { setR(4); showPill('4×  ››››››'); try { navigator.vibrate && navigator.vibrate(12); } catch (x) {} }
        e.preventDefault(); e.stopImmediatePropagation();
        return;
      }
      if (e.touches.length !== 1) { clearTimeout(timer); timer = 0; return; }
      var tch = e.touches[0];
      var v = videoAt(tch.clientX, tch.clientY); if (!v) return;
      /* un botón o un texto: fuera (pero no una capa que tape todo el vídeo, aunque YouTube la haga botón) */
      var sk = e.target && e.target.closest ? e.target.closest(SKIP) : null;
      if (sk) { var kr = sk.getBoundingClientRect(), vr = v.getBoundingClientRect(); if (kr.width < vr.width * 0.8 || kr.height < vr.height * 0.5) return; }
      sx = tch.clientX; sy = tch.clientY;
      clearTimeout(timer);
      timer = setTimeout(function () {
        timer = 0; vid = v; rate0 = v.playbackRate || 1; on = true;
        setR(2); showPill('2×  ›››');
        try { navigator.vibrate && navigator.vibrate(18); } catch (x) {}
      }, 450);
    }, { capture: true, passive: false });
    window.addEventListener('touchmove', function (e) {
      if (on) { e.preventDefault(); e.stopImmediatePropagation(); return; }      /* acelerando: no se pasa de Short */
      if (timer && e.touches[0] && Math.hypot(e.touches[0].clientX - sx, e.touches[0].clientY - sy) > 12) { clearTimeout(timer); timer = 0; }
    }, { capture: true, passive: false });
    var end = function (e) {
      if (on && e.touches && e.touches.length >= 1) { setR(2); showPill('2×  ›››'); e.preventDefault(); e.stopImmediatePropagation(); return; }
      if (on) { e.preventDefault(); e.stopImmediatePropagation(); stop(); return; }
      clearTimeout(timer); timer = 0;
    };
    window.addEventListener('touchend', end, { capture: true, passive: false });
    window.addEventListener('touchcancel', function () { stop(); }, true);
    ['click', 'pointerup', 'mouseup', 'contextmenu'].forEach(function (n) {
      window.addEventListener(n, function (e) { if (on || Date.now() - swallow < 400) { e.preventDefault(); e.stopImmediatePropagation(); } }, true);
    });
    /* cambio de Short o se va la página: fuera */
    setInterval(function () { if (on && (!vid || !vid.isConnected || location.pathname.indexOf('/shorts/') !== 0)) stop(); }, 500);
  })();

  /* ---------- Shorts: «YouTxuf» arriba a la izquierda en lugar del logotipo de YouTube (el mismo de la barra de la app) ---------- */
  if (cfg.role === 'watch' && top) (function () {
    var NS = 'http://www.w3.org/2000/svg', P = [{"d": "M85.99,54.00L85.99,54.84L85.98,55.68L85.97,56.52L85.96,57.36L85.94,58.21L85.91,59.06L85.86,59.91L85.80,60.76L85.74,61.63L85.67,62.49L85.58,63.36L85.50,64.24L85.41,65.13L85.30,66.03L85.17,66.92L85.03,67.83L84.83,68.72L84.59,69.59L84.26,70.43L83.86,71.24L83.37,71.99L82.80,72.69L82.15,73.33L81.43,73.91L80.62,74.40L79.73,74.80L78.77,75.12L77.77,75.35L76.74,75.53L75.72,75.67L74.70,75.77L73.72,75.86L72.78,75.94L71.85,76.00L70.95,76.05L70.09,76.11L69.26,76.16L68.44,76.20L67.64,76.22L66.87,76.25L66.11,76.26L65.38,76.30L64.66,76.32L63.97,76.35L63.28,76.37L62.61,76.39L61.94,76.38L61.29,76.39L60.64,76.40L60.02,76.42L59.39,76.44L58.78,76.47L58.17,76.47L57.57,76.49L56.96,76.49L56.37,76.49L55.77,76.49L55.18,76.49L54.59,76.49L54.00,76.50L53.41,76.49L52.82,76.49L52.23,76.49L51.63,76.49L51.04,76.49L50.43,76.49L49.83,76.49L49.22,76.47L48.61,76.44L47.98,76.42L47.36,76.40L46.72,76.38L46.06,76.38L45.39,76.39L44.72,76.37L44.03,76.35L43.34,76.32L42.62,76.31L41.89,76.27L41.13,76.26L40.35,76.23L39.55,76.21L38.74,76.16L37.91,76.11L37.05,76.05L36.15,76.00L35.22,75.94L34.27,75.87L33.29,75.78L32.27,75.68L31.25,75.54L30.23,75.36L29.22,75.12L28.24,74.82L27.35,74.42L26.52,73.95L25.78,73.38L25.14,72.74L24.58,72.02L24.10,71.26L23.71,70.45L23.40,69.60L23.14,68.73L22.94,67.84L22.79,66.94L22.66,66.04L22.55,65.15L22.46,64.26L22.37,63.38L22.29,62.50L22.23,61.63L22.17,60.77L22.11,59.92L22.08,59.06L22.05,58.21L22.01,57.36L21.99,56.52L21.98,55.68L21.97,54.84L21.97,54.00L21.97,53.16L21.97,52.32L21.98,51.48L22.00,50.63L22.04,49.79L22.07,48.94L22.11,48.08L22.16,47.22L22.22,46.36L22.28,45.49L22.36,44.62L22.45,43.74L22.55,42.85L22.66,41.96L22.79,41.06L22.94,40.16L23.14,39.27L23.38,38.39L23.69,37.54L24.08,36.73L24.56,35.96L25.13,35.26L25.77,34.61L26.51,34.05L27.32,33.56L28.22,33.16L29.18,32.85L30.18,32.60L31.21,32.42L32.24,32.29L33.25,32.18L34.23,32.09L35.20,32.03L36.12,31.96L37.02,31.91L37.89,31.86L38.72,31.81L39.54,31.77L40.33,31.74L41.11,31.70L41.86,31.69L42.60,31.67L43.32,31.65L44.02,31.62L44.71,31.60L45.38,31.57L46.04,31.55L46.69,31.54L47.34,31.54L47.97,31.52L48.59,31.52L49.21,31.51L49.83,31.51L50.43,31.51L51.04,31.51L51.63,31.51L52.23,31.51L52.82,31.51L53.41,31.51L54.00,31.50L54.59,31.51L55.18,31.51L55.77,31.51L56.37,31.51L56.96,31.51L57.57,31.51L58.17,31.51L58.79,31.51L59.40,31.53L60.03,31.54L60.66,31.55L61.30,31.55L61.95,31.57L62.62,31.58L63.29,31.61L63.98,31.63L64.67,31.66L65.40,31.67L66.14,31.69L66.89,31.70L67.67,31.74L68.46,31.77L69.28,31.81L70.11,31.86L70.98,31.91L71.88,31.96L72.80,32.03L73.75,32.11L74.74,32.20L75.74,32.31L76.75,32.45L77.78,32.63L78.79,32.87L79.76,33.18L80.65,33.58L81.48,34.05L82.22,34.62L82.87,35.26L83.43,35.97L83.90,36.74L84.29,37.55L84.60,38.40L84.83,39.28L85.03,40.17L85.19,41.07L85.31,41.97L85.42,42.86L85.52,43.75L85.60,44.63L85.68,45.50L85.75,46.37L85.81,47.23L85.85,48.09L85.90,48.94L85.93,49.79L85.95,50.64L85.97,51.48L86.00,52.32L85.99,53.16Z", "f": ["#FF0000", 1], "s": null, "w": null, "cap": null}, {"d": "M47.6,44.6V76.5H48.5V44.6A0.45,0.45 0,0 0,47.6 44.6Z", "f": ["#000000", 0.149], "s": null, "w": null, "cap": null}, {"d": "M46,43.2V76.5H47.6V43.2A0.8,0.8 0,0 0,46 43.2Z", "f": ["#FFFFFF", 1], "s": null, "w": null, "cap": null}, {"d": "M47.8,44.7L64.2,54.15L47.8,63.6Z", "f": ["#FFFFFF", 1], "s": null, "w": null, "cap": null}, {"d": "M49.1,51.9L56.3,55.9M49.1,55.9L56.3,51.9", "f": null, "s": ["#FF0000", 1], "w": "1.45", "cap": "round"}, {"d": "M52.7,44.2C55.1,44.2 56.6,45.9 56.6,48C56.6,49.4 56,50.3 55.2,50.9V52.3C55.2,52.8 54.8,53.1 54.4,53.1H51C50.6,53.1 50.2,52.8 50.2,52.3V50.9C49.4,50.3 48.8,49.4 48.8,48C48.8,45.9 50.3,44.2 52.7,44.2Z", "f": ["#FF0000", 1], "s": ["#FFFFFF", 1], "w": "0.8", "cap": null}, {"d": "M50.4,48.3a1,1 0,1 0,2,0a1,1 0,1 0,-2,0ZM53,48.3a1,1 0,1 0,2,0a1,1 0,1 0,-2,0Z", "f": ["#FFFFFF", 1], "s": null, "w": null, "cap": null}];
    var mk = function (i) {
      var o = P[i], e = document.createElementNS(NS, 'path');
      e.setAttribute('d', o.d);
      if (o.f) { e.setAttribute('fill', o.f[0]); if (o.f[1] < 1) e.setAttribute('fill-opacity', o.f[1]); } else e.setAttribute('fill', 'none');
      if (o.s) { e.setAttribute('stroke', o.s[0]); e.setAttribute('stroke-width', o.w || 1); if (o.cap) e.setAttribute('stroke-linecap', o.cap); }
      return e;
    };
    var grp = function (tf) { var g = document.createElementNS(NS, 'g'); g.setAttribute('transform', tf); return g; };
    var brand = function () {
      var b = document.createElement('span');
      b.className = 'garbi-brand';
      b.style.cssText = 'display:inline-flex;align-items:center;gap:3px;height:100%;pointer-events:none';
      var sv = document.createElementNS(NS, 'svg');
      sv.setAttribute('viewBox', '0 0 108 108'); sv.setAttribute('width', '30'); sv.setAttribute('height', '30');
      sv.style.cssText = 'display:block;width:30px;height:30px;margin:0 -2px 0 -3px;flex:none';
      var g1 = grp('translate(54 54) scale(1.6) translate(-54 -54)');
      [0, 1, 2, 3].forEach(function (i) { g1.appendChild(mk(i)); });
      var g2 = grp('translate(0.5 3.5) translate(52.7 50.7) scale(0.62) translate(-52.7 -50.7)');
      g2.appendChild(mk(4));
      var g3 = grp('translate(0 -0.2) translate(52.7 49) scale(0.84) translate(-52.7 -49)');
      g3.appendChild(mk(5)); g3.appendChild(mk(6));
      g2.appendChild(g3); g1.appendChild(g2); sv.appendChild(g1);
      var tx = document.createElement('span');
      tx.textContent = 'YouTxuf';
      tx.style.cssText = 'font-family:sans-serif-condensed,"Roboto Condensed","Arial Narrow",sans-serif;font-stretch:condensed;font-weight:700;font-size:22px;line-height:1;letter-spacing:-0.6px;color:#f1f1f1;white-space:nowrap';
      b.appendChild(sv); b.appendChild(tx);
      return b;
    };
    var css = null;
    /* Para que no se vea ni un instante el de YouTube: la primera vez se apunta cómo es su logotipo y desde entonces se
       esconde desde el principio de la página; además se cambia en cuanto aparece (no cada medio segundo). */
    var saved = ''; try { saved = localStorage.getItem('garbiLogoSel') || ''; } catch (e) {}
    if (saved) {
      var pre = document.createElement('style');
      pre.textContent = saved + '>:not(.garbi-brand){visibility:hidden!important}';
      (document.head || document.documentElement).appendChild(pre);
    }
    var doIt = function () {
      if (location.pathname.indexOf('/shorts/') !== 0) return;
      /* el logotipo de YouTube: lo que haya arriba a la izquierda con pinta de logotipo (en los Shorts YouTube usa una
         cabecera propia, distinta de la de las demás páginas, así que se busca por su sitio y no por su nombre) */
      if (document.querySelector('.garbi-brand')) { var ob = document.querySelector('.garbi-brandhost'); if (ob && ob.isConnected) return; }
      var fits = function (el) {
        if (!el || el.closest('.garbi-brand')) return false;
        var r = el.getBoundingClientRect();
        return r.top >= -2 && r.top < 70 && r.left < 70 && r.width >= 40 && r.width < 240 && r.height >= 12 && r.height < 64;
      };
      var lg = null, q = document.querySelectorAll('ytm-home-logo, [class*="logo"], [class*="Logo"], [aria-label="YouTube"], [aria-label*="YouTube"][href], a[href="/"]');
      for (var i = 0; i < q.length && !lg; i++) if (fits(q[i]) && (q[i].querySelector('svg, img') || /^(svg|img)$/i.test(q[i].tagName))) lg = q[i];
      if (!lg) {
        /* por su sitio: el dibujo que haya en esa esquina, y el envoltorio suyo que tenga su tamaño */
        var hits = []; try { hits = document.elementsFromPoint(36, 26).concat(document.elementsFromPoint(60, 24)); } catch (e) {}
        for (var h = 0; h < hits.length && !lg; h++) {
          var s = hits[h].closest ? hits[h].closest('svg') : null;
          if (!s && hits[h].tagName === 'IMG') s = hits[h];
          if (!s) continue;
          for (var el = s; el && el !== document.body; el = el.parentElement) { if (fits(el)) { lg = el; } else if (lg) break; }
        }
      }
      if (!lg || lg.tagName.toLowerCase() === 'svg' || lg.tagName === 'IMG') { if (lg && fits(lg.parentElement)) lg = lg.parentElement; else if (lg) return; }
      if (!lg || lg.querySelector('.garbi-brand')) return;
      if (!css) { css = document.createElement('style'); css.textContent = '.garbi-brandhost>:not(.garbi-brand){visibility:hidden!important}.garbi-brandhost{position:relative!important;overflow:visible!important}.garbi-brandhost>.garbi-brand{position:absolute!important;left:0;top:50%;transform:translateY(-50%);height:auto!important}'; (document.head || document.documentElement).appendChild(css); }
      lg.classList.add('garbi-brandhost');
      var bd = brand(), lr = lg.getBoundingClientRect();
      if (lr.left < 12) bd.style.left = Math.round(12 - lr.left) + 'px';      /* que no se corte por la izquierda */
      lg.appendChild(bd);
      try {
        var cls = [].filter.call(lg.classList, function (c) { return c !== 'garbi-brandhost' && /^[\w-]+$/.test(c); }).slice(0, 2);
        var sel = lg.tagName.toLowerCase() + (cls.length ? '.' + cls.join('.') : '');
        if (sel !== saved && (cls.length || lg.tagName.indexOf('-') > 0)) localStorage.setItem('garbiLogoSel', sel);
      } catch (e) {}
    };
    var pend = false;
    try {
      new MutationObserver(function () {
        if (pend || location.pathname.indexOf('/shorts/') !== 0) return;
        pend = true;
        Promise.resolve().then(function () { pend = false; try { doIt(); } catch (e) {} });
      }).observe(document.documentElement, { childList: true, subtree: true });
    } catch (e) {}
    setInterval(doIt, 400);
  })();

  /* ---------- 4b-ter. Shorts: sin el botón «Guardar» que YouTube ha añadido a la columna de acciones ---------- */
  if (cfg.yt && top && cfg.role === 'watch') (function () {
    setInterval(function () {
      try {
        if (location.pathname.indexOf('/shorts') !== 0) return;
        var bs = document.querySelectorAll('ytm-reel-player-overlay-renderer button, .reel-player-overlay-actions button, shorts-video button');
        for (var i = 0; i < bs.length; i++) {
          var b = bs[i]; if (b.dataset.g5s) continue;
          var t = ((b.getAttribute('aria-label') || '') + ' ' + (b.innerText || '')).replace(/\s+/g, ' ').trim();
          if (!t) continue;
          b.dataset.g5s = '1';
          if (!/^guardar\b|^save\b|guardar en|save to|^enregistrer\b|^保存|^सेव|^gorde\b/i.test(t)) continue;
          /* se esconde el botón con su rótulo: el trozo más grande cuyo único texto es «Guardar» */
          var w = b;
          while (w.parentElement && !w.parentElement.matches('ytm-reel-player-overlay-renderer, .reel-player-overlay-actions, shorts-video')
                 && /^guardar$|^save$|^enregistrer$|^保存$|^सेव करें$|^gorde$/i.test((w.parentElement.innerText || '').replace(/\s+/g, ' ').trim())
                 && w.parentElement.querySelectorAll('button').length === 1) w = w.parentElement;
          w.style.setProperty('display', 'none', 'important');
        }
      } catch (e) {}
    }, 500);
  })();

  /* ---------- 4c. YouTube Music: carátula en lugar del vídeo ---------- */
  function musicCover() {
    var NS = 'http://www.w3.org/2000/svg';
    function icon(kind) {
      var svg = document.createElementNS(NS, 'svg');
      svg.setAttribute('viewBox', '0 0 24 24'); svg.setAttribute('width', '17'); svg.setAttribute('height', '17');
      svg.setAttribute('fill', 'none'); svg.setAttribute('stroke', '#fff'); svg.setAttribute('stroke-width', '1.5');
      svg.setAttribute('stroke-linecap', 'round'); svg.setAttribute('stroke-linejoin', 'round');
      var parts = kind === 'video'
        ? [['rect', { x: '3.5', y: '6.5', width: '12', height: '11', rx: '2' }], ['path', { d: 'M15.5 10.5l5-3v9l-5-3' }]]
        : [['circle', { cx: '8', cy: '17.5', r: '2.5' }], ['circle', { cx: '17', cy: '15.5', r: '2.5' }], ['path', { d: 'M10.5 17.5V6.5l9-2v11' }]];
      parts.forEach(function (pt) { var el = document.createElementNS(NS, pt[0]); for (var k in pt[1]) el.setAttribute(k, pt[1][k]); svg.appendChild(el); });
      return svg;
    }
    var ov = null, img = null, btn = null, host = null, lastId = '', showVideo = false, lastSrc = '';
    var st = document.createElement('style');
    st.textContent = '#garbi-cover{position:absolute;left:0;top:0;right:0;bottom:0;z-index:40;background:#000;display:flex;align-items:center;justify-content:center;pointer-events:none;transition:opacity .35s ease}'
      + '#garbi-cover img{width:min(78%,72vw);aspect-ratio:1/1;object-fit:cover;border-radius:6px;box-shadow:0 10px 40px rgba(0,0,0,.6);opacity:0;transition:opacity .4s ease,transform .4s ease;transform:scale(.97)}'
      + '#garbi-cover img.on{opacity:1;transform:scale(1)}'
      + '#garbi-avbtn{position:absolute;top:10px;right:10px;z-index:41;width:32px;height:32px;border:0;border-radius:16px;padding:0;margin:0;'
      + 'background:rgba(255,255,255,.07);display:none;align-items:center;justify-content:center;opacity:.6;transition:opacity .2s,background .2s;-webkit-tap-highlight-color:transparent;outline:none}'
      + '#garbi-avbtn:active{opacity:1;background:rgba(255,255,255,.16)}';
    (function put() { var par = document.head || document.documentElement; if (par) par.appendChild(st); else setTimeout(put, 30); })();
    function vidId() { try { return new URLSearchParams(location.search).get('v') || ''; } catch (e) { return ''; } }
    function artUrl(id) {
      var src = '';
      try {
        var m = navigator.mediaSession && navigator.mediaSession.metadata;
        if (m && m.artwork && m.artwork.length) {
          var a = m.artwork.slice().sort(function (x, y) { return (parseInt(y.sizes) || 0) - (parseInt(x.sizes) || 0); });
          src = a[0].src || '';
        }
      } catch (e) {}
      if (src && src.indexOf('googleusercontent.com') >= 0) return src.replace(/=w\d+-h\d+[^&]*$/, '=w800-h800-l90-rj');
      return id ? 'https://i.ytimg.com/vi/' + id + '/maxresdefault.jpg' : src;
    }
    function hasVideo(id, p) {
      var t = window.__garbiMvt && window.__garbiMvt[id];
      if (t) return t !== 'MUSIC_VIDEO_TYPE_ATV';
      return !!(p && p.hasAttribute('video-mode'));
    }
    function build() {
      ov = document.createElement('div'); ov.id = 'garbi-cover';
      img = document.createElement('img'); img.alt = '';
      img.onload = function () { img.classList.add('on'); };
      img.onerror = function () { var id = vidId(); if (id && img.src.indexOf('maxresdefault') >= 0) img.src = 'https://i.ytimg.com/vi/' + id + '/mqdefault.jpg'; };
      ov.appendChild(img);
      btn = document.createElement('button'); btn.id = 'garbi-avbtn'; btn.setAttribute('aria-label', __garbiT('Ver vídeo'));
      btn.addEventListener('click', function (e) { e.preventDefault(); e.stopPropagation(); showVideo = !showVideo; apply(); }, true);
      ['touchstart', 'touchend', 'pointerdown', 'pointerup', 'mousedown', 'mouseup'].forEach(function (t) {
        btn.addEventListener(t, function (e) { e.stopPropagation(); }, true);
      });
    }
    function apply() {
      if (!ov) return;
      ov.style.opacity = showVideo ? '0' : '1';
      while (btn.firstChild) btn.removeChild(btn.firstChild);
      btn.appendChild(icon(showVideo ? 'note' : 'video'));
      btn.setAttribute('aria-label', showVideo ? __garbiT('Ver carátula') : __garbiT('Ver vídeo'));
    }
    setInterval(function () {
      var p = document.querySelector('ytmusic-player#player') || document.querySelector('ytmusic-player');
      var onWatch = location.pathname.indexOf('/watch') === 0 && p;
      if (!onWatch) { if (ov) { ov.style.display = 'none'; btn.style.display = 'none'; } return; }
      if (!ov) build();
      if (host !== p || !ov.isConnected) {
        host = p;
        if (getComputedStyle(p).position === 'static') p.style.position = 'relative';
        p.appendChild(ov); p.appendChild(btn);
      }
      var id = vidId();
      if (id !== lastId) { lastId = id; showVideo = false; lastSrc = ''; img.classList.remove('on'); apply(); }
      var src = artUrl(id);
      if (src && src !== lastSrc) { lastSrc = src; img.classList.remove('on'); img.src = src; }
      var big = p.hasAttribute('player-page-open') || p.getBoundingClientRect().height > 160;
      ov.style.display = big ? 'flex' : 'none';
      btn.style.display = big && hasVideo(id, p) ? 'flex' : 'none';
      if (!btn.firstChild) apply();
    }, 400);
  }

  /* ---------- 4d. YouTube Music: cerrar promociones y ventanas invisibles que bloquean los toques ---------- */
  function musicUnblock() {
    var strikes = typeof WeakMap === 'function' ? new WeakMap() : null;
    var PROMO = 'ytmusic-mealbar-promo-renderer,ytmusic-upsell-dialog-renderer,ytmusic-premium-promo-renderer,[class*="upsell"],[class*="Upsell"],[class*="promo-renderer"]';
    function shown(el) {
      if (!el || !el.isConnected) return false;
      var cs = getComputedStyle(el), r = el.getBoundingClientRect();
      return cs.display !== 'none' && cs.visibility !== 'hidden' && parseFloat(cs.opacity) > 0.05 && r.width > 4 && r.height > 4;
    }
    function hasVisibleContent(d) {
      var els = d.querySelectorAll('button,a,yt-formatted-string,span,img,input,tp-yt-paper-item,ytmusic-playlist-add-to-option-renderer');
      for (var i = 0; i < els.length; i++) if (shown(els[i])) return true;
      return false;
    }
    function isOpen(d) { return !!(d.opened || d.hasAttribute('opened')); }
    function closeIt(d) {
      try { if (typeof d.close === 'function') d.close(); } catch (e) {}
      try { if (typeof d.cancel === 'function' && isOpen(d)) d.cancel(); } catch (e) {}
      try { d.opened = false; } catch (e) {}
      d.removeAttribute('opened');
    }
    function tick() {
      var dialogs = document.querySelectorAll('tp-yt-paper-dialog,tp-yt-iron-dropdown');
      var anyReal = false;
      for (var i = 0; i < dialogs.length; i++) {
        var d = dialogs[i];
        if (!isOpen(d)) { if (strikes) strikes.delete(d); continue; }
        var promo = d.querySelector(PROMO);
        var ghost = !shown(d) || !hasVisibleContent(d);
        if (promo || ghost) {
          var n = (strikes && strikes.get(d)) || 0;
          if (promo || n >= 1) closeIt(d);              // promoción: fuera ya · invisible: si sigue así en la siguiente pasada
          else { if (strikes) strikes.set(d, n + 1); anyReal = true; }   // aún apareciendo: no tocar su fondo
        } else { anyReal = true; if (strikes) strikes.delete(d); }
      }
      // fondo oscuro de una ventana que ya no está: cerrarlo para que no tape los toques
      if (!anyReal) {
        var bds = document.querySelectorAll('tp-yt-iron-overlay-backdrop');
        for (var j = 0; j < bds.length; j++) {
          var b = bds[j];
          if (b.opened || b.classList.contains('opened')) {
            try { if (typeof b.close === 'function') b.close(); } catch (e) {}
            b.classList.remove('opened');
            try { b.opened = false; } catch (e) {}
          }
        }
      }
      // botón "Abrir aplicación"
      var nav = document.querySelector('ytmusic-nav-bar');
      if (nav) {
        var cands = nav.querySelectorAll('a,button,yt-button-renderer,yt-button-shape,ytmusic-button-renderer');
        for (var k = 0; k < cands.length; k++) {
          var t = (cands[k].textContent || '').trim();
          if (/^(Abrir aplicación|Abrir app|Open app|Get the app|Obtener la aplicación)$/i.test(t)) {
            var host = cands[k].closest('yt-button-renderer,ytmusic-button-renderer,yt-button-shape') || cands[k];
            host.style.setProperty('display', 'none', 'important');
          }
        }
      }
    }
    setInterval(tick, 700);
    document.addEventListener('DOMContentLoaded', tick);
  }

  /* ---------- 4e. Reproductor incrustado: fuera los botones, títulos y logos de YouTube ---------- */
  if (cfg.yt && cfg.role === 'player' && location.pathname.indexOf('/embed/') === 0) {
    setInterval(function () {
      var pl = document.querySelector('.html5-video-player');
      if (!pl) return;
      for (var i = 0; i < pl.children.length; i++) {
        var c = pl.children[i];
        if (c.classList.contains('html5-video-container') || c.classList.contains('ytp-caption-window-container')) continue;
        if (c.style.getPropertyValue('display') !== 'none') c.style.setProperty('display', 'none', 'important');
      }
      putStyle();
    }, 500);
  }

  /* ---------- 4f. Reproductor de Garbi: página del reproductor de YouTube controlada con su propia API ---------- */
  if (cfg.yt && cfg.role === 'player' && top && location.pathname.indexOf('/embed/') === 0) {
    var want = true, ccOn = false, errSent = false, hooked = false;
    var mp = function () { return document.getElementById('movie_player'); };
    window.__garbiErr = function (c) {
      if (errSent) return;
      errSent = true;
      try { B.perr(parseInt(c, 10) || 0); } catch (e) {}
    };
    var hook = function (p) {
      if (hooked || !p || typeof p.addEventListener !== 'function') return;
      hooked = true;
      try { p.addEventListener('onError', '__garbiErr'); } catch (e) {}
    };
    var rep = function () {
      var p = mp();
      if (!p || typeof p.getPlayerState !== 'function') {
        var er = document.querySelector('.ytp-error');
        if (er && getComputedStyle(er).display !== 'none' && (er.textContent || '').trim()) window.__garbiErr(150);
        return;
      }
      hook(p);
      var s = p.getPlayerState();
      if (want && (s === 5 || s === -1) && p.getVideoLoadedFraction && p.getVideoLoadedFraction() >= 0) { try { p.playVideo(); } catch (e) {} }
      var d = (p.getVideoData && p.getVideoData()) || {};
      if (d.errorCode) window.__garbiErr(150);
      try {
        B.pstate(JSON.stringify({ st: s, p: s === 1 || ((s === 3 || s === -1) && want), t: p.getCurrentTime() || 0,
          d: p.getDuration() || 0, lf: p.getVideoLoadedFraction ? p.getVideoLoadedFraction() : 0,
          rate: p.getPlaybackRate ? p.getPlaybackRate() : 1, title: d.title || '', author: d.author || '',
          id: d.video_id || '', cc: ccOn }));
      } catch (e) {}
    };
    setInterval(rep, 250);
    var pickTrack = function (p) {
      try {
        var l = p.getOption('captions', 'tracklist') || [];
        for (var i = 0; i < l.length; i++) if ((l[i].languageCode || '').indexOf(window.__garbiLang) === 0) return l[i];
        return l[0] || null;
      } catch (e) { return null; }
    };
    window.__garbiCtl = {
      play: function () { want = true; var p = mp(); if (p && p.playVideo) p.playVideo(); },
      pause: function () { want = false; var p = mp(); if (p && p.pauseVideo) p.pauseVideo(); },
      toggle: function () { var p = mp(); if (!p || !p.getPlayerState) return; var s = p.getPlayerState(); if (s === 1 || s === 3) this.pause(); else this.play(); },
      pauseAll: function () { this.pause(); },
      seek: function (t) { var p = mp(); if (p && p.seekTo) p.seekTo(Math.max(0, t), true); },
      rate: function (r) { var p = mp(); if (p && p.setPlaybackRate) p.setPlaybackRate(r); },
      load: function (id, t) { want = true; errSent = false; var p = mp(); if (p && p.loadVideoById) p.loadVideoById({ videoId: id, startSeconds: t || 0 }); },
      cc: function (on) {
        ccOn = on;
        var p = mp();
        if (!p || !p.loadModule) return;
        try {
          if (on) { p.loadModule('captions'); setTimeout(function () { var tr = pickTrack(p); if (tr) p.setOption('captions', 'track', { languageCode: tr.languageCode }); }, 600); }
          else { p.setOption('captions', 'track', {}); p.unloadModule('captions'); }
        } catch (e) {}
      },
      watch: function () {}, hold: function () {}, seekPlay: function (t) { this.seek(t); this.play(); }, pip: function () {}
    };
  }

  /* ---------- 5. Reglas por texto (procedimentales) ---------- */
  var proc = cfg.proc || [];
  if (proc.length) {
    var rx = proc.map(function (p) {
      var t = p[1];
      if (t.length > 2 && t[0] === '/') {
        var k = t.lastIndexOf('/');
        if (k > 0) { try { return new RegExp(t.slice(1, k), t.slice(k + 1)); } catch (e) {} }
      }
      return null;
    });
    var runProc = function () {
      for (var i = 0; i < proc.length; i++) {
        var els;
        try { els = document.querySelectorAll(proc[i][0]); } catch (e) { continue; }
        for (var j = 0; j < els.length; j++) {
          var tx = els[j].textContent || '';
          if (rx[i] ? rx[i].test(tx) : tx.indexOf(proc[i][1]) >= 0) els[j].style.setProperty('display', 'none', 'important');
        }
      }
    };
    var pending = false;
    var mo = new MutationObserver(function () {
      if (pending) return;
      pending = true;
      setTimeout(function () { pending = false; runProc(); putStyle(); }, 250);
    });
    mo.observe(document, { childList: true, subtree: true });
    document.addEventListener('DOMContentLoaded', runProc);
  }
})();

/* Shorts: «Descargar» dentro del menú ⋮ de arriba a la derecha */
(function () {
  if (window.__garbiShortsMenu) return;
  window.__garbiShortsMenu = 1;
  var tapAt = 0, fired = 0;
  var DL_SVG = '<svg viewBox="0 0 24 24" width="24" height="24" fill="currentColor" style="display:block;pointer-events:none"><path d="M17 18v1H6v-1h11zm-.5-6.6-.7-.7-3.3 3.3V4h-1v10l-3.3-3.3-.7.7 4.5 4.5 4.5-4.5z"/></svg>';
  function onShorts() { return location.pathname.indexOf('/shorts/') === 0; }
  /* YouTube exige «TrustedHTML»: el icono se monta pieza a pieza, sin innerHTML */
  function dlSvg(sz) {
    var NS = 'http://www.w3.org/2000/svg', sv = document.createElementNS(NS, 'svg'), pa = document.createElementNS(NS, 'path');
    sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', sz); sv.setAttribute('height', sz); sv.setAttribute('fill', 'currentColor');
    sv.style.cssText = 'display:block;pointer-events:none';
    pa.setAttribute('d', 'M17 18v1H6v-1h11zm-.5-6.6-.7-.7-3.3 3.3V4h-1v10l-3.3-3.3-.7.7 4.5 4.5 4.5-4.5z');
    sv.appendChild(pa);
    return sv;
  }
  function vis(el) { var r = el.getBoundingClientRect(); return r.width > 60 && r.height > 40 && getComputedStyle(el).visibility !== 'hidden'; }
  /* toque en el ⋮ de arriba a la derecha (o en cualquier botón de «más opciones» del Short) */
  window.addEventListener('click', function (e) {
    if (!onShorts()) return;
    var t = e.target; if (!t || !t.closest) return;
    var b = t.closest('button,[role=button],ytm-menu-renderer,yt-icon-button');
    if (!b) return;
    var r = b.getBoundingClientRect(), al = (b.getAttribute('aria-label') || '').toLowerCase();
    if ((r.top < 160 && r.left > innerWidth - 110) || /más|more|opciones|options|menú|menu|acciones|actions/.test(al)) tapAt = Date.now();
  }, true);
  function sheet() {
    var c = document.querySelectorAll('ytm-bottom-sheet-renderer, .bottom-sheet-layout, bottom-sheet-container, .bottom-sheet-container, ytm-menu-popup-renderer, [role=dialog]');
    for (var i = c.length - 1; i >= 0; i--) if (vis(c[i]) && !c[i].closest('ytm-engagement-panel')) return c[i];
    return null;
  }
  function itemsOf(sh) {
    var q = sh.querySelectorAll('ytm-menu-service-item-renderer, ytm-menu-navigation-item-renderer, ytm-menu-item, yt-list-item-view-model, [role=menuitem], .menu-item');
    var out = [];
    for (var i = 0; i < q.length; i++) if (!q[i].parentElement.closest('ytm-menu-service-item-renderer, ytm-menu-navigation-item-renderer, ytm-menu-item, yt-list-item-view-model, [role=menuitem], .menu-item') && vis(q[i])) out.push(q[i]);
    return out;
  }
  /* fila propia (no copia de la de YouTube, que se redibuja sola): mismas medidas y letra que la de referencia */
  function makeRow(ref, label, icon, extra) {
    var row = document.createElement('div');
    row.className = 'garbi-sdl' + (extra ? ' ' + extra : '');
    row.setAttribute('role', 'menuitem');
    var rr = ref.getBoundingClientRect();
    var txt = null, ico = null;
    walkText(ref, function (n) { if (!txt && (n.nodeValue || '').trim()) txt = n.parentElement; });
    var svgs = ref.querySelectorAll('svg, img, yt-icon, c3-icon, .yt-icon-shape');
    for (var k = 0; k < svgs.length; k++) { var q = svgs[k].getBoundingClientRect(); if (q.width > 8 && q.height > 8) { ico = svgs[k]; break; } }
    var tr = txt ? txt.getBoundingClientRect() : { left: rr.left + 72, height: 20 };
    var cs = txt ? getComputedStyle(txt) : null;
    var ir = ico ? ico.getBoundingClientRect() : { left: rr.left + 18, width: 24, height: 24 };
    var sz = Math.round(Math.max(20, Math.min(ir.width, ir.height)));
    var h = Math.round(rr.height) || 48;
    row.style.cssText = window.__garbiLC('position:relative;display:block;box-sizing:border-box;width:100%;height:' + h + 'px;cursor:pointer;-webkit-tap-highlight-color:rgba(255,255,255,.1)');
    var ic = document.createElement('span');
    ic.appendChild(icon ? icon(sz) : dlSvg(sz));
    ic.style.cssText = window.__garbiLC('position:absolute;top:50%;transform:translateY(-50%);left:' + Math.round(ir.left - rr.left) + 'px;width:' + sz + 'px;height:' + sz + 'px;color:' + (cs ? cs.color : '#f1f1f1'));
    var tx = document.createElement('span');
    tx.textContent = label || __garbiT('Descargar');
    tx.style.cssText = 'position:absolute;top:50%;transform:translateY(-50%);white-space:nowrap;left:' + Math.round(tr.left - rr.left) + 'px;' +
      (cs ? 'font-family:' + cs.fontFamily + ';font-size:' + cs.fontSize + ';font-weight:' + cs.fontWeight + ';color:' + cs.color + ';letter-spacing:' + cs.letterSpacing + ';line-height:' + cs.lineHeight
          : 'font:400 16px Roboto,Arial,sans-serif;color:#f1f1f1');
    row.appendChild(ic); row.appendChild(tx);
    return row;
  }
  /* ---- Calidad del Short: fila propia en su menú; se elige con el reproductor de YouTube y se recuerda para los siguientes ---- */
  function tuneSvg(sz) {
    var NS = 'http://www.w3.org/2000/svg', sv = document.createElementNS(NS, 'svg'), pa = document.createElementNS(NS, 'path');
    sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', sz); sv.setAttribute('height', sz); sv.setAttribute('fill', 'currentColor');
    sv.style.cssText = 'display:block;pointer-events:none';
    pa.setAttribute('d', 'M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z');
    sv.appendChild(pa);
    return sv;
  }
  var QN = { highres: '4320p', hd2880: '2880p', hd2160: '2160p', hd1440: '1440p', hd1080: '1080p', hd720: '720p', large: '480p', medium: '360p', small: '240p', tiny: '144p', auto: __garbiT('Automática') };
  var QO = ['highres', 'hd2880', 'hd2160', 'hd1440', 'hd1080', 'hd720', 'large', 'medium', 'small', 'tiny'];
  function shortsPlayer() {
    var c = document.querySelectorAll('#movie_player, #shorts-player, .html5-video-player');
    for (var i = 0; i < c.length; i++) if (typeof c[i].getAvailableQualityLevels === 'function') return c[i];
    return null;
  }
  function savedQ() { try { return localStorage.getItem('garbiShortsQ') || 'max'; } catch (e) { return 'max'; } }       /* por defecto: la máxima posible */
  function applyQ(q) {
    var p = shortsPlayer(); if (!p) return false;
    try {
      var lv = (p.getAvailableQualityLevels() || []).filter(function (x) { return x !== 'auto'; });
      if (q !== 'auto' && lv.length && lv.indexOf(q) < 0) {        /* ese Short no la tiene: la más cercana por debajo (o la mejor que haya) */
        var want = QO.indexOf(q), pick = '';
        for (var i = 0; i < lv.length; i++) if (QO.indexOf(lv[i]) >= want) { pick = lv[i]; break; }
        q = pick || lv[lv.length - 1];
      }
      if (q === 'auto') { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange('auto', 'auto'); else if (p.setPlaybackQuality) p.setPlaybackQuality('auto'); }
      else { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange(q, q); if (p.setPlaybackQuality) p.setPlaybackQuality(q); }
      return true;
    } catch (e) { return false; }
  }
  function qualityMenu() {
    if (typeof window.__garbiMenu !== 'function') return;
    var p = shortsPlayer(), lv = [], cur = '';
    try { if (p) { lv = (p.getAvailableQualityLevels() || []).filter(function (x) { return x !== 'auto' && QN[x]; }); cur = p.getPlaybackQuality ? p.getPlaybackQuality() : ''; } } catch (e) {}
    if (!lv.length) { window.__garbiMenu(__garbiT('Calidad'), [{ t: __garbiT('Este Short no deja elegir la calidad'), fn: function () {} }]); return; }
    var sel = savedQ();
    var items = [{ t: (sel === 'max' ? '✓  ' : '') + __garbiT('Máxima posible (baja si tarda)'), fn: function () { try { localStorage.setItem('garbiShortsQ', 'max'); } catch (e) {} qFor = ''; } },
      { t: (sel === 'auto' ? '✓  ' : '') + __garbiT('Automática'), fn: function () { try { localStorage.setItem('garbiShortsQ', 'auto'); } catch (e) {} applyQ('auto'); } }];
    lv.forEach(function (q) {
      items.push({ t: (sel === q ? '✓  ' : '') + QN[q], fn: function () { try { localStorage.setItem('garbiShortsQ', q); } catch (e) {} applyQ(q); } });
    });
    window.__garbiMenu(__garbiT('Calidad') + (cur && QN[cur] && cur !== 'auto' ? ' · ahora ' + QN[cur] : ''), items);
  }
  /* La calidad elegida se vuelve a poner en cada Short nuevo. Con «Máxima posible», cada Short empieza en su calidad más
     alta y, si se queda cargando un rato, baja un escalón (y así hasta que vaya fluido). */
  var qFor = '', qTry = 0, MX = { lv: [], i: 0, stall: 0, good: 0, last: -1 };
  function mxSet(p) {
    var q = MX.lv[MX.i]; if (!q) return;
    try { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange(q, q); if (p.setPlaybackQuality) p.setPlaybackQuality(q); } catch (e) {}
    MX.stall = 0; MX.good = 0;
  }
  setInterval(function () {
    if (!onShorts()) { qFor = ''; return; }
    var q = savedQ(); if (q === 'auto') return;
    var p = shortsPlayer(); if (!p) return;
    var av; try { av = p.getAvailableQualityLevels() || []; } catch (e) { return; }
    if (!av.length) return;
    if (q !== 'max') {
      if (qFor === location.pathname && qTry > 3) return;
      if (qFor !== location.pathname) { qFor = location.pathname; qTry = 0; }
      qTry++; applyQ(q);
      return;
    }
    if (qFor !== location.pathname) {
      var lv = QO.filter(function (x) { return x !== 'highres' && x !== 'hd2880' && av.indexOf(x) >= 0; });
      if (!lv.length) return;
      qFor = location.pathname; MX.lv = lv; MX.i = 0; MX.last = -1;
      mxSet(p);
      return;
    }
    try {
      var vs = document.querySelectorAll('video'), v = null;
      for (var i = 0; i < vs.length; i++) if (!vs[i].paused && vs[i].currentSrc) { v = vs[i]; break; }
      var st = p.getPlayerState ? p.getPlayerState() : (v ? (v.readyState < 3 ? 3 : 1) : 2);
      if (st === 2 || st === 0 || st === 5 || !v || v.seeking) { MX.last = v ? v.currentTime : -1; return; }
      var tt = v.currentTime, stuck = st === 3 || st === -1 || tt === MX.last;
      MX.last = tt;
      if (stuck) MX.stall += 500; else { MX.good += 500; MX.stall = Math.max(0, MX.stall - 250); }
      if (MX.stall >= (MX.good >= 8000 ? 5000 : 3500) && MX.i < MX.lv.length - 1) { MX.i++; mxSet(p); }
    } catch (e) {}
  }, 500);
  function synthTap(el, x, y) {
    var o = { bubbles: true, cancelable: true, clientX: x, clientY: y, view: window };
    try { el.dispatchEvent(new PointerEvent('pointerdown', o)); el.dispatchEvent(new PointerEvent('pointerup', o)); } catch (e) {}
    try { el.dispatchEvent(new MouseEvent('mousedown', o)); el.dispatchEvent(new MouseEvent('mouseup', o)); el.dispatchEvent(new MouseEvent('click', o)); } catch (e) {}
  }
  function fixedAncestor(el) {
    for (var e = el; e && e !== document.body; e = e.parentElement) if (getComputedStyle(e).position === 'fixed') return e;
    return null;
  }
  function closeSheet(row) {
    var sh = fixedAncestor(row) || row.parentElement;
    /* tocar la zona oscura de arriba, como haría el dedo */
    var x = innerWidth / 2, y = Math.max(40, sh.getBoundingClientRect().top / 2);
    var ov = document.elementFromPoint(x, y);
    if (ov && !sh.contains(ov)) synthTap(ov, x, y);
    try { document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', keyCode: 27, bubbles: true })); } catch (e) {}
    setTimeout(function () {
      if (!row.isConnected || !vis(row)) return;
      try { if (location.hash) history.back(); } catch (e) {}
      setTimeout(function () {
        if (!row.isConnected || !vis(row)) return;
        sh.style.setProperty('display', 'none', 'important');
        if (ov && ov !== document.body && ov !== document.documentElement && getComputedStyle(ov).position === 'fixed') ov.style.setProperty('display', 'none', 'important');
      }, 200);
    }, 250);
  }
  /* que YouTube no vea los toques en nuestra fila (la copia no debe hacer lo del original) */
  ['pointerdown', 'pointerup', 'mousedown', 'mouseup', 'touchstart', 'touchend', 'click', 'tap'].forEach(function (ev) {
    window.addEventListener(ev, function (e) {
      var t = e.target, row = t && t.closest && t.closest('.garbi-sdl');
      if (!row) return;
      e.stopImmediatePropagation();
      if (ev !== 'touchstart' && ev !== 'pointerdown' && ev !== 'mousedown') e.preventDefault();
      if ((ev === 'click' || ev === 'touchend') && Date.now() - fired > 800) {
        fired = Date.now();
        closeSheet(row);
        if (row.classList.contains('garbi-sq')) setTimeout(qualityMenu, 380);
        else { try { window.GarbiBridge.shortsDownload(); } catch (e2) {} }
      }
    }, { capture: true, passive: false });
  });
  /* el menú del Short se reconoce por sus textos (no por etiquetas de YouTube, que cambian) */
  var KEYS = /^(Descripción|Description|No me interesa|Not interested|Denunciar|Report|Enviar sugerencias|Send feedback|Subtítulos|Captions|Velocidad de reproducción|Playback speed)$/i;
  function walkText(root, fn) {
    var tw = document.createTreeWalker(root, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT, null), n;
    while ((n = tw.nextNode())) {
      if (n.nodeType === 1) { if (n.shadowRoot) walkText(n.shadowRoot, fn); continue; }
      fn(n);
    }
  }
  function findMenuRows() {
    var hits = [], all = 0, keyAny = 0;
    walkText(document.documentElement, function (n) {
      var tx = (n.nodeValue || '').trim();
      if (!tx) return;
      all++;
      if (!KEYS.test(tx)) return;
      keyAny++;
      var el = n.parentElement;
      if (!el || el.closest('.garbi-sdl')) return;
      var r = el.getBoundingClientRect();
      if (r.width < 2 || r.height < 2 || r.bottom < 0 || r.top > innerHeight || r.right < 0 || r.left > innerWidth) return;
      /* que esté de verdad a la vista (no un menú viejo escondido detrás) */
      var hp = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2);
      if (!hp || !(el.contains(hp) || hp.contains(el) || (hp.closest && hp.closest('yt-list-item-view-model, [role=menuitem]') === el.closest('yt-list-item-view-model, [role=menuitem]') && hp.closest('yt-list-item-view-model, [role=menuitem]')))) return;
      hits.push(el);
    });
    if (hits.length < 2) return null;
    var a = hits[0], b = hits[1], row = a;
    while (row.parentElement && !row.parentElement.contains(b)) row = row.parentElement;
    if (!row.parentElement) return null;
    return { first: row, list: row.parentElement };
  }
  setInterval(function () {
    if (!onShorts()) return;
    var m = findMenuRows();
    if (!m) {
      /* se ha tocado el ⋮ del Short hace rato y no se ha podido añadir «Descargar»: el menú ha cambiado */
      if (tapAt && Date.now() - tapAt > 1800 && Date.now() - tapAt < 2200 && !document.querySelector('.garbi-sdl')) { tapAt = 0; try { window.__garbiHealthRep && __garbiHealthRep('shortsMenu', false, __garbiT('no se reconoce el menú del Short')); } catch (x) {} }
      return;
    }
    if (m.list.querySelector('.garbi-sdl')) return;
    try {
      var old = document.querySelectorAll('.garbi-sdl');
      for (var o = 0; o < old.length; o++) old[o].remove();
      var row = makeRow(m.first);
      m.list.insertBefore(row, m.first);
      m.list.insertBefore(makeRow(m.first, __garbiT('Calidad'), tuneSvg, 'garbi-sq'), m.first);
      try { window.__garbiHealthRep && __garbiHealthRep('shortsMenu', true, ''); } catch (x) {}
    } catch (e) {}
  }, 150);
})();

/* «Cambios de YouTube para YouTxuf»: mientras se usa la app se comprueban, en silencio, las piezas de la web de
   YouTube de las que depende. El resultado solo se ve en Ajustes (sin avisos). */
(function () {
  if (window.__garbiHealth) return;
  window.__garbiHealth = 1;
  var BR = window.GarbiBridge;
  if (!BR || !BR.health) return;
  var top = false;
  try { top = window === window.top; } catch (e) {}
  if (!top || !/(^|\.)youtube\.com$/.test(location.hostname) || /^music\./.test(location.hostname)) return;
  var role = window.__garbiRole || '';
  var last = {};
  var rep = window.__garbiHealthRep = function (k, ok, d) {
    var s = (ok ? 1 : 0) + '|' + (d || ''), now = Date.now();
    if (last[k] && last[k].s === s && now - last[k].t < 120000) return;
    last[k] = { s: s, t: now };
    try { BR.health(k, !!ok, String(d || '').slice(0, 180)); } catch (e) {}
  };
  var t0 = Date.now(), pathAt = Date.now(), lastPath = location.pathname + location.search, adSince = 0, noCm = 0;
  setInterval(function () {
    try {
      var p = location.pathname + location.search;
      if (p !== lastPath) { lastPath = p; pathAt = Date.now(); noCm = 0; }
      var since = Date.now() - pathAt, path = location.pathname, yc = window.ytcfg && ytcfg.get ? ytcfg : null;
      /* conexión interna y versión de la web */
      if (role !== 'player' && Date.now() - t0 > 5000) {
        var okA = !!(yc && yc.get('INNERTUBE_API_KEY') && yc.get('INNERTUBE_CONTEXT'));
        rep('api', okA, okA ? '' : __garbiT('faltan los datos internos de la página'));
        var ver = yc && yc.get('INNERTUBE_CONTEXT_CLIENT_VERSION');
        if (ver) rep('version', true, String(ver));
      }
      /* anuncios: el reproductor se marca mientras sale uno (en el propio y en los Shorts) */
      if (role === 'player' || path.indexOf('/shorts/') === 0) {
        var mp = document.querySelector('#movie_player, #shorts-player, .html5-video-player');
        if (mp) {
          if (mp.classList.contains('ad-showing') || mp.classList.contains('ad-interrupting')) {
            if (!adSince) adSince = Date.now();
            if (Date.now() - adSince > 2500) rep('ads', false, __garbiT('se ha colado un anuncio en ') + (role === 'player' ? __garbiT('un vídeo') : __garbiT('un Short')));
          } else {
            adSince = 0;
            var vv = mp.querySelector('video');
            if (vv && !vv.paused && vv.currentTime > 5) rep('ads', true, '');
          }
        }
      }
      /* reproductor propio y calidad */
      if (role === 'player' && path.indexOf('/embed/') === 0) {
        var pp = document.getElementById('movie_player');
        if (pp && typeof pp.getPlayerState === 'function') {
          rep('player', true, '');
          if (typeof pp.getAvailableQualityLevels !== 'function') rep('quality', false, __garbiT('el reproductor ya no deja elegir la calidad'));
          else if ((pp.getAvailableQualityLevels() || []).length) rep('quality', true, '');
          else if (pp.getPlayerState() === 1 && pp.getCurrentTime() > 10) rep('quality', false, __garbiT('el reproductor no ofrece calidades'));
        } else if (since > 12000 && !document.querySelector('.ytp-error')) rep('player', false, __garbiT('el reproductor no responde a la app'));
      }
      /* Inicio */
      if (role === 'browse' && path === '/' && since > 9000 && /SAPISID=/.test(document.cookie)) {
        var it = document.querySelector('ytm-rich-item-renderer a[href*="/watch?v="], ytm-rich-item-renderer a[href^="/shorts/"], ytm-browse a[href*="/watch?v="]');
        rep('feed', !!it, it ? '' : __garbiT('no se encuentran los vídeos en la página'));
      }
      /* página del vídeo */
      if (role === 'watch' && path === '/watch' && since > 9000 && document.querySelector('ytm-slim-video-metadata-section-renderer, ytm-slim-video-information-renderer, #garbi-wi')) {
        var wi = document.getElementById('garbi-wi');
        rep('watchHead', !!wi, wi ? '' : __garbiT('no se encuentra dónde poner el título y los botones propios'));
      }
      /* cabecera de las listas */
      if (role === 'browse' && path === '/playlist' && since > 6000 && document.querySelector('ytm-playlist-video-renderer, ytm-video-with-context-renderer, ytm-media-item')) {
        var ph = document.getElementById('garbi-plh');
        rep('playlistHead', !!ph, ph ? '' : __garbiT('no se encuentra la cabecera de la lista'));
      }
      /* comentarios */
      if (role === 'watch' || role === 'comments') {
        var th = document.querySelector('ytm-engagement-panel ytm-comment-thread-renderer');
        if (th) {
          var okC = !!th.querySelector('ytm-comment-renderer.YtmCommentRendererHost .YtmCommentRendererDetails > .YtmCommentRendererIcons');
          rep('comments', okC, okC ? '' : __garbiT('los comentarios han cambiado de forma'));
        } else {
          var pn = document.querySelector('ytm-engagement-panel .engagement-panel-comments-section');
          if (pn && pn.getBoundingClientRect().height > 100 && pn.querySelectorAll('img').length > 4) { if (++noCm > 6) rep('comments', false, __garbiT('no se reconocen los comentarios')); }
          else noCm = 0;
        }
      }
    } catch (e) {}
  }, 1500);
})();

/* «No me gusta»: se ve cuántos hay (Return YouTube Dislike) */
(function () {
  if (window.__garbiDislikes) return;
  window.__garbiDislikes = 1;
  var BR = window.GarbiBridge;
  if (!BR || !BR.dislikes) return;
  function curId() {
    var m = location.pathname.match(/^\/shorts\/([A-Za-z0-9_-]{11})/);
    if (m) return m[1];
    if (location.pathname.indexOf('/watch') === 0) { var v = new URLSearchParams(location.search).get('v'); if (v && /^[A-Za-z0-9_-]{11}$/.test(v)) return v; }
    return '';
  }
  var RX = /^(no me gusta|dislike|no me gusta este vídeo|dislike this video|je n.aime pas|不喜欢|踩|नापसंद|ez zai\w* [^.]{0,40}gustatzen|adierazi [^.]{0,40}ez zai\w* [^.]{0,40}gustatzen|ez zait gustatzen)/i;
  function buttons() {
    var out = [], q = document.querySelectorAll('dislike-button-view-model button, #dislike-button button, button[aria-label], [role=button][aria-label]');
    for (var i = 0; i < q.length; i++) {
      var b = q[i], al = (b.getAttribute('aria-label') || '').trim();
      if (!(b.closest('dislike-button-view-model, #dislike-button') || RX.test(al))) continue;
      if (/^(me gusta|like|j.aime|赞|顶|पसंद|gustatzen zai|adierazi (?!ez )[^.]*gustatzen zai|adierazi [^.]*gustatu zai|gustatu izan)/i.test(al)) continue;
      var r = b.getBoundingClientRect();
      if (r.width < 4 || r.height < 4) continue;
      if (out.indexOf(b) < 0) out.push(b);
    }
    return out;
  }
  function label(b) {
    /* Shorts: el texto «No me gusta» va debajo del botón */
    var box = b.closest('dislike-button-view-model, #dislike-button, ytm-like-button-renderer') || b.parentElement;
    for (var up = 0; box && up < 3; up++, box = box.parentElement) {
      var all = box.querySelectorAll('span, div, yt-formatted-string');
      for (var i = 0; i < all.length; i++) {
        var e = all[i];
        if (e.children.length) continue;
        var t = (e.textContent || '').trim();
        if (e.classList.contains('garbi-dlk') || RX.test(t)) return e;
      }
    }
    return null;
  }
  setInterval(function () {
    var id = curId();
    if (!id) return;
    var n = '';
    try { n = BR.dislikes(id) || ''; } catch (e) {}
    var bs = buttons();
    for (var i = 0; i < bs.length; i++) {
      var b = bs[i];
      if (!n) { var s0 = b.querySelector('.garbi-dln'); if (s0 && s0.getAttribute('data-id') !== id) s0.textContent = ''; continue; }
      var lb = b.querySelector('.garbi-dln') || (b.closest('ytm-shorts-player-renderer, ytm-reel-player-overlay-renderer, .reel-player-overlay-actions, ytm-reel-player-renderer') ? label(b) : null);
      if (lb && !lb.classList.contains('garbi-dln')) {
        lb.classList.add('garbi-dlk');
        if (lb.textContent !== n) lb.textContent = n;
        continue;
      }
      var sp = b.querySelector('.garbi-dln');
      if (!sp) {
        sp = document.createElement('span');
        sp.className = 'garbi-dln';
        sp.style.cssText = 'margin-left:6px;font-size:14px;font-weight:500;line-height:1;white-space:nowrap;color:inherit;pointer-events:none';
        b.appendChild(sp);
        b.style.setProperty('width', 'auto', 'important');
        b.style.setProperty('padding-right', '14px', 'important');
        b.style.setProperty('padding-left', '12px', 'important');
      }
      if (sp.getAttribute('data-id') !== id || sp.textContent !== n) { sp.textContent = n; sp.setAttribute('data-id', id); }
    }
  }, 700);
})();

/* Un poco de vida: entradas suaves, respuesta al tocar y «me gusta» con rebote */
(function () {
  if (window.__garbiLife) return;
  window.__garbiLife = 1;
  var CARDS = 'ytm-rich-item-renderer,ytm-video-with-context-renderer,ytm-compact-video-renderer,ytm-shorts-lockup-view-model,ytm-reel-item-renderer,yt-lockup-view-model,ytm-compact-playlist-renderer,ytm-compact-channel-renderer';
  var css =
    '@keyframes garbiIn{from{opacity:0;transform:translateY(12px)}to{opacity:1;transform:none}}' +
    '@keyframes garbiFade{from{opacity:0}to{opacity:1}}' +
    '@keyframes garbiPop{0%{transform:scale(1)}30%{transform:scale(1.32) rotate(-10deg)}60%{transform:scale(.92) rotate(3deg)}100%{transform:scale(1)}}' +
    '@keyframes garbiToast{from{opacity:0;transform:translateY(16px) scale(.96)}to{opacity:1;transform:none}}' +
    /* las tarjetas aparecen subiendo un poco (al cargar y al bajar por la lista) */
    CARDS.split(',').join(',') + ',ytm-comment-thread-renderer,ytm-notification-renderer,ytm-rich-section-renderer,ytm-item-section-renderer>*{animation:garbiIn .42s cubic-bezier(.2,0,0,1) backwards}' +
    /* al tocar: se hunden un poquito */
    CARDS.split(',').map(function (s) { return s; }).join(',') + '{transition:transform .22s cubic-bezier(.2,0,0,1)}' +
    CARDS.split(',').map(function (s) { return s + ':active'; }).join(',') + '{transform:scale(.975);transition-delay:.07s}' +
    'ytm-pivot-bar-item-renderer{transition:transform .16s cubic-bezier(.2,0,0,1)}ytm-pivot-bar-item-renderer:active{transform:scale(.86)}' +
    'ytm-chip-cloud-chip-renderer,yt-chip-cloud-chip-view-model,.chip-container{transition:transform .16s cubic-bezier(.2,0,0,1),background-color .2s}' +
    'ytm-chip-cloud-chip-renderer:active,yt-chip-cloud-chip-view-model:active{transform:scale(.93)}' +
    '.yt-spec-button-shape-next,ytm-slim-video-action-bar-renderer button,ytm-reel-player-overlay-renderer button{transition:transform .16s cubic-bezier(.2,0,0,1),background-color .2s}' +
    '.yt-spec-button-shape-next:active,ytm-slim-video-action-bar-renderer button:active,ytm-reel-player-overlay-renderer button:active{transform:scale(.9)}' +
    '.garbi-pop svg,.garbi-pop yt-icon,.garbi-pop c3-icon,.garbi-pop .yt-spec-button-shape-next__icon{animation:garbiPop .5s cubic-bezier(.2,0,0,1);transform-origin:50% 60%}' +
    /* avisos de YouTube («Comentario eliminado»…): oscuros y redondeados, como los de la app */
    'c3-toast .notification-action-renderer,ytm-notification-action-renderer,.c3-toast-content,yt-notification-action-renderer{background:#323232!important;color:#f1f1f1!important;border-radius:12px!important;box-shadow:0 6px 24px rgba(0,0,0,.45)!important;animation:garbiToast .3s cubic-bezier(.2,0,0,1) both}' +
    'c3-toast *,ytm-notification-action-renderer *{color:inherit}' +
    /* imágenes: aparecen con fundido en vez de golpe */
    'img.yt-core-image--loaded,img.video-thumbnail-img[src]{animation:garbiFade .35s ease both}' +
    /* los menús de abajo suben con suavidad */
    'ytm-bottom-sheet-renderer .bottom-sheet-media-menu-item,.bottom-sheet-layout{animation:garbiIn .28s cubic-bezier(.2,0,0,1) backwards}';
  function put() {
    if (document.getElementById('garbi-life')) return;
    var st = document.createElement('style');
    st.id = 'garbi-life';
    st.textContent = css;
    (document.head || document.documentElement).appendChild(st);
  }
  put();
  document.addEventListener('DOMContentLoaded', put);
  /* «Me gusta»: rebote del icono al pulsarlo */
  document.addEventListener('click', function (e) {
    var t = e.target; if (!t || !t.closest) return;
    var b = t.closest('like-button-view-model button,#like-button button,ytm-like-button-renderer button,button[aria-label^="Me gusta"],button[aria-label^="like this"],button[aria-label^="Like"]');
    if (!b || b.closest('dislike-button-view-model')) return;
    b.classList.remove('garbi-pop');
    void b.offsetWidth;
    b.classList.add('garbi-pop');
    setTimeout(function () { b.classList.remove('garbi-pop'); }, 600);
  }, true);
})();

/* Shorts: la línea del tiempo se puede arrastrar también mientras se reproduce */
(function () {
  if (window.__garbiShortsScrub) return;
  window.__garbiShortsScrub = 1;
  var strip = null, ui = null, track, played, knob, tip, prev, drag = null;
  /* miniaturas de la línea del tiempo (las «storyboard» de YouTube) */
  function curId() { var m = location.pathname.match(/^\/shorts\/([A-Za-z0-9_-]{11})/); return m ? m[1] : ''; }
  function sbSpec(v) {
    var id = curId(), r = null;
    try {
      var p = v && v.closest && v.closest('.html5-video-player');
      r = p && p.getPlayerResponse && p.getPlayerResponse();
      if (r && r.videoDetails && id && r.videoDetails.videoId !== id) r = null;
    } catch (e) {}
    if (!r) { try { var ip = window.ytInitialPlayerResponse; if (ip && ip.videoDetails && ip.videoDetails.videoId === id) r = ip; } catch (e) {} }
    try { return r.storyboards.playerStoryboardSpecRenderer.spec || ''; } catch (e) { return ''; }
  }
  function sbFrame(spec, t, dur) {
    var parts = spec.split('|'), L = parts.length - 1;
    if (L < 1) return null;
    var lv = parts[L].split('#');
    var w = +lv[0], h = +lv[1], count = +lv[2], cols = +lv[3], rows = +lv[4], iv = +lv[5], name = lv[6], sigh = lv[7] || '';
    var idx = iv > 0 ? Math.floor(t * 1000 / iv) : Math.floor(t / dur * count);
    idx = Math.max(0, Math.min(count - 1, idx));
    var per = cols * rows, sheet = Math.floor(idx / per), cell = idx % per;
    var url = parts[0].replace('$L', String(L - 1)).replace('$N', name.replace('$M', String(sheet)));
    if (sigh) url += (url.indexOf('?') >= 0 ? '&' : '?') + 'sigh=' + sigh;
    return { url: url, x: (cell % cols) * w, y: Math.floor(cell / cols) * h, w: w, h: h, cols: cols, rows: rows };
  }
  var preloaded = {};
  function showPrev(f, v) {
    if (!drag) return;
    if (drag.spec === undefined) drag.spec = sbSpec(v);
    var fr = drag.spec ? sbFrame(drag.spec, f * v.duration, v.duration) : null;
    if (!fr) { prev.style.display = 'none'; tip.style.bottom = '64px'; tip.style.left = '50%'; return; }
    /* tamaño en pantalla: unos 120 px de ancho (vertical) o 170 (horizontal) */
    var bw = fr.h > fr.w ? 120 : 170, sc = bw / fr.w, bh = Math.round(fr.h * sc);
    prev.style.display = 'block';
    prev.style.width = bw + 'px'; prev.style.height = bh + 'px';
    var cx = Math.max(bw / 2 + 8, Math.min(innerWidth - bw / 2 - 8, f * innerWidth));
    prev.style.left = (cx - bw / 2) + 'px';
    prev.style.backgroundImage = 'url("' + fr.url + '")';
    prev.style.backgroundSize = Math.round(fr.cols * fr.w * sc) + 'px ' + Math.round(fr.rows * fr.h * sc) + 'px';
    prev.style.backgroundPosition = (-Math.round(fr.x * sc)) + 'px ' + (-Math.round(fr.y * sc)) + 'px';
    prev.style.opacity = '1';
    tip.style.bottom = (110 + bh + 12) + 'px';
    tip.style.left = cx + 'px';
    if (!preloaded[fr.url]) { preloaded[fr.url] = 1; var im = new Image(); im.src = fr.url; }
  }
  function onShorts() { return location.pathname.indexOf('/shorts/') === 0; }
  function activeVideo() {
    var vs = document.querySelectorAll('video'), best = null, bestA = 0;
    for (var i = 0; i < vs.length; i++) {
      var r = vs[i].getBoundingClientRect();
      var vis = Math.max(0, Math.min(r.bottom, innerHeight) - Math.max(r.top, 0)) * Math.max(0, Math.min(r.right, innerWidth) - Math.max(r.left, 0));
      if (vis > bestA && vs[i].duration > 0) { bestA = vis; best = vs[i]; }
    }
    return best;
  }
  /* con los comentarios u otro panel abierto abajo, la franja no debe estorbar */
  function panelOver() {
    var hs = document.elementsFromPoint ? document.elementsFromPoint(innerWidth / 2, innerHeight - 12) : [];
    for (var i = 0; i < hs.length; i++) {
      var h = hs[i];
      if (h === strip || h === ui || (ui && ui.contains(h))) continue;
      for (var e = h, k = 0; e && k < 12; e = e.parentElement, k++) {
        var n = (e.tagName + ' ' + (typeof e.className === 'string' ? e.className : '')).toLowerCase();
        if (/engagement-panel|bottom-sheet|dialog|modal|comment|ytm-pivot-bar/.test(n) || e.getAttribute('role') === 'dialog') return true;
      }
      return false;
    }
    return false;
  }
  function fmt(t) { t = Math.max(0, Math.floor(t)); return Math.floor(t / 60) + ':' + ('0' + t % 60).slice(-2); }
  function el(tag, css) { var e = document.createElement(tag); e.style.cssText = css; return e; }
  function build() {
    strip = el('div', 'position:fixed;left:0;right:0;bottom:0;height:30px;z-index:2147483600;touch-action:none;background:transparent;display:none');
    strip.id = 'garbi-sscrub';
    ui = el('div', 'position:fixed;left:0;right:0;bottom:0;height:40px;z-index:2147483601;pointer-events:none;opacity:0;transition:opacity .15s');
    track = el('div', 'position:absolute;left:0;right:0;bottom:6px;height:6px;background:rgba(255,255,255,.35);border-radius:3px');
    played = el('div', 'position:absolute;left:0;bottom:6px;height:6px;width:0;background:#f00;border-radius:3px');
    knob = el('div', 'position:absolute;bottom:0;width:18px;height:18px;margin-left:-9px;border-radius:50%;background:#f00;box-shadow:0 1px 4px rgba(0,0,0,.5);transform:scale(1.15)');
    tip = el('div', 'position:fixed;left:50%;bottom:64px;transform:translateX(-50%);z-index:2147483601;pointer-events:none;opacity:0;transition:opacity .15s;' +
      'background:rgba(0,0,0,.65);color:#fff;font:500 20px Roboto,Arial,sans-serif;padding:6px 14px;border-radius:18px;text-shadow:0 1px 2px rgba(0,0,0,.6)');
    prev = el('div', 'position:fixed;bottom:110px;z-index:2147483601;pointer-events:none;opacity:0;transition:opacity .15s;border:2px solid #fff;border-radius:8px;' +
      'background-color:#000;background-repeat:no-repeat;box-shadow:0 4px 18px rgba(0,0,0,.55);display:none');
    ui.appendChild(track); ui.appendChild(played); ui.appendChild(knob);
    var root = document.body || document.documentElement;
    root.appendChild(strip); root.appendChild(ui); root.appendChild(tip); root.appendChild(prev);
    function frac(x) { return Math.max(0, Math.min(1, x / innerWidth)); }
    function show(f, v) {
      var px = f * innerWidth;
      played.style.width = px + 'px';
      knob.style.left = px + 'px';
      tip.textContent = fmt(f * v.duration) + ' / ' + fmt(v.duration);
      showPrev(f, v);
    }
    function start(x) {
      var v = activeVideo(); if (!v) return false;
      drag = { v: v, f: frac(x), wasPlaying: !v.paused };
      ui.style.opacity = '1'; tip.style.opacity = '1';
      show(drag.f, v);
      return true;
    }
    function move(x) { if (!drag) return; drag.f = frac(x); show(drag.f, drag.v); }
    function end() {
      if (!drag) return;
      var v = drag.v, t = drag.f * v.duration;
      try { v.currentTime = Math.min(t, v.duration - 0.25); } catch (e) {}
      if (drag.wasPlaying && v.paused) { try { v.play(); } catch (e) {} }
      drag = null;
      ui.style.opacity = '0'; tip.style.opacity = '0'; prev.style.opacity = '0';
      tip.style.bottom = '64px'; tip.style.left = '50%';
    }
    function stop(e) { e.preventDefault(); e.stopPropagation(); if (e.stopImmediatePropagation) e.stopImmediatePropagation(); }
    strip.addEventListener('touchstart', function (e) { if (start(e.touches[0].clientX)) stop(e); }, { passive: false, capture: true });
    strip.addEventListener('touchmove', function (e) { if (drag) { move(e.touches[0].clientX); stop(e); } }, { passive: false, capture: true });
    strip.addEventListener('touchend', function (e) { if (drag) { end(); stop(e); } }, { passive: false, capture: true });
    strip.addEventListener('touchcancel', function () { end(); }, true);
    ['click', 'mousedown', 'mouseup', 'pointerdown', 'pointerup'].forEach(function (ev) { strip.addEventListener(ev, stop, true); });
  }
  setInterval(function () {
    var on = onShorts();
    if (on && !strip && document.body) build();
    if (!strip) return;
    if (!strip.isConnected) { var r = document.body || document.documentElement; r.appendChild(strip); r.appendChild(ui); r.appendChild(tip); r.appendChild(prev); }
    var want = on && !panelOver() ? 'block' : 'none';
    if (strip.style.display !== want) strip.style.display = want;
    if (!on && drag) { drag = null; ui.style.opacity = '0'; tip.style.opacity = '0'; prev.style.opacity = '0'; }
  }, 300);
})();


/* Marco propio de la app (barras nativas): desplazamiento de la página y foto de la cuenta */
(function () {
  if (window.__garbiChrome) return;
  window.__garbiChrome = 1;
  var B = window.GarbiBridge;
  if (!B || !B.scrollY) return;
  var ticking = false, last = -1;
  window.addEventListener('scroll', function () {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(function () {
      ticking = false;
      var y = Math.round(window.scrollY || document.documentElement.scrollTop || 0);
      if (y !== last) { last = y; try { B.scrollY(y); } catch (e) {} }
    });
  }, { passive: true });
  /* la caja de búsqueda y el micrófono de la propia página (Inicio sin sesión, etc.) abren la búsqueda de la app */
  var isMic = function (el) {
    var lb = ((el.getAttribute && (el.getAttribute('aria-label') || el.getAttribute('title'))) || '').toLowerCase();
    return /voz|voice|micr/.test(lb) || !!(el.closest && el.closest('ytm-voice-search-button, .voice-search-button, [class*="voice-search"]'));
  };
  var searchTarget = function (t) {
    if (!t || !t.closest || !document.documentElement.classList.contains('garbi-nb')) return null;
    if (t.closest('#garbi-hb, #garbi-sh, #garbi-np')) return null;
    if (/^\/results/.test(location.pathname)) return null;
    var ep = t.closest('ytm-search-bar-entry-point-view-model, [class*="search-bar-entry-point"]');
    if (ep) {
      var hit = t.closest('[aria-label], [class*="search-bar-entry-point"]') || ep;
      if (isMic(hit) || isMic(t)) return 'voice';
      var lab = ((hit.getAttribute && hit.getAttribute('aria-label')) || '');
      if (/explor/i.test(lab) || /explore|compass/i.test(String(hit.className))) return null;
      return 'text';
    }
    var b = t.closest('button, a, [role="button"], input, ytm-searchbox, .searchbox, [class*="searchbox"], [class*="search-box"], ytm-voice-search-button');
    if (!b) return null;
    if (isMic(b)) return 'voice';
    if (b.matches('input[type="search"], input[name="search_query"], ytm-searchbox, .searchbox, [class*="searchbox"], [class*="search-box"]')
        || (b.tagName === 'INPUT' && /buscar|search/i.test(b.getAttribute('placeholder') || '')) || b.closest('ytm-searchbox, [class*="searchbox"]')) return 'text';
    return null;
  };
  var grab = function (e) {
    var k = searchTarget(e.target);
    if (!k) return;
    e.preventDefault(); e.stopImmediatePropagation();
    if (e.type === 'click' || e.type === 'focusin') {
      try { if (e.target.blur) e.target.blur(); } catch (x) {}
      try { B.nativeSearch(k === 'voice'); } catch (x) {}
    }
  };
  ['pointerdown', 'touchstart', 'mousedown'].forEach(function (t) {
    window.addEventListener(t, function (e) { if (searchTarget(e.target)) { e.stopImmediatePropagation(); if (e.cancelable && t !== 'touchstart') e.preventDefault(); } }, { capture: true, passive: false });
  });
  /* diagnóstico: qué se toca, qué cambia en la página */
  var dlog = function (m) { try { B.dbg(String(m).slice(0, 400)); } catch (x) {} };
  var desc = function (el) {
    var out = [], n = 0;
    while (el && el.nodeType === 1 && n < 6) {
      var s2 = el.tagName.toLowerCase();
      if (el.id) s2 += '#' + el.id;
      if (typeof el.className === 'string' && el.className.trim()) s2 += '.' + el.className.trim().split(/\s+/).slice(0, 3).join('.');
      var al = el.getAttribute && (el.getAttribute('aria-label') || el.getAttribute('placeholder'));
      if (al) s2 += '[' + al.slice(0, 30) + ']';
      out.push(s2); el = el.parentElement || (el.getRootNode && el.getRootNode().host); n++;
    }
    return out.join(' < ');
  };
  window.addEventListener('click', function (e) { dlog('TAP ' + (searchTarget(e.target) || '-') + ' :: ' + desc(e.target)); }, true);
  window.addEventListener('focusin', function (e) { dlog('FOCUS ' + desc(e.target)); }, true);
  /* red de seguridad: si YouTube abre su buscador (#searching) con su cabecera escondida, se vuelve y se abre el nuestro */
  window.addEventListener('hashchange', function () {
    if (location.hash === '#searching' && document.documentElement.classList.contains('garbi-nt')) {
      try { history.back(); } catch (x) {}
      try { B.nativeSearch(false); } catch (x) {}
    }
  });
  var lastHref = location.href;
  setInterval(function () { if (location.href !== lastHref) { lastHref = location.href; dlog('URL ' + lastHref); } }, 300);
  try {
    new MutationObserver(function (ms) {
      ms.forEach(function (m) {
        if (m.type === 'attributes') dlog('CLASS ' + m.target.tagName.toLowerCase() + ' = ' + String(m.target.className).replace(/garbi-[a-z]+/g, '').trim().slice(0, 160));
        else m.addedNodes.forEach(function (nd) { if (nd.nodeType === 1) dlog('ADD ' + desc(nd)); });
      });
    }).observe(document.body || document.documentElement, { attributes: true, attributeFilter: ['class'], childList: true });
  } catch (x) {}
  window.addEventListener('error', function (e) { dlog('JSERR ' + (e.message || '') + ' @' + (e.filename || '').split('/').pop() + ':' + e.lineno); });
  window.addEventListener('click', grab, true);
  window.addEventListener('focusin', grab, true);
  /* menús y hojas de YouTube (⋮ de un vídeo, etc.): salen desde abajo y la barra de la app los tapaba;
     mientras estén abiertos (la dirección acaba en #bottom-sheet, #menu…) la barra se aparta */
  var sheetOn = false;
  var chkSheet = function () {
    var on = /^#(bottom-sheet|menu|dialog|modal|sheet|panel)/i.test(location.hash || '');
    if (on !== sheetOn) { sheetOn = on; try { B.ytSheet(on); } catch (e) {} }
  };
  window.addEventListener('hashchange', chkSheet);
  window.addEventListener('popstate', chkSheet);
  setInterval(chkSheet, 200);
  var sentAv = '';
  setInterval(function () {
    /* solo la foto de TU cuenta: botón de cuenta de la cabecera o pestaña «Tú» de abajo (no las de los canales) */
    var im = document.querySelector('ytm-topbar-menu-button-renderer img, .topbar-menu-button-avatar-button img, ytm-pivot-bar-renderer ytm-pivot-bar-item-renderer img');
    var src = im && (im.currentSrc || im.src);
    if (src && !/^https?:|^\/\//.test(src)) src = '';
    if (!src && document.querySelector('ytm-topbar-menu-button-renderer, ytm-pivot-bar-renderer')
        && !/SAPISID=|LOGIN_INFO=/.test(document.cookie)) src = 'none';
    if (src && src !== sentAv) { sentAv = src; try { B.avatar(src === 'none' ? '' : src); } catch (e) {} }
    try { if (document.title) B.pageTitle(document.title); } catch (e) {}
  }, 1500);
  /* en Inicio, si YouTube no pone su fila de pestañas, se deja hueco para la nuestra */
  setInterval(function () {
    /* sin sesión no hay fila de pestañas: ni la nuestra ni el hueco de la de YouTube */
    var anon = !/SAPISID=|LOGIN_INFO=/.test(document.cookie);
    document.documentElement.classList.toggle('garbi-anon', anon);
    if (anon && !document.getElementById('garbi-anon-css')) {
      var ac = document.createElement('style'); ac.id = 'garbi-anon-css';
      ac.textContent = 'html.garbi-anon.garbi-nh ytm-feed-filter-chip-bar-renderer{display:none!important}';
      (document.head || document.documentElement).appendChild(ac);
    }
    var on = !anon && document.documentElement.classList.contains('garbi-nh') && !document.querySelector('ytm-feed-filter-chip-bar-renderer');
    var sp = document.getElementById('garbi-chipspace');
    if (!on) { if (sp) sp.remove(); return; }
    if (sp && sp.isConnected) return;
    var host = document.querySelector('ytm-browse .page-container, ytm-browse, .page-container');
    if (!host) return;
    sp = document.createElement('div'); sp.id = 'garbi-chipspace'; sp.style.cssText = 'height:48px;flex:none';
    host.insertBefore(sp, host.firstChild);
  }, 400);
})();


/* «Compartir» de la página de vídeo y de los Shorts: la hoja de compartir de la app */
(function () {
  if (window.__garbiShare) return;
  window.__garbiShare = 1;
  var B = window.GarbiBridge;
  if (!B || !B.shareSheet) return;
  var curId = function () {
    var m = location.pathname.match(/^\/shorts\/([\w-]{6,})/);
    if (m) return { id: m[1], s: true };
    try { var v = new URLSearchParams(location.search).get('v'); if (v) return { id: v, s: false }; } catch (e) {}
    return null;
  };
  var isShare = function (t) {
    var b = t && t.closest && t.closest('button, [role="button"], ytm-button-renderer, yt-button-view-model, ytm-menu-service-item-renderer, ytm-menu-navigation-item-renderer, .menu-item');
    if (!b) return false;
    var lb = (b.getAttribute('aria-label') || '').trim();
    var tx = (b.textContent || '').trim();
    return /^(compartir|share|partager|partekatu)\b|^(分享|शेयर)/i.test(lb) || /^(compartir|share|partager|partekatu|分享|शेयर करें)$/i.test(tx);
  };
  var fire = function (e) {
    if (!isShare(e.target)) return;
    var c = curId();
    if (!c) return;
    e.preventDefault(); e.stopImmediatePropagation();
    if (e.type !== 'click') return;
    var title = '';
    try {
      var h = document.querySelector('.slim-video-metadata-title, .slim-video-information-title, h2.slim-video-information-title, ytm-reel-player-overlay-renderer h2, .reel-player-header-renderer-title');
      title = (h && h.textContent.trim()) || document.title;
    } catch (x) { title = document.title; }
    try { B.shareSheet(c.id, title, c.s); } catch (x) {}
  };
  ['pointerdown', 'mousedown'].forEach(function (t) { window.addEventListener(t, function (e) { if (isShare(e.target) && curId()) e.stopImmediatePropagation(); }, true); });
  window.addEventListener('click', fire, true);
})();

/* ======================================================================
   Interfaz de la app oficial (2): página del vídeo, «Guardar en…»,
   acciones en las tarjetas de Inicio e información de los comentarios.
   Si algo de la página no se encuentra, se deja lo de YouTube tal cual.
   ====================================================================== */
(function () {
  if (window.__garbiOfficial2) return;
  /* en la hoja de comentarios de los avisos y en el reproductor no se toca la página:
     aquí se escondía el bloque que esa hoja necesita para abrir los comentarios (pantalla negra cargando) */
  if (window.__garbiRole === 'comments' || window.__garbiRole === 'player') return;
  window.__garbiOfficial2 = 1;
  var B = window.GarbiBridge;
  if (!B || !/(^|\.)youtube\.com$/.test(location.hostname) || /^music\./.test(location.hostname)) return;
  var NS = 'http://www.w3.org/2000/svg';
  var P = {
    like: 'M18.77 11h-4.23l1.52-4.94C16.38 5.03 15.54 4 14.38 4c-.58 0-1.14.24-1.52.65L7 11H3v10h14.43c1.06 0 1.98-.67 2.19-1.61l1.34-6C21.23 12.15 20.18 11 18.77 11zM7 20H4v-8h3v8zm12.98-6.83-1.34 6c-.1.48-.61.83-1.21.83H8v-8.61l5.6-6.06c.19-.21.48-.33.78-.33.26 0 .5.11.63.3.07.1.15.26.09.47l-1.52 4.94-.4 1.29h5.58c.41 0 .8.17 1.03.46.13.15.26.4.19.71z',
    likeOn: 'M3 11h3v10H3V11zm15.77 0h-4.23l1.52-4.94C16.38 5.03 15.54 4 14.38 4c-.58 0-1.14.24-1.52.65L7 11v10h10.43c1.06 0 1.98-.67 2.19-1.61l1.34-6c.27-1.24-.78-2.39-2.19-2.39z',
    comment: 'M8 7h8v1H8zm0 3h8v1H8zm0 3h5v1H8zM5 3v13h3v4.8l6.04-4.8H19V3H5zm13 12h-4.31L9 18.73V15H6V4h12v11z',
    save: 'M17 4v15.26l-5-2.15-5 2.15V4h10m1-1H6v18l6-2.58L18 21V3z',
    saveOn: 'M6 3h12v18l-6-2.58L6 21V3z',
    share: 'M15 5.63 20.66 12 15 18.37V15h-1c-3.96 0-7.14 1-9.75 3.09 1.84-4.07 5.11-6.4 9.89-7.1l.86-.13V5.63M14 3v6C6.22 10.13 3.11 15.33 2 21c2.78-3.97 6.44-6 12-6v6l8-9-8-9z',
    more: 'M12 16.5c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5-1.5-.67-1.5-1.5.67-1.5 1.5-1.5zM10.5 12c0 .83.67 1.5 1.5 1.5s1.5-.67 1.5-1.5-.67-1.5-1.5-1.5-1.5.67-1.5 1.5zm0-6c0 .83.67 1.5 1.5 1.5s1.5-.67 1.5-1.5-.67-1.5-1.5-1.5-1.5.67-1.5 1.5z',
    bell: 'M10 20h4c0 1.1-.9 2-2 2s-2-.9-2-2zm10-2.65V19H4v-1.65l2-1.88v-5.15C6 7.4 7.56 5.1 10 4.34v-.38c0-1.42 1.49-2.5 2.99-1.76.65.32 1.01 1.03 1.01 1.76v.39c2.44.75 4 3.06 4 5.98v5.15l2 1.87zm-1 .42-2-1.88v-5.47c0-2.47-1.19-4.36-3.13-5.1-1.26-.53-2.64-.5-3.84.03C8.15 6.11 7 7.99 7 10.42v5.47l-2 1.88V18h14v-.23z',
    down: 'M12 15.7 5.6 9.4l.7-.7 5.7 5.6 5.7-5.6.7.7z',
    info: 'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 19c-4.96 0-9-4.04-9-9s4.04-9 9-9 9 4.04 9 9-4.04 9-9 9zM11.5 7h1v1.5h-1zm0 3.5h1V17h-1z',
    list: 'M22 7H2v1h20V7zm-9 5H2v-1h11v1zm0 4H2v-1h11v1zm2 3v-8l7 4-7 4z',
    plus: 'M20 12h-8v8h-1v-8H3v-1h8V3h1v8h8v1z'
  };
  var svg = function (d, sz, rot) {
    var s = document.createElementNS(NS, 'svg');
    s.setAttribute('viewBox', '0 0 24 24'); s.setAttribute('width', sz || 24); s.setAttribute('height', sz || 24);
    s.style.cssText = 'display:block;fill:currentColor;flex:none' + (rot ? ';transform:rotate(180deg)' : '');
    var p = document.createElementNS(NS, 'path'); p.setAttribute('d', d); s.appendChild(p); return s;
  };
  var el = function (tag, cls, txt) { var e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; };
  var snack = function (m) { try { B.snack(m); } catch (e) {} };

  /* ---------- estilos ---------- */
  var st = el('style'); st.id = 'garbi-off2';
  st.textContent = [
    '.garbi-hid{display:none!important}',
    '#garbi-wi{padding:12px 12px 4px;color:#f1f1f1;font-family:Roboto,Arial,sans-serif;background:#0f0f0f}',
    '#garbi-wi .gw-t{font-size:16px;font-weight:700;line-height:22px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;letter-spacing:-.1px}',
    '#garbi-wi .gw-m{display:flex;align-items:center;gap:8px;font-size:12px;color:#aaa;margin-top:4px;line-height:16px}',
    '#garbi-wi .gw-mt{flex:1;min-width:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-wi .gw-mt b{color:#f1f1f1;font-weight:500;margin-right:8px}',
    '#garbi-wi .gw-more{color:#f1f1f1;font-weight:500;flex:none}',
    '#garbi-wi .gw-r{display:flex;align-items:center;margin-top:12px;gap:4px}',
    '#garbi-wi .gw-av{width:32px;height:32px;border-radius:50%;background:#333;object-fit:cover;flex:none}',
    '#garbi-wi .gw-sub{display:flex;align-items:center;gap:2px;height:32px;padding:0 10px;border-radius:16px;background:rgba(255,255,255,.1);margin-left:8px;color:#f1f1f1;font-size:14px;font-weight:500}',
    '#garbi-wi .gw-sub.gw-no{background:#f1f1f1;color:#0f0f0f;padding:0 14px}',
    '#garbi-wi .gw-sp{flex:1}',
    '#garbi-wi .gw-i{width:40px;height:40px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#f1f1f1;position:relative}',
    '#garbi-wi .gw-i:active,#garbi-wi .gw-sub:active,.garbi-fa i:active{background:rgba(255,255,255,.18)}',
    '#garbi-wi .gw-i.gw-on{color:#fff}',
    '#garbi-wi .gw-cc{margin:12px 0 8px;padding:12px;border-radius:12px;background:#272727}',
    '#garbi-wi .gw-cc:active{background:#333}',
    '#garbi-wi .gw-ch{font-size:14px;display:flex;align-items:baseline;gap:6px}',
    '#garbi-wi .gw-ch b{font-weight:700}',
    '#garbi-wi .gw-cn{font-size:12px;color:#aaa}',
    '#garbi-wi .gw-cr{display:flex;align-items:center;gap:10px;margin-top:10px}',
    '#garbi-wi .gw-ca{width:24px;height:24px;border-radius:50%;background:#f4511e;object-fit:cover;flex:none;display:flex;align-items:center;justify-content:center;font-size:13px;color:#fff}',
    '#garbi-wi .gw-ci{flex:1;height:30px;border-radius:15px;background:rgba(255,255,255,.08);color:#aaa;font-size:12px;display:flex;align-items:center;padding:0 12px}',
    'html:has(#garbi-wi) ytm-comments-entry-point-header-renderer{display:none!important}',
    '.garbi-pop2{animation:garbiPop2 .35s cubic-bezier(.2,1.6,.4,1)}',
    '@keyframes garbiWiIn{from{opacity:0}to{opacity:1}}',
    '#garbi-wi .gw-av{transition:opacity .2s}#garbi-wi .gw-av:not([src]){opacity:0}',
    '@keyframes garbiPop2{0%{transform:scale(1)}40%{transform:scale(1.3)}100%{transform:scale(1)}}',
    'ytm-comments-entry-point-header-renderer{border-radius:12px!important;background:#272727!important;margin:8px 12px!important;overflow:hidden}',
    '.garbi-fa{display:flex;align-items:center;gap:0;flex:none;margin-left:4px}',
    '.garbi-card{padding:12px 12px 10px;font-family:Roboto,Arial,sans-serif;color:#f1f1f1;cursor:pointer}',
    '.garbi-card .gc-t{font-size:16px;line-height:22px;font-weight:500;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}',
    '.garbi-card .gc-r{display:flex;align-items:center;margin-top:10px;gap:10px}',
    '.garbi-card .gc-av{width:36px;height:36px;border-radius:50%;object-fit:cover;background:#3f3f3f;flex:none}',
    '.garbi-card .gc-i{flex:1;min-width:0}',
    '.garbi-card .gc-c{font-size:14px;color:#aaa;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '.garbi-card .gc-m{display:flex;align-items:center;gap:8px;font-size:14px;color:#aaa;margin-top:1px;white-space:nowrap}',
    '.garbi-card .gc-m svg{margin-right:-5px}',
    '.garbi-card .garbi-fa i{width:38px;height:38px}',
    /* aspecto de Inicio: fondo casi negro y cada bloque en una tarjeta gris con esquinas redondas */
    'html.garbi-nh body,html.garbi-nh ytm-app,html.garbi-nh ytm-browse,html.garbi-nh .page-container{background:#0f0f0f!important}',
    /* el hueco bajo el contenido, del mismo color que el fondo (antes se veía negro puro) */
    'html.garbi-nh,html.garbi-nb,html.garbi-nt{background:#0f0f0f!important}','html.garbi-nh body{min-height:100vh!important}',
    'html.garbi-nh ytm-rich-item-renderer,html.garbi-nh ytm-rich-section-renderer{background:#1f1f1f!important;border-radius:18px!important;overflow:hidden!important;margin:0 0 14px!important}',
    'html.garbi-nh ytm-rich-item-renderer .media-item-thumbnail-container,html.garbi-nh ytm-rich-item-renderer .media-item-thumbnail-container img{border-radius:0!important}',
    /* al pulsar una tarjeta: fuera el sombreado a trozos de YouTube (solo cogía la zona del título, sin las esquinas);
       en su lugar se aclara la tarjeta ENTERA, con sus esquinas redondeadas */
    'html.garbi-nh ytm-rich-item-renderer,html.garbi-nh ytm-rich-item-renderer *{-webkit-tap-highlight-color:transparent!important}',
    'html.garbi-nh ytm-rich-item-renderer yt-touch-feedback-shape,html.garbi-nh ytm-rich-item-renderer .yt-spec-touch-feedback-shape,html.garbi-nh ytm-rich-item-renderer [class*="touch-feedback"],html.garbi-nh ytm-rich-item-renderer [class*="TouchFeedback"]{display:none!important}',
    'html.garbi-nh ytm-rich-item-renderer :not(img):not(video):active,html.garbi-nh ytm-rich-item-renderer :not(img):not(video):focus,html.garbi-nh ytm-rich-item-renderer [class*="pressed"]{background-color:transparent!important;background-image:none!important;box-shadow:none!important}',
    'html.garbi-nh ytm-rich-item-renderer{transition:background-color .14s ease!important}',
    'html.garbi-nh ytm-rich-item-renderer:active{background:#2e2e2e!important}',
    /* fotos de los canales: siempre redondas */
    'ytm-channel-thumbnail-with-link-renderer img,ytm-profile-icon img,yt-avatar-shape img,.yt-spec-avatar-shape img,.yt-spec-avatar-shape__image,.ytAvatarShapeHost img,ytm-backstage-post-renderer ytm-profile-icon img{border-radius:50%!important}',
    'html.garbi-nh ytm-rich-section-renderer ytm-reel-shelf-renderer,html.garbi-nh ytm-rich-section-renderer ytm-shelf-renderer{background:transparent!important}',
    'html.garbi-nh ytm-rich-section-renderer h2,html.garbi-nh ytm-rich-section-renderer .reel-shelf-title-wrapper h2{font-family:"Roboto Condensed","sans-serif-condensed",Roboto,sans-serif!important;font-weight:700!important;font-size:22px!important;letter-spacing:-.2px}',
    'html.garbi-nh ytm-rich-item-renderer.garbi-c2 .media-item-metadata,html.garbi-nh ytm-rich-item-renderer.garbi-c2 .details{padding:0!important}',
    '.garbi-fa i{width:34px;height:34px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#f1f1f1;font-style:normal}',
    '.garbi-ci{display:inline-flex;align-items:center;justify-content:center;width:36px;height:36px;border-radius:50%;color:#f1f1f1;margin-left:auto;vertical-align:middle}',
    '#garbi-sh{position:fixed;inset:0;z-index:2147483600;background:rgba(0,0,0,.6);animation:gshIn .16s both;font-family:Roboto,Arial,sans-serif}',
    '@keyframes gshIn{from{opacity:0}}',
    '#garbi-sh .gs-p{position:absolute;left:0;right:0;bottom:0;max-height:70vh;overflow:auto;background:#212121;border-radius:14px 14px 0 0;color:#f1f1f1;padding:8px 0 12px;animation:gshUp .28s cubic-bezier(.2,0,0,1) both}',
    'html.garbi-nb #garbi-sh .gs-p{padding-bottom:64px}',
    '@keyframes gshUp{from{transform:translateY(100%)}}',
    '#garbi-sh .gs-h{width:36px;height:4px;border-radius:2px;background:rgba(255,255,255,.4);margin:0 auto 10px}',
    '#garbi-sh .gs-ti{font-size:16px;font-weight:500;padding:4px 16px 10px}',
    '#garbi-sh .gs-tx{font-size:14px;color:#aaa;line-height:20px;padding:0 16px 8px}',
    '#garbi-sh .gs-tx a{color:#3ea6ff}',
    '#garbi-sh .gs-row{display:flex;align-items:center;gap:14px;padding:8px 16px;min-height:44px}',
    '#garbi-sh .gs-row:active{background:rgba(255,255,255,.1)}',
    '#garbi-sh .gs-th{width:64px;height:36px;border-radius:6px;background:#3f3f3f;display:flex;align-items:center;justify-content:center;color:#aaa;flex:none}',
    '#garbi-sh .gs-n{flex:1;min-width:0}',
    '#garbi-sh .gs-n div:first-child{font-size:14px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-sh .gs-n div+div{font-size:12px;color:#aaa;margin-top:2px}',
    '#garbi-sh .gs-btn{display:flex;align-items:center;justify-content:center;gap:6px;height:40px;margin:10px 16px 0;border-radius:20px;background:rgba(255,255,255,.1);font-size:14px;font-weight:500}',
    '#garbi-sh .gs-btn.gs-pri{background:#f1f1f1;color:#0f0f0f}',
    '#garbi-sh input{width:calc(100% - 32px);margin:4px 16px 0;background:transparent;border:0;border-bottom:1px solid #3ea6ff;color:#f1f1f1;font-size:16px;padding:8px 0;outline:none}',
    '#garbi-sh .gs-load{padding:24px;text-align:center;color:#aaa;font-size:13px}'
  ].join('\n');
  var putSt = function () { if (!st.isConnected && (document.head || document.documentElement)) (document.head || document.documentElement).appendChild(st); };
  putSt();

  /* ---------- InnerTube con la sesión de la página ---------- */
  var IT = {
    sap: function () { var m = document.cookie.match(/(?:^|;\s*)(?:SAPISID|__Secure-3PAPISID)=([^;]+)/); return m ? m[1] : ''; },
    hash: function (sap) {
      var ts = Math.floor(Date.now() / 1000), o = location.origin;
      return crypto.subtle.digest('SHA-1', new TextEncoder().encode(ts + ' ' + sap + ' ' + o)).then(function (b) {
        var h = Array.prototype.map.call(new Uint8Array(b), function (x) { return ('0' + x.toString(16)).slice(-2); }).join('');
        return 'SAPISIDHASH ' + ts + '_' + h;
      });
    },
    call: function (ep, body, web) {
      var sap = IT.sap();
      if (!sap) return Promise.reject('login');
      var cfg = window.ytcfg && ytcfg.get ? ytcfg : null;
      var key = cfg ? cfg.get('INNERTUBE_API_KEY') : '';
      var ctx = cfg ? cfg.get('INNERTUBE_CONTEXT') : null;
      if (!ctx) return Promise.reject('cfg');
      /* web: pedirlo como la web de ordenador (trae datos que la del móvil ya no da, como la fecha de los vídeos) */
      if (web) { try { ctx = JSON.parse(JSON.stringify(ctx)); ctx.client.clientName = 'WEB'; ctx.client.clientVersion = '2.20251201.01.00'; delete ctx.client.clientFormFactor; } catch (e) {} }
      body.context = ctx;
      return IT.hash(sap).then(function (auth) {
        return fetch('/youtubei/v1/' + ep + '?prettyPrint=false' + (key ? '&key=' + key : ''), {
          method: 'POST', credentials: 'include',
          headers: { 'Content-Type': 'application/json', 'Authorization': auth, 'X-Origin': location.origin, 'X-Goog-AuthUser': '0',
            'X-Youtube-Client-Name': web ? '1' : String(cfg.get('INNERTUBE_CONTEXT_CLIENT_NAME') || 2), 'X-Youtube-Client-Version': web ? ctx.client.clientVersion : String(cfg.get('INNERTUBE_CONTEXT_CLIENT_VERSION') || '') },
          body: JSON.stringify(body)
        }).then(function (r) { if (!r.ok) throw r.status; return r.json(); });
      });
    }
  };
  var needLogin = function (e) { snack(e === 'login' ? __garbiT('Inicia sesión para hacer eso') : __garbiT('No se ha podido hacer, inténtalo otra vez')); };

  /* ---------- vídeo siguiente: el que elige YouTube para la reproducción automática ----------
     Antes se cogía el primer vídeo de la lista de relacionados. Ahora se pregunta a YouTube cuál pondría él después
     (lo mismo que hace su aplicación). Con música eso es su «Mix»: una lista sin fin del mismo estilo; mientras se
     siga en ella, cada siguiente sale de esa lista, así que detrás de una canción vienen más canciones. Si se elige a
     mano otro vídeo, se sale del Mix y se empieza de nuevo. Sin respuesta, queda el método de antes. */
  /* ---------- Imágenes en los cuadros de texto ----------
     La app acepta imágenes del teclado (tecla GIF, pegatinas) y del portapapeles. En un cuadro que admite contenido
     (editable) la imagen se mete dentro; en un cuadro de solo texto se enseña pegada al cuadro y, si el teclado da la
     dirección de la imagen, esa dirección se escribe en el texto. */
  (function () {
    if (window.__garbiImgIn || window.top !== window) return;
    var last = null, ed = function (t) { return !!t && (t.tagName === 'TEXTAREA' || (t.tagName === 'INPUT' && /^(text|search|url|)$/i.test(t.type || '')) || t.isContentEditable); };
    document.addEventListener('focusin', function (e) { if (ed(e.target)) last = e.target; }, true);
    var say = function (m) { try { window.GarbiBridge.snack(m); } catch (e) {} };
    var put = function (src, link) {
      var t = document.activeElement; if (!ed(t)) t = last;
      if (!ed(t) || !t.isConnected) { say(__garbiT('Toca primero el cuadro de texto')); return; }
      var u = src || link; if (!u) { say(__garbiT('El teclado no ha dado la imagen')); return; }
      if (t.isContentEditable) {
        try { t.focus(); } catch (e) {}
        var ok = false; try { ok = document.execCommand('insertImage', false, u); } catch (e) {}
        if (!ok) { var i0 = document.createElement('img'); i0.src = u; i0.style.maxWidth = '160px'; t.appendChild(i0); }
        try { t.dispatchEvent(new Event('input', { bubbles: true })); } catch (e) {}
        return;
      }
      if (link) {
        try { t.focus(); } catch (e) {}
        var txt = (t.value && !/\s$/.test(t.value) ? ' ' : '') + link + ' ', done = false;
        try { done = document.execCommand('insertText', false, txt); } catch (e) {}
        if (!done) { try { var p0 = t.selectionStart == null ? t.value.length : t.selectionStart; t.setRangeText(txt, p0, t.selectionEnd == null ? p0 : t.selectionEnd, 'end'); t.dispatchEvent(new Event('input', { bubbles: true })); } catch (e) {} }
      }
      var host = t.parentElement; if (!host) return;
      var box = null; for (var c = host.firstElementChild; c; c = c.nextElementSibling) if (c.className === 'garbi-imgin') box = c;
      if (!box) { box = document.createElement('div'); box.className = 'garbi-imgin'; box.style.cssText = 'display:flex;gap:10px;flex-wrap:wrap;padding:10px 0 4px'; host.appendChild(box); }
      var w = document.createElement('div'); w.style.cssText = 'position:relative';
      var im = document.createElement('img'); im.src = u; im.alt = ''; im.style.cssText = 'display:block;height:96px;max-width:170px;border-radius:10px;object-fit:cover;background:rgba(128,128,128,.2)';
      var x = document.createElement('div'); x.textContent = '\u2715'; x.setAttribute('role', 'button');
      x.style.cssText = 'position:absolute;top:-7px;right:-7px;width:24px;height:24px;border-radius:50%;background:rgba(0,0,0,.8);color:#fff;font:13px/24px Roboto,Arial,sans-serif;text-align:center';
      ['mousedown', 'touchstart'].forEach(function (n) { x.addEventListener(n, function (e) { e.preventDefault(); e.stopPropagation(); }, true); });
      x.addEventListener('click', function (e) { e.preventDefault(); e.stopPropagation(); w.remove(); }, true);
      w.appendChild(im); w.appendChild(x); box.appendChild(w);
    };
    window.__garbiImgIn = put;
    document.addEventListener('paste', function (e) {
      var it = e.clipboardData && e.clipboardData.items; if (!it) return;
      for (var i = 0; i < it.length; i++) if (/^image\//.test(it[i].type)) {
        var f = it[i].getAsFile(); if (!f) continue;
        e.preventDefault();
        var r = new FileReader(); r.onload = function () { put(String(r.result || ''), ''); }; r.readAsDataURL(f);
        return;
      }
    }, true);
  })();

  /* ---------- Editar tus comentarios ----------
     La web del móvil no deja editar un comentario propio. De los datos que manda YouTube con los comentarios se apunta,
     para cada comentario tuyo, el permiso para editarlo (solo los tuyos lo traen); al abrir el menú ⋮ de uno de ellos se
     añade «Editar», que abre un cuadro con su texto y lo guarda en YouTube. */
  (function () {
    var role = window.__garbiRole;
    if (role !== 'watch' && role !== 'comments') return;
    var MY = window.__garbiMyComments = window.__garbiMyComments || {};       // id del comentario → { text, params }
    var TXT = {};                                                             // id → texto (de cualquier comentario)
    var tx = function (o) { return !o ? '' : typeof o === 'string' ? o : o.simpleText || (o.runs || []).map(function (r) { return r.text || ''; }).join('') || (typeof o.content === 'string' ? o.content : ''); };
    var b64 = function (s) { try { s = s.replace(/-/g, '+').replace(/_/g, '/').replace(/%3D/gi, '='); while (s.length % 4) s += '='; return atob(s); } catch (e) { return ''; } };
    window.__garbiCScan = function (root) {
      var params = [];
      (function walk(o, d, cid) {
        if (!o || typeof o !== 'object' || d > 60) return;
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) walk(o[i], d + 1, cid); return; }
        if (typeof o.commentId === 'string') {
          cid = o.commentId;
          var t = tx(o.contentText) || (o.content && tx(o.content)) || '';
          if (t && !TXT[cid]) TXT[cid] = t;
        }
        if (typeof o.updateCommentParams === 'string') params.push({ p: o.updateCommentParams, cid: cid || '' });
        for (var k in o) if (o.hasOwnProperty(k) && o[k] && typeof o[k] === 'object') walk(o[k], d + 1, cid);
      })(root, 0, '');
      params.forEach(function (x) {
        /* el permiso lleva dentro el código del comentario: así se sabe de cuál es aunque venga en otra parte */
        var raw = b64(decodeURIComponent(x.p)), ids = raw.match(/Ug[\w-]{18,}/g) || [], id = '';
        for (var i = 0; i < ids.length && !id; i++) if (TXT[ids[i]] !== undefined || ids[i] === x.cid) id = ids[i];
        if (!id) id = x.cid || ids[0] || '';
        if (id) MY[id] = { params: x.p, text: TXT[id] || (MY[id] && MY[id].text) || '' };
      });
      for (var id2 in MY) if (!MY[id2].text && TXT[id2]) MY[id2].text = TXT[id2];
    };
    var norm = function (s) { return String(s || '').replace(/\s+/g, ' ').trim(); };
    /* La web del móvil no trae el permiso de edición. Se piden los comentarios del vídeo como la web de ordenador
       (que sí lo trae para los tuyos), ordenados por «Más recientes», unas pocas páginas, hasta dar con el tuyo. */
    var vidNow = function () { var m = location.pathname.match(/^\/shorts\/([\w-]{11})/); if (m) return m[1]; try { return new URLSearchParams(location.search).get('v') || ''; } catch (e) { return ''; } };
    var findAll = function (o, key, out, d) {
      out = out || []; d = d || 0;
      if (!o || typeof o !== 'object' || d > 60) return out;
      if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) findAll(o[i], key, out, d + 1); return out; }
      for (var k in o) { if (!o.hasOwnProperty(k)) continue; if (k === key) out.push(o[k]); if (o[k] && typeof o[k] === 'object') findAll(o[k], key, out, d + 1); }
      return out;
    };
    var tokOf = function (x) { var c = findAll(x, 'continuationCommand')[0]; return c && c.token || ''; };
    var webFetch = {}, ELOG = [], RAW = [];
    var elog = function (s) { ELOG.push(s); if (ELOG.length > 40) ELOG.shift(); };
    var fetchMine = function (wantText) {
      var vid = vidNow(); if (!vid) { elog('sin código de vídeo en ' + location.pathname); return Promise.reject('vid'); }
      var key = vid;
      if (webFetch[key]) return webFetch[key];
      ELOG = []; RAW = [];
      elog('vídeo ' + vid + ' · busco «' + norm(wantText).slice(0, 60) + '»');
      var found = function () { for (var id in MY) if (MY[id].text && norm(MY[id].text) === norm(wantText)) return true; return false; };
      var keep = function (k) { try { RAW.push(JSON.stringify(k)); if (RAW.length > 8) RAW.shift(); } catch (e) {} };
      webFetch[key] = IT.call('next', { videoId: vid }, true).then(function (j) {
        elog('1) web: ' + Object.keys(j || {}).join(','));
        /* el bloque de comentarios y su primera página */
        var secs = findAll(j, 'itemSectionRenderer'), tok = '';
        for (var i = 0; i < secs.length && !tok; i++) if (/comment/i.test(String(secs[i].sectionIdentifier || secs[i].targetId || ''))) tok = tokOf(secs[i]);
        if (!tok) { var ep = findAll(j, 'engagementPanelSectionListRenderer'); for (var e = 0; e < ep.length && !tok; e++) if (/comment/i.test(JSON.stringify(ep[e]).slice(0, 600))) tok = tokOf(ep[e]); }
        elog('   bloque de comentarios: ' + (tok ? 'sí' : 'NO') + ' · secciones ' + secs.length);
        if (!tok) throw 'sin comentarios';
        return IT.call('next', { continuation: tok }, true);
      }).then(function (j) {
        keep(j); window.__garbiCScan(j);
        elog('2) primera página: textos ' + Object.keys(TXT).length + ' · permisos ' + Object.keys(MY).length);
        if (found()) return true;
        /* «Más recientes» */
        var subs = findAll(j, 'sortFilterSubMenuRenderer'), tok = '';
        (subs[0] && subs[0].subMenuItems || []).forEach(function (it) { if (!tok && /reciente|newest|nuev/i.test(String(it.title || ''))) tok = tokOf(it); });
        if (!tok) { var it2 = subs[0] && subs[0].subMenuItems && subs[0].subMenuItems[1]; if (it2) tok = tokOf(it2); }
        elog('   «Más recientes»: ' + (tok ? 'sí' : 'NO') + ' · opciones ' + ((subs[0] && subs[0].subMenuItems || []).map(function (s) { return s.title; }).join(' / ')));
        if (!tok) return false;
        var pages = 0;
        var next = function (t) {
          return IT.call('next', { continuation: t }, true).then(function (k) {
            keep(k); window.__garbiCScan(k);
            elog('3) página ' + (pages + 1) + ': textos ' + Object.keys(TXT).length + ' · permisos ' + Object.keys(MY).length + ' · ¿está el mío? ' + (function () { for (var i in TXT) if (norm(TXT[i]) === norm(wantText)) return 'sí (' + i + ')'; return 'no'; })());
            if (found() || ++pages >= 6) return found();
            var items = findAll(k, 'continuationItemRenderer'), nt = items.length ? tokOf(items[items.length - 1]) : '';
            return nt ? next(nt) : false;
          });
        };
        return next(tok);
      });
      webFetch[key].catch(function (e) { elog('ERROR: ' + String(e && e.message || e).slice(0, 120)); delete webFetch[key]; });
      return webFetch[key];
    };
    /* GIF en los comentarios. La web del móvil solo recibe «Los GIFs no se admiten en este dispositivo» (sin dirección
       de la imagen). Pidiendo los comentarios como web de ordenador sí viene la dirección (firmada) de cada GIF, con el
       código del comentario dentro: https://i.ytimg.com/c_exp/<comentario>/<imagen>_webp_animated….webp
       Solo se pregunta cuando hay algún aviso de esos a la vista, página a página, hasta dar con el comentario. */
    (function () {
      var G = {}, C = {}, RT = {}, st = { vid: '', next: '', pages: 0, busy: false, started: false, done: false, fail: 0, rp: {}, rb: {} };
      var absorb = function (j) {
        findAll(j, 'commentEntityPayload').forEach(function (p) { var pr = p && p.properties || {}; if (pr.commentId) C[pr.commentId] = { a: norm(p.author && p.author.displayName), t: norm(pr.content && pr.content.content) }; });
        findAll(j, 'commentImageAttachmentViewModel').forEach(function (v) {
          var s = v && v.image && v.image.sources && v.image.sources[0]; if (!s || !s.url) return;
          var m = /\/c_exp\/([^\/]+)\//.exec(s.url); if (!m) return;
          var id = m[1]; try { id = decodeURIComponent(id); } catch (e) {}
          G[id] = { url: s.url, w: v.width || s.width || 0, h: v.height || s.height || 0 };
        });
        findAll(j, 'commentThreadRenderer').forEach(function (th) {
          var cv = th.commentViewModel && (th.commentViewModel.commentViewModel || th.commentViewModel), id = cv && cv.commentId || '';
          var rr = th.replies && th.replies.commentRepliesRenderer;
          if (!id && rr) { var m = /comment-replies-item-(.+)$/.exec(String(rr.targetId || '')); if (m) id = m[1]; }
          var t = rr ? tokOf(rr) : ''; if (id && t && !st.rp[id]) RT[id] = t;
        });
      };
      var nextTok = function (j) { var t = ''; findAll(j, 'continuationItems').forEach(function (a) { if (!Array.isArray(a) || !a.length) return; var l = a[a.length - 1]; if (l && l.continuationItemRenderer) { var x = tokOf(l.continuationItemRenderer); if (x) t = x; } }); return t; };
      var page = function () {
        if (st.busy || st.done) return; st.busy = true;
        var vid = st.vid;
        var p = st.started ? IT.call('next', { continuation: st.next }, true) : IT.call('next', { videoId: vid }, true).then(function (j) {
          var secs = findAll(j, 'itemSectionRenderer'), tok = '';
          for (var i = 0; i < secs.length && !tok; i++) if (/comment/i.test(String(secs[i].sectionIdentifier || secs[i].targetId || ''))) tok = tokOf(secs[i]);
          if (!tok) { var ep = findAll(j, 'engagementPanelSectionListRenderer'); for (var e = 0; e < ep.length && !tok; e++) if (/comment/i.test(JSON.stringify(ep[e]).slice(0, 600))) tok = tokOf(ep[e]); }
          if (!tok) throw 'sin comentarios';
          return IT.call('next', { continuation: tok }, true);
        });
        p.then(function (j) {
          if (vid !== st.vid) return;
          st.started = true; absorb(j); st.pages++;
          st.next = nextTok(j); if (!st.next || st.pages >= 15) st.done = true;
          try { window.__garbiHealthRep && window.__garbiHealthRep('commentGif', true, ''); } catch (e) {}
        }).catch(function (e) { if (vid === st.vid && ++st.fail >= 3) { st.done = true; try { window.__garbiHealthRep && window.__garbiHealthRep('commentGif', false, String(e && e.message || e).slice(0, 80)); } catch (x) {} } })
          .then(function () { if (vid === st.vid) st.busy = false; });
      };
      var rpage = function (tid) {
        var t = RT[tid], n = st.rp[tid] || 0; if (!t || st.rb[tid] || n >= 6) return;
        st.rb[tid] = 1; st.rp[tid] = n + 1; var vid = st.vid;
        IT.call('next', { continuation: t }, true).then(function (j) { if (vid !== st.vid) return; delete RT[tid]; absorb(j); var nt = nextTok(j); if (nt) RT[tid] = nt; })
          .catch(function () {}).then(function () { if (vid === st.vid) st.rb[tid] = 0; });
      };
      var keyOf = function (c) {
        var a = c.querySelector('.YtmCommentRendererTitle'), ps = c.querySelectorAll('p.YtmCommentRendererText'), t = '';
        for (var i = 0; i < ps.length; i++) if (!/UnsupportedText/.test(ps[i].className) && ps[i].closest('ytm-comment-renderer') === c) t += ' ' + ps[i].textContent;
        return { a: norm(a && a.textContent), t: norm(t) };
      };
      var gifOf = function (k) { var only = '', n = 0; for (var id in G) { var c = C[id]; if (!c || c.a !== k.a) continue; if (c.t === k.t) return id; n++; only = id; } return n === 1 ? only : ''; };
      var idOf = function (k) { for (var id in C) if (C[id].a === k.a && C[id].t === k.t) return id; return ''; };
      setInterval(function () {
        var vid = vidNow();
        if (vid !== st.vid) { G = {}; C = {}; RT = {}; st = { vid: vid, next: '', pages: 0, busy: false, started: false, done: false, fail: 0, rp: {}, rb: {} }; }
        if (!vid) return;
        var l = document.querySelectorAll('p.YtmCommentRendererUnsupportedText');
        /* en cuanto se abren los comentarios se pide ya la primera página (sin esperar a ver un aviso): así el GIF sale a la vez */
        if (!st.started && !st.busy && !st.done) {
          var open = l.length > 0 || document.body.hasAttribute('engagement-panel-open') || !!document.querySelector('ytm-comment-thread-renderer');
          if (!open) { var ep = document.querySelector('ytm-engagement-panel'); open = !!(ep && ep.offsetHeight > 40); }
          if (open) page();
        }
        if (!l.length) return;
        var need = false;
        for (var i = 0; i < l.length; i++) {
          var p = l[i], c = p.closest('ytm-comment-renderer'); if (!c) continue;
          var k = keyOf(c), ks = k.a + '|' + k.t, im = p.__garbiGif;
          if (im && (im.__k !== ks || !im.isConnected)) { try { im.remove(); } catch (e) {} p.__garbiGif = null; p.style.display = ''; im = null; }
          if (im || p.__garbiGifBad === ks) continue;
          var id = gifOf(k), ph = p.__garbiGifPh;
          if (ph && (ph.__k !== ks || !ph.isConnected || id || st.done && !st.busy)) { try { ph.remove(); } catch (e) {} p.__garbiGifPh = ph = null; if (!id) p.style.display = ''; }
          if (!id && !ph && !(st.done && !st.busy)) {
            ph = document.createElement('div'); ph.className = 'garbi-cgif-ph'; ph.__k = ks;
            ph.style.cssText = 'width:132px;height:140px;border-radius:12px;margin:6px 0 2px;background:rgba(128,128,128,.16)';
            p.style.display = 'none'; p.parentNode.insertBefore(ph, p.nextSibling); p.__garbiGifPh = ph;
          }
          if (id) {
            (function (p, ks, g) {
              var el = document.createElement('img'), h = Math.min(190, Math.max(130, g.h || 140)), w = g.w && g.h ? Math.round(h * g.w / g.h) : 0;
              el.className = 'garbi-cgif'; el.alt = ''; el.decoding = 'async'; el.draggable = false; el.__k = ks;
              el.style.cssText = 'display:block;height:' + h + 'px;' + (w ? 'width:' + w + 'px;' : 'width:auto;') + 'max-width:80%;object-fit:contain;border-radius:12px;margin:6px 0 2px;background:rgba(128,128,128,.16)';
              el.onerror = function () { try { el.remove(); } catch (e) {} p.__garbiGif = null; p.__garbiGifBad = ks; p.style.display = ''; };
              el.src = g.url;
              p.style.display = 'none'; p.parentNode.insertBefore(el, p.nextSibling); p.__garbiGif = el;
            })(p, ks, G[id]);
            continue;
          }
          var th = c.closest('ytm-comment-thread-renderer'), top = th && th.querySelector('ytm-comment-renderer');
          if (top && top !== c) { var pid = idOf(keyOf(top)); if (pid && RT[pid]) { rpage(pid); continue; } if (pid && (st.rb[pid] || st.rp[pid])) continue; }
          need = true;
        }
        if (need) page();
      }, 250);
    })();
    var mineFor = function (cmt) {
      var p = cmt && cmt.querySelector('.YtmCommentRendererText'), t = norm(p && p.textContent);
      if (!t) return null;
      for (var id in MY) if (MY[id].text && (norm(MY[id].text) === t || (t.length > 30 && norm(MY[id].text).indexOf(t.replace(/…$/, '').slice(0, 30)) === 0))) return { id: id, d: MY[id], p: p };
      return null;
    };
    /* cuadro de edición: arriba de la pantalla, para que el teclado no lo tape */
    var editBox = function (m) {
      var ov = el('div');
      /* justo debajo del vídeo: la parte de arriba de la página la tapa el reproductor de la app */
      var pc = document.querySelector('#player-container-id, .player-container'), pb = pc ? Math.round(pc.getBoundingClientRect().bottom) : 0;
      if (!(pb > 40 && pb < innerHeight * 0.6)) pb = location.pathname.indexOf('/watch') === 0 ? Math.round(innerWidth * 9 / 16) : 0;
      ov.style.cssText = 'position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483000;background:rgba(0,0,0,.55);display:flex;align-items:flex-start;justify-content:center;padding:' + (pb + 10) + 'px 10px 14px;box-sizing:border-box';
      var card = el('div');
      card.style.cssText = 'width:100%;max-width:560px;background:#212121;border-radius:16px;padding:14px;box-sizing:border-box;font-family:Roboto,Arial,sans-serif;color:#f1f1f1';
      var h = el('div', '', __garbiT('Editar comentario')); h.style.cssText = 'font-size:16px;font-weight:500;margin:0 2px 10px';
      var ta = document.createElement('textarea');
      ta.value = m.d.text || m.p.textContent || '';
      ta.style.cssText = 'display:block;width:100%;box-sizing:border-box;min-height:96px;max-height:40vh;resize:none;background:#121212;color:#f1f1f1;border:1px solid #3a3a3a;border-radius:12px;padding:10px 12px;font:15px/1.4 Roboto,Arial,sans-serif;outline:none';
      var row = el('div'); row.style.cssText = 'display:flex;justify-content:flex-end;gap:8px;margin-top:12px';
      var bt = function (label, main) { var b = el('div', '', label); b.setAttribute('role', 'button'); b.style.cssText = 'padding:9px 16px;border-radius:18px;font-size:14px;font-weight:500;' + (main ? 'background:#f1f1f1;color:#0f0f0f' : 'color:#f1f1f1'); return b; };
      var cancel = bt(__garbiT('Cancelar')), save = bt(__garbiT('Guardar'), true);
      row.appendChild(cancel); row.appendChild(save);
      card.appendChild(h); card.appendChild(ta); card.appendChild(row); ov.appendChild(card);
      document.body.appendChild(ov);
      var prev = window.__garbiCloseSheet;
      var close = function () { ov.remove(); window.__garbiCloseSheet = prev; return true; };
      window.__garbiCloseSheet = close;
      ['click', 'touchstart', 'touchend', 'pointerdown', 'pointerup'].forEach(function (n) { ov.addEventListener(n, function (e) { e.stopPropagation(); }, n === 'click' ? false : { passive: true }); });
      ov.addEventListener('click', function (e) { if (e.target === ov) close(); });
      cancel.addEventListener('click', close);
      var busy = false;
      save.addEventListener('click', function () {
        var v = ta.value.trim();
        if (busy || !v) return;
        if (v === norm(m.d.text)) { close(); return; }
        busy = true; save.style.opacity = '.5';
        var getP = m.d.params ? Promise.resolve(m.d.params) : fetchMine(m.d.text).then(function () {
          var f = null; for (var id in MY) if (MY[id].text && norm(MY[id].text) === norm(m.d.text)) { f = MY[id]; m.id = id; }
          if (!f) throw 'noperm';
          m.d.params = f.params; return f.params;
        });
        getP.then(function (pp) { return IT.call('comment/update_comment', { commentText: v, updateCommentParams: pp }); }).then(function (j) {
          var ok = j && (j.actionResult && /SUCCE/.test(j.actionResult.status || '') || (j.actions && j.actions.length) || /SUCCE/.test(JSON.stringify(j).slice(0, 4000)));
          if (!ok) throw 'no';
          m.p.textContent = v; m.d.text = v; TXT[m.id] = v;
          close(); snack(__garbiT('Comentario editado'));
          try { window.__garbiHealthRep && __garbiHealthRep('commentEdit', true, ''); } catch (x) {}
        }).catch(function (e) {
          busy = false; save.style.opacity = '1';
          try {
            var L = ['EDITAR COMENTARIO · fallo: ' + String(e && e.message || e).slice(0, 120), 'texto: «' + norm(m.d.text).slice(0, 80) + '» · id ' + (m.id || '-') + ' · permiso ' + (m.d.params ? 'sí' : 'no')].concat(ELOG);
            var id0 = m.id; if (!id0) for (var i in TXT) if (norm(TXT[i]) === norm(m.d.text)) id0 = i;
            if (id0) RAW.forEach(function (s, n) {
              var at = s.indexOf(id0), c = 0;
              while (at >= 0 && c < 6) { L.push('— resp ' + n + ' @' + at + ': ' + s.slice(Math.max(0, at - 260), at + 140).replace(/"(url|clickTrackingParams|trackingParams|loggingDirectives|accessibility[^"]*)":("[^"]*"|\{[^}]*\})/g, '"$1":…')); at = s.indexOf(id0, at + 1); c++; }
            });
            var kz = {}; RAW.forEach(function (s) { var re = /"([a-zA-Z]+(?:Endpoint|Params|Command))"/g, x; while ((x = re.exec(s))) kz[x[1]] = 1; });
            L.push('claves de acciones en las respuestas: ' + Object.keys(kz).join(' '));
            B.structDump('e', L.join('\n'));
          } catch (x) {}
          snack(e === 'login' ? __garbiT('Inicia sesión para editar') : e === 'noperm' || e === 'sin comentarios' ? __garbiT('No se ha encontrado este comentario en YouTube') : __garbiT('YouTube no ha aceptado el cambio'));
          try { window.__garbiHealthRep && __garbiHealthRep('commentEdit', false, e === 'noperm' || e === 'sin comentarios' ? __garbiT('no se encuentra el permiso para editar') : __garbiT('YouTube no acepta la edición')); } catch (x) {}
        });
      });
      setTimeout(function () { try { ta.focus(); ta.setSelectionRange(ta.value.length, ta.value.length); } catch (e) {} }, 60);
    };
    /* al abrir el ⋮ de un comentario tuyo: «Editar» arriba del todo en su menú.
       El menú se reconoce por su contenido (una opción que diga «Eliminar», que solo sale en los tuyos), no por los
       nombres internos de YouTube. */
    var lastCmt = null, lastAt = 0;
    /* en el menú ⋮ de un comentario no se ofrecen «Me gusta» ni «No me gusta» (el «Me gusta» ya está en el corazón de al lado).
       OJO: el corazón funciona abriendo ese menú sin enseñarlo (html.g5-auto) y pulsando su «Me gusta»: ahí no se ocultan. */
    (function () {
      var put = function () {
        if (document.getElementById('garbi-cmenu-css2') || !document.head) return;
        var st = document.createElement('style'); st.id = 'garbi-cmenu-css2';
        st.textContent = 'html:not(.g5-auto) .bottom-sheet-comment-menu-item ytm-toggle-menu-service-item-renderer{display:none!important}' +
          'html:not(.g5-auto) .bottom-sheet-comment-menu-item:has(ytm-toggle-menu-service-item-renderer):not(:has(ytm-menu-navigation-item-renderer,ytm-menu-service-item-renderer,.garbi-cedit)){display:none!important}';
        document.head.appendChild(st);
      };
      put(); setInterval(put, 2000);
    })();
    /* ¿el comentario es tuyo? (por el nombre de la cuenta con sesión iniciada) */
    var isMe = function (cmt) {
      try {
        var me = JSON.parse(localStorage.getItem('garbiMe') || 'null'), a = cmt && cmt.querySelector('.YtmCommentRendererTitle');
        var h = norm(me && me.handle).replace(/^@/, '').toLowerCase(), t = norm(a && a.textContent).replace(/^@/, '').toLowerCase();
        return !!h && h === t;
      } catch (e) { return false; }
    };
    /* Al añadir «Editar» el menú tiene una fila más y la última («Eliminar») podía quedar cortada por debajo: se le da
       sitio al menú (o, si no se deja, se puede deslizar dentro). Si aun así «Eliminar» no se ve, se copia cómo está. */
    var fixMenu = function (row, last) {
      if (!row || !row.isConnected) return;
      var box = row.parentElement, kids = [].slice.call(box.children), delRow = null, rh = Math.round(row.getBoundingClientRect().height) || 48;
      for (var i = 0; i < kids.length; i++) if (/^\s*(eliminar|borrar|delete|supprimer|ezabatu)\b|^\s*(删除|मिटाएं|हटाएं)/i.test(kids[i].textContent || '')) delRow = kids[i];
      var endRow = delRow || kids[kids.length - 1];
      var clipB = function () { var b = innerHeight; for (var a = endRow.parentElement; a && a !== document.documentElement; a = a.parentElement) { if (/hidden|auto|scroll|clip/.test(getComputedStyle(a).overflowY)) b = Math.min(b, a.getBoundingClientRect().bottom); } return b; };
      var hid = function () { return Math.round(endRow.getBoundingClientRect().bottom - clipB()); };
      var anc = []; for (var a = box, n = 0; a && a !== document.body && n < 10; a = a.parentElement, n++) anc.push(a);
      if (hid() > 2) anc.forEach(function (a) {
        var cs = getComputedStyle(a), ih = parseFloat(a.style.height);
        if (/px$/.test(a.style.height) && ih > 0) a.style.height = (ih + rh) + 'px';
        else if (/hidden|clip/.test(cs.overflowY) && a.scrollHeight > a.clientHeight + 2) a.style.setProperty('height', a.scrollHeight + 'px', 'important');
        var mh = parseFloat(cs.maxHeight); if (mh > 0 && a.scrollHeight > mh - 1) a.style.setProperty('max-height', (mh + rh) + 'px', 'important');
      });
      var below = Math.round(endRow.getBoundingClientRect().bottom - innerHeight);
      if (below > 2) {          /* el menú se sale por abajo: se sube lo que sobra */
        var sheet = null; anc.forEach(function (a) { var p = getComputedStyle(a).position; if ((p === 'fixed' || p === 'absolute') && a.getBoundingClientRect().bottom > innerHeight + 2) sheet = a; });
        if (sheet) sheet.style.setProperty('translate', '0 -' + (below + 8) + 'px');
      }
      if (hid() > 2) { box.style.overflowY = 'auto'; box.style.maxHeight = Math.max(120, Math.round(clipB() - box.getBoundingClientRect().top)) + 'px'; }
      if (!last) return;
      var ok = !!delRow && (hid() <= 2 || box.scrollHeight > box.clientHeight + 2 && /auto|scroll/.test(getComputedStyle(box).overflowY));
      try { window.__garbiHealthRep && window.__garbiHealthRep('commentMenu', ok, ok ? '' : (delRow ? __garbiT('«Eliminar» queda tapado') : __garbiT('el menú no trae «Eliminar»'))); } catch (e) {}
      if (ok) return;
      var L = ['MENÚ SIN «ELIMINAR» · ' + location.pathname + ' · ' + (delRow ? 'está pero tapado ' + hid() + ' px' : 'no está en el menú') + ' · alto de pantalla ' + innerHeight];
      kids.forEach(function (k) { var r = k.getBoundingClientRect(); L.push('fila «' + norm(k.textContent).slice(0, 30) + '» ' + Math.round(r.top) + '–' + Math.round(r.bottom) + ' · ' + k.tagName.toLowerCase() + '.' + String(k.className || '').slice(0, 60)); });
      anc.forEach(function (a) { var r = a.getBoundingClientRect(), cs = getComputedStyle(a); L.push('capa ' + a.tagName.toLowerCase() + (a.id ? '#' + a.id : '') + '.' + String(a.className || '').slice(0, 70) + ' · ' + Math.round(r.top) + '–' + Math.round(r.bottom) + ' · pos ' + cs.position + ' · desb ' + cs.overflowY + ' · alto ' + cs.height + ' · máx ' + cs.maxHeight + ' · estilo «' + (a.getAttribute('style') || '').slice(0, 160) + '»'); });
      try { B.structDump('d', L.join('\n')); } catch (e) {}
    };
    var leafs = function (re) {
      var out = [], all = document.querySelectorAll('button, [role="menuitem"], [role="button"], span, div, yt-formatted-string');
      for (var i = 0; i < all.length; i++) {
        var e = all[i]; if (e.closest('ytm-comment-renderer, .garbi-cedit')) continue;
        var s = (e.textContent || '').trim(); if (!re.test(s) || s.length > 30) continue;
        var r = e.getBoundingClientRect(); if (r.width < 20 || r.height < 10 || r.bottom < 0 || r.top > innerHeight) continue;
        if (getComputedStyle(e).visibility === 'hidden') continue;
        out.push(e);
      }
      return out;
    };
    var rowOf = function (e) {          /* la fila del menú: el antepasado cuyo padre tiene varias filas */
      for (var x = e, n = 0; x && x.parentElement && n < 8; x = x.parentElement, n++) if (x.parentElement.children.length >= 3) return x;
      return null;
    };
    /* Una sola vez: 1,2 s después de tocar el ⋮ de un comentario se copia lo que hay en pantalla (textos visibles con
       su sitio y los nombres de sus envoltorios) y si «Editar» se ha puesto, para ver por qué no aparece. */
    var dumped = false;
    var dumpMenu = function (tgt, why) {
      if (dumped) return; dumped = true;
      setTimeout(function () {
        try {
          var nm = function (x) { return x.tagName.toLowerCase() + (x.id ? '#' + x.id : '') + (typeof x.className === 'string' && x.className.trim() ? '.' + x.className.trim().split(/\s+/).slice(0, 3).join('.') : ''); };
          var chain = function (x, n) { var o = []; for (var k = 0; x && k < n; k++, x = x.parentElement) o.push(nm(x)); return o.join(' < '); };
          var L = ['MENÚ DE COMENTARIO · rol ' + window.__garbiRole + ' · ' + location.pathname + ' · ' + why,
            'tocado: ' + chain(tgt, 7),
            'Editar puesto: ' + !!document.querySelector('.garbi-cedit') + ' · permisos conocidos: ' + Object.keys(MY).length + ' · textos conocidos: ' + Object.keys(TXT).length,
            'body: ' + document.body.getAttributeNames().join(',') + ' · hash ' + location.hash];
          var all = document.querySelectorAll('body *'), seen = 0;
          for (var i = 0; i < all.length && seen < 40; i++) {
            var e = all[i]; if (e.children.length) continue;
            var s = (e.textContent || '').trim(); if (!s || s.length > 40) continue;
            var r = e.getBoundingClientRect(); if (r.width < 5 || r.height < 5 || r.bottom < innerHeight * 0.35 || r.top > innerHeight) continue;
            if (e.closest('ytm-comment-renderer')) continue;
            seen++; L.push('«' + s + '» ' + Math.round(r.left) + ',' + Math.round(r.top) + ' vis=' + getComputedStyle(e).visibility + ' · ' + chain(e, 8));
          }
          var ifr = document.querySelectorAll('iframe'); if (ifr.length) L.push('iframes: ' + ifr.length);
          B.structDump('m', L.join('\n'));
        } catch (x) { try { B.structDump('m', 'ERROR ' + x); } catch (y) {} }
      }, 1200);
    };
    /* por si el toque no llega a verse: un menú abierto con los comentarios a la vista */
    setInterval(function () {
      if (dumped || !document.body || !document.body.hasAttribute('bottom-sheet-open')) return;
      if (!document.querySelector('ytm-engagement-panel ytm-comment-thread-renderer')) return;
      dumpMenu(document.activeElement || document.body, 'menú abierto (sin ver el toque)');
    }, 500);
    window.addEventListener('click', function (e) {
      if (!e.target || !e.target.closest) return;
      if (e.target.closest('ytm-comment-renderer') && e.target.closest('.YtmCommentRendererMenu, [class*="Menu"], [class*="menu"], [aria-label]')) dumpMenu(e.target, 'clic en ⋮');
      var c0 = e.target.closest('ytm-comment-renderer'); if (!c0) return;
      if (!e.target.closest('.YtmCommentRendererMenu, [class*="Menu"], [class*="menu"], [aria-label]')) return;
      lastCmt = c0; lastAt = Date.now();
      var cmt = lastCmt, mine = mineFor(cmt), ownH = isMe(cmt);
      var tries = 0, iv = setInterval(function () {
        if (++tries > 30 || cmt !== lastCmt) { clearInterval(iv); return; }        /* se ha abierto el menú de otro comentario */
        var del = leafs(/^(eliminar|borrar|delete|supprimer|删除|मिटाएं|हटाएं|ezabatu)$/i), any = del;
        if (!del.length && !mine && !(ownH && tries > 8)) return;                      /* hasta que salga «Eliminar» (o 2,4 s) */
        if (!del.length) { any = leafs(/^(denunciar|report|responder|reply|signaler|répondre|举报|回复|शिकायत करें|जवाब दें|salatu|erantzun)$/i); if (!any.length) return; }
        clearInterval(iv);
        var items = [];
        var row0 = rowOf(any[0]); if (row0) items = [].slice.call(row0.parentElement.children);
        var own = !!mine || del.length > 0 || ownH;
        for (var i = 0; i < items.length; i++) {
          if (/^\s*(editar|edit)\b/i.test(items[i].textContent || '')) return;     // YouTube ya lo ofrece
          if (/^\s*(eliminar|borrar|delete|supprimer|ezabatu)\b|^\s*(删除|मिटाएं|हटाएं)/i.test(items[i].textContent || '')) own = true;    // «Eliminar» solo sale en los tuyos
        }
        if (!own) return;
        var pText = cmt && cmt.querySelector('.YtmCommentRendererText');
        if (!mine && pText) { try { fetchMine(pText.textContent).catch(function () {}); } catch (x) {} }     // se va buscando el permiso ya
        var host = row0, first = row0;
        if (!host || host.parentElement.querySelector('.garbi-cedit')) return;
        host = host.parentElement.children[0];
        var r = el('div', 'garbi-cedit'); r.setAttribute('role', 'button');
        r.style.cssText = 'display:flex;align-items:center;gap:20px;padding:0 20px;height:' + Math.max(44, Math.round(first.getBoundingClientRect().height)) + 'px;color:inherit;font:inherit;font-size:16px;cursor:pointer;-webkit-tap-highlight-color:transparent';
        var s = svg('M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34a.996.996 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z', 24);
        r.appendChild(s); r.appendChild(el('span', '', __garbiT('Editar')));
        r.addEventListener('click', function (ev) {
          ev.stopPropagation(); ev.preventDefault();
          /* se cierra el menú de YouTube (su fondo oscuro; si sigue abierto, «atrás») */
          try { var sc = document.querySelector('bottom-sheet-container ytw-scrim button, bottom-sheet-container ytw-scrim, ytw-scrim.ytWebScrimHostBottomSheet button, ytw-scrim.ytWebScrimHostBottomSheet'); if (sc) sc.click(); } catch (x) {}
          setTimeout(function () { if (document.body.hasAttribute('bottom-sheet-open') && /bottom-sheet/.test(location.hash)) try { history.back(); } catch (x) {} }, 200);
          var m2 = mine || mineFor(cmt) || { id: '', d: { text: norm(pText && pText.textContent), params: '' }, p: pText };
          setTimeout(function () { editBox(m2); }, 260);
        }, true);
        host.parentNode.insertBefore(r, host);
        [40, 350, 900].forEach(function (ms, ix) { setTimeout(function () { try { fixMenu(r, ix === 2); } catch (x) {} }, ms); });
      }, 80);
    }, true);
  })();

  (function () {
    if (window.__garbiRole !== 'watch') return;
    var AN = { cur: '', next: '', mix: '', expect: '', hist: [], queue: [], at: 0, list: false, loop: false, shuffle: false, pl: null };
    try { var sv = JSON.parse(sessionStorage.getItem('garbiAN') || 'null'); if (sv) { AN.mix = sv.mix || ''; AN.expect = sv.expect || ''; AN.hist = sv.hist || []; AN.queue = sv.queue || []; AN.list = !!sv.list; AN.loop = !!sv.loop; AN.shuffle = !!sv.shuffle; } } catch (e) {}
    var save = function () { try { sessionStorage.setItem('garbiAN', JSON.stringify({ mix: AN.mix, expect: AN.expect, hist: AN.hist.slice(-60), queue: AN.queue.slice(0, 220), list: AN.list, loop: AN.loop, shuffle: AN.shuffle })); } catch (e) {} };
    /* el siguiente dentro de una lista de ids: en una lista de reproducción abierta por ti, el de detrás (o al azar, o
       vuelta al principio, según los botones del panel); en un Mix, el primero de detrás que no haya sonado ya */
    var nextIn = function (ids, cur) {
      var i = ids.indexOf(cur), k;
      if (AN.list) {
        if (AN.shuffle) { var rest = ids.filter(function (x) { return x && x !== cur && AN.hist.indexOf(x) < 0; }); if (!rest.length && AN.loop) rest = ids.filter(function (x) { return x && x !== cur; }); return rest.length ? rest[Math.floor(Math.random() * rest.length)] : ''; }
        if (i >= 0 && i + 1 < ids.length && ids[i + 1]) return ids[i + 1];
        return AN.loop && ids.length > 1 && ids[0] !== cur ? ids[0] : '';
      }
      for (k = i + 1; k < ids.length; k++) if (ids[k] && ids[k] !== cur && AN.hist.indexOf(ids[k]) < 0) return ids[k];
      return '';
    };
    /* el siguiente dentro de la lista del Mix que ya se conoce (sin esperar a YouTube) */
    var fromQueue = function (cur) { return AN.queue.indexOf(cur) >= 0 ? nextIn(AN.queue, cur) : ''; };
    var findKey = function (o, key, depth) {
      if (!o || typeof o !== 'object' || depth > 9) return null;
      if (o[key]) return o[key];
      for (var k in o) { var r = findKey(o[k], key, depth + 1); if (r) return r; }
      return null;
    };
    var pick = function (j, cur) {
      var root = (j.contents && (j.contents.singleColumnWatchNextResults || j.contents.twoColumnWatchNextResults)) || {};
      var fresh = function (id) { return id && id !== cur && AN.hist.indexOf(id) < 0; };
      /* dentro de un Mix: el siguiente de su lista */
      var pl = root.playlist && root.playlist.playlist;
      if (pl && pl.contents && pl.contents.length) {
        var ids = pl.contents.map(function (c) { return (c.playlistPanelVideoRenderer || {}).videoId || ''; });
        if (ids.indexOf(cur) >= 0) AN.queue = ids.filter(Boolean);
        /* datos para el panel de la lista */
        try {
          var tx = function (o) { return !o ? '' : typeof o === 'string' ? o : o.simpleText || (o.runs || []).map(function (r) { return r.text; }).join(''); };
          AN.pl = { id: pl.playlistId || AN.mix, title: tx(pl.title) || tx(pl.titleText), owner: tx(pl.ownerName) || tx(pl.longBylineText) || tx(pl.shortBylineText), total: pl.totalVideos || ids.length,
            items: pl.contents.map(function (c) { var r = c.playlistPanelVideoRenderer; return r && r.videoId ? { id: r.videoId, t: tx(r.title), by: tx(r.shortBylineText) || tx(r.longBylineText), len: tx(r.lengthText) } : null; }).filter(Boolean) };
        } catch (x) {}
        var nl = nextIn(ids, cur); if (nl) return nl;
        if (AN.list) return '';                       /* fin de la lista abierta por ti: no se salta a otra cosa */
      }
      /* el vídeo de reproducción automática de YouTube */
      var sets = (root.autoplay && root.autoplay.autoplay && root.autoplay.autoplay.sets) || [], eps = [];
      sets.forEach(function (s) { if (s.autoplayVideo) eps.push(s.autoplayVideo); if (s.nextVideoRenderer) eps.push(s.nextVideoRenderer); });
      /* en la web del móvil viene en otro sitio: el «siguiente» que el reproductor enseña al acabar el vídeo */
      var po = findKey(j.playerOverlays, 'playerOverlayAutoplayRenderer', 0);
      if (po) { var pw = findKey(po, 'watchEndpoint', 0); eps.push({ watchEndpoint: { videoId: (pw && pw.videoId) || po.videoId, playlistId: pw && pw.playlistId } }); }
      if (!eps.length) { var av = findKey(j, 'autoplayVideo', 0); if (av) eps.push(av); }
      for (var e = 0; e < eps.length; e++) {
        var we = eps[e].watchEndpoint || findKey(eps[e], 'watchEndpoint', 0);
        if (!we || !we.videoId) continue;
        if (we.playlistId && /^RD/.test(we.playlistId) && AN.manual) AN.mix = we.playlistId;          /* a partir de aquí, su Mix (solo si el vídeo lo has elegido tú) */
        if (fresh(we.videoId)) return we.videoId;
      }
      return '';
    };
    /* De la misma respuesta se saca hace cuánto se subió cada vídeo (el que se está viendo y los de la lista de abajo),
       que la página del móvil no enseña. */
    var AGO = /(?:Emitido |Estrenado |Emitido en directo |Streamed |Premiered )?hace\s+\d+\s+[a-záéíóúñ]+|\d+\s+(?:second|minute|hour|day|week|month|year)s?\s+ago/i;
    var DATE = /\b\d{1,2}\s+(?:de\s+)?[a-zé]{3,10}\.?\s+(?:de\s+)?\d{4}\b|\b[A-Z][a-z]{2}\s+\d{1,2},\s+\d{4}\b/;
    var AG = window.__garbiAgoData = { map: {}, cur: {} };
    var harvest = function (j, cur) {
      var walk = function (o, d) {
        if (!o || typeof o !== 'object' || d > 14) return;
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) walk(o[i], d + 1); return; }
        for (var k in o) {
          var v = o[k];
          if (v && typeof v === 'object' && /(Renderer|ViewModel)$/.test(k)) {
            var id = typeof v.videoId === 'string' ? v.videoId : (typeof v.contentId === 'string' ? v.contentId : '');
            if (id && id.length === 11 && id !== cur && !AG.map[id]) {
              var s = ''; try { s = JSON.stringify(v); } catch (x) {}
              if (s.length < 30000) { var m = AGO.exec(s); if (m) AG.map[id] = m[0]; }
            }
          }
          walk(v, d + 1);
        }
      };
      walk(j.contents, 0);
      var keys = ['slimVideoInformationRenderer', 'slimVideoMetadataSectionRenderer', 'videoPrimaryInfoRenderer', 'videoMetadataRenderer'];
      for (var q = 0; q < keys.length && !AG.cur[cur]; q++) {
        var o2 = findKey(j.contents, keys[q], 0); if (!o2) continue;
        var s2 = ''; try { s2 = JSON.stringify(o2); } catch (x) {}
        var m2 = AGO.exec(s2) || DATE.exec(s2);
        if (m2) AG.cur[cur] = m2[0];
      }
      try { window.__garbiHealthRep && __garbiHealthRep('dates', !!AG.cur[cur], AG.cur[cur] ? '' : __garbiT('la fecha ya no viene donde se buscaba')); } catch (x) {}
    };
    /* diagnóstico: qué se ha preguntado y qué ha contestado YouTube (Ajustes → «Copiar diagnóstico del vídeo siguiente») */
    var LOG = [];
    var skel = function (o, d) {
      if (!o || typeof o !== 'object') return typeof o === 'string' ? '"' + o.slice(0, 24) + '"' : String(o);
      if (d > 7) return '…';
      if (Array.isArray(o)) return '[' + o.length + (o.length ? ': ' + skel(o[0], d + 1) + (o.length > 1 ? ', ' + skel(o[1], d + 1) : '') : '') + ']';
      var ks = Object.keys(o);
      return '{' + ks.slice(0, 14).map(function (k) { return k + (/trackingParams|clickTrackingParams|thumbnail|accessibility|loggingContext/.test(k) ? '' : ':' + skel(o[k], d + 1)); }).join(',') + (ks.length > 14 ? ',…' : '') + '}';
    };
    var note = function (s) {
      LOG.push(new Date().toTimeString().slice(0, 8) + ' ' + s);
      if (LOG.length > 14) LOG = LOG.slice(-14);
      try { B.autoNextLog(LOG.join('\n')); } catch (x) {}
    };
    /* La lista de debajo del vídeo ya no trae la fecha en la web del móvil. Se pide la de ordenador (una vez por vídeo,
       trae la fecha de sus ~20 recomendados) y, para las tarjetas que sigan sin ella, la ficha de cada vídeo (solo las
       que estás viendo, de pocas en pocas). */
    var agoOf = function (iso) {
      var d = Date.parse(iso); if (!d) return '';
      var s = (Date.now() - d) / 1000, n, u;
      if (s < 3600) { n = Math.max(1, Math.round(s / 60)); u = n === 1 ? 'minuto' : 'minutos'; }
      else if (s < 86400) { n = Math.round(s / 3600); u = n === 1 ? 'hora' : 'horas'; }
      else if (s < 7 * 86400) { n = Math.round(s / 86400); u = n === 1 ? 'día' : 'días'; }
      else if (s < 30 * 86400) { n = Math.floor(s / (7 * 86400)); u = n === 1 ? 'semana' : 'semanas'; }
      else if (s < 365 * 86400) { n = Math.max(1, Math.floor(s / (30 * 86400))); u = n === 1 ? 'mes' : 'meses'; }
      else { n = Math.floor(s / (365 * 86400)); u = n === 1 ? 'año' : 'años'; }
      if (window.__garbiLang !== 'es') {
        try {
          var un = s < 3600 ? 'minute' : s < 86400 ? 'hour' : s < 7 * 86400 ? 'day' : s < 30 * 86400 ? 'week' : s < 365 * 86400 ? 'month' : 'year';
          return new Intl.RelativeTimeFormat(window.__garbiHl, { numeric: 'always' }).format(-n, un);
        } catch (e) {}
      }
      return 'hace ' + n + ' ' + u;
    };
    try { var agoC = JSON.parse(sessionStorage.getItem('garbiAgo') || '{}'); for (var ak in agoC) if (!AG.map[ak]) AG.map[ak] = agoC[ak]; } catch (e) {}
    var agoSave = function () { try { var o = {}, ks = Object.keys(AG.map).slice(-400); ks.forEach(function (k) { o[k] = AG.map[k]; }); sessionStorage.setItem('garbiAgo', JSON.stringify(o)); } catch (e) {} };
    var webAsked = {}, want = [], asked = {}, busy = 0;
    var askWeb = function (cur) {
      if (webAsked[cur]) return; webAsked[cur] = 1;
      IT.call('next', { videoId: cur }, true).then(function (j) { try { harvest(j, cur); agoSave(); } catch (x) {} }).catch(function () {});
    };
    var pump = function () {
      while (busy < 3 && want.length) {
        var id = want.shift(); if (AG.map[id] || asked[id]) continue;
        asked[id] = 1; busy++;
        (function (id) {
          IT.call('player', { videoId: id }).then(function (pj) {
            var mf = (pj.microformat && pj.microformat.playerMicroformatRenderer) || {};
            var a = agoOf(mf.publishDate || mf.uploadDate || '');
            if (a) { AG.map[id] = a; agoSave(); }
          }).catch(function () {}).then(function () { busy--; pump(); });
        })(id);
      }
    };
    window.__garbiAgoWant = function (id) {
      if (!id || AG.map[id] || asked[id] || want.indexOf(id) >= 0 || !IT.sap()) return;
      want.push(id); if (want.length > 30) want = want.slice(-30);
      clearTimeout(window.__garbiAgoT); window.__garbiAgoT = setTimeout(pump, 700);     /* espera a que la tarjeta se quede quieta */
    };
    window.__garbiAgoWeb = askWeb;

    var ask = function (cur, mode) {              /* mode: 0 normal · 1 pidiendo su Mix (música) · 2 reintento sin Mix */
      var body = { videoId: cur };
      if (AN.mix) body.playlistId = AN.mix;
      IT.call('next', body).then(function (j) {
        try { harvest(j, cur); } catch (x) {}
        if (AN.cur !== cur) return;
        var mixBefore = AN.mix, id = pick(j, cur);
        if (mode !== 2) try { var rt0 = (j.contents && j.contents.singleColumnWatchNextResults) || {}; var hasAny = !!id || !!(rt0.playlist && rt0.playlist.playlist) || !!findKey(j.playerOverlays, 'playerOverlayAutoplayRenderer', 0); window.__garbiHealthRep && __garbiHealthRep('nextVideo', hasAny, hasAny ? '' : __garbiT('YouTube no dice qué vídeo va después')); } catch (x) {}
        var s = ''; try { s = JSON.stringify(j); } catch (x) {}
        var music = /videoDescriptionMusicSectionRenderer|"musicVideoType"|VERIFIED_ARTIST|OFFICIAL_ARTIST|"category":"(Music|Música)"|carouselLockupRenderer|videoAttributeViewModel|"MUSIC"/.test(s);
        var root = (j.contents && (j.contents.singleColumnWatchNextResults || j.contents.twoColumnWatchNextResults)) || {};
        note('vídeo ' + cur + ' · modo ' + mode + ' · pedí lista=' + (body.playlistId || '-') + ' · tamaño ' + s.length + ' · música=' + music + ' · lista en respuesta=' + (root.playlist && root.playlist.playlist && root.playlist.playlist.contents ? root.playlist.playlist.contents.length : 'no')
          + ' · autoplay=' + (root.autoplay ? 'sí' : 'no') + ' · mix=' + (AN.mix || '-') + ' · elegido=' + (id || 'NINGUNO')
          + (mode === 0 ? '\n   fin de vídeo: ' + skel(findKey(j.playerOverlays, 'playerOverlayAutoplayRenderer', 0) || findKey(j.playerOverlays, 'playerOverlayRenderer', 0), 3).slice(0, 900)
            + (!id || !music ? '\n   microformato: ' + skel(j.microformat, 2).slice(0, 500) + '\n   piezas: ' + (function () { var m = {}, re = /"([A-Za-z]+(?:Renderer|ViewModel))":/g, x; while ((x = re.exec(s))) m[x[1]] = 1; return Object.keys(m).join(' '); })().slice(0, 2600) : '') : ''));
        /* música y YouTube no ha dado su Mix: se le pide directamente (el Mix de un vídeo es la lista «RD» + su código) */
        if (mode === 0 && music && AN.manual && !mixBefore && !AN.mix) { AN.mix = 'RD' + cur; ask(cur, 1); if (id) { AN.next = id; AN.expect = id; } save(); return; }
        /* no se sabe si es música: se mira la categoría del vídeo (la da la ficha del reproductor) y, si lo es, se pide su Mix */
        if (mode === 0 && !music && AN.manual && !mixBefore && !AN.mix) {
          IT.call('player', { videoId: cur }).then(function (pj) {
            if (AN.cur !== cur || AN.mix) return;
            var mf = (pj.microformat && pj.microformat.playerMicroformatRenderer) || {}, vd = pj.videoDetails || {};
            var isM = /^(Music|Música)$/i.test(mf.category || '') || !!vd.musicVideoType;
            note('vídeo ' + cur + ' · categoría=' + (mf.category || '?') + ' · tipoMúsica=' + (vd.musicVideoType || '-') + ' → ' + (isM ? 'se pide su Mix' : 'no es música'));
            if (isM) { AN.mix = 'RD' + cur; ask(cur, 1); }
          }).catch(function (e) { note('vídeo ' + cur + ' · ERROR al mirar la categoría: ' + String(e && e.message || e).slice(0, 100)); });
        }
        /* el Mix se ha acabado o no devuelve nada nuevo: se pregunta otra vez sin él */
        if (!id && body.playlistId && mode !== 2 && !AN.list) { AN.mix = ''; ask(cur, 2); return; }
        if (id) { AN.next = id; AN.expect = id; } else AN.at = 0;
        save();
        try { plPanel(); } catch (x) {}
      }).catch(function (e) { if (e !== 'login' && e !== 'cfg') try { window.__garbiHealthRep && __garbiHealthRep('nextVideo', false, __garbiT('YouTube no contesta a la app (') + String(e && e.message || e).slice(0, 40) + ')'); } catch (x) {} note('vídeo ' + cur + ' · modo ' + mode + ' · ERROR al preguntar: ' + String(e && e.message || e).slice(0, 120)); if (AN.cur === cur) AN.at = 0; if (mode === 1) { AN.mix = ''; save(); } });
    };
    /* ---------- panel de la lista (como en la aplicación de YouTube) ----------
       Al abrir un vídeo desde una lista sube un panel bajo el reproductor con la lista entera: título y «2/9», dueño,
       repetir, aleatorio, cerrar, y cada vídeo con su miniatura; el que suena va resaltado y se puede tocar cualquiera.
       Cerrado, queda un botón redondo abajo a la derecha para volver a abrirlo. */
    var PP = null, PILL = null, ppSt = null, ppPrev = null, ppKey = '';
    var ICON = { loop: 'M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4z', shuf: 'M10.59 9.17 5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z',
      x: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z', list: 'M3 10h11v2H3zm0-4h11v2H3zm0 8h7v2H3zm13-1v8l6-4z', lock: 'M17 9h-1V7a4 4 0 0 0-8 0v2H7a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-8a2 2 0 0 0-2-2zm-7-2a2 2 0 0 1 4 0v2h-4V7z' };
    var ppCss = '#garbi-plp{position:fixed;left:0;right:0;bottom:0;z-index:3;background:#0f0f0f;border-radius:14px 14px 0 0;display:flex;flex-direction:column;font-family:Roboto,Arial,sans-serif;color:#f1f1f1;box-shadow:0 -6px 24px rgba(0,0,0,.5);-webkit-tap-highlight-color:transparent;-webkit-user-select:none;user-select:none}' +
      '#garbi-plp .gr{width:38px;height:4px;border-radius:2px;background:#5a5a5a;margin:7px auto 2px;flex:none}' +
      '#garbi-plp .hd{display:flex;align-items:flex-start;padding:6px 6px 0 16px;flex:none}' +
      '#garbi-plp .ht{flex:1 1 auto;min-width:0}' +
      '#garbi-plp .h1{font-size:17px;line-height:22px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}#garbi-plp .h1 span{font-weight:400;font-size:13px;color:#aaa}' +
      '#garbi-plp .h2{display:flex;align-items:center;gap:6px;font-size:12.5px;line-height:18px;color:#aaa;margin-top:1px}' +
      '#garbi-plp .ib{width:42px;height:42px;display:flex;align-items:center;justify-content:center;border-radius:50%;flex:none;color:#f1f1f1}#garbi-plp .ib:active{background:rgba(255,255,255,.12)}' +
      '#garbi-plp .tb{display:flex;align-items:center;gap:4px;padding:0 6px 2px 8px;flex:none}#garbi-plp .tb .ib{color:#aaa}#garbi-plp .tb .ib.on{color:#f1f1f1;background:rgba(255,255,255,.14)}' +
      '#garbi-plp .ls{flex:1 1 auto;overflow-y:auto;overscroll-behavior:contain;padding:2px 0 14px}' +
      '#garbi-plp .it{display:flex;align-items:flex-start;gap:12px;padding:7px 14px 7px 16px}#garbi-plp .it:active{background:rgba(255,255,255,.08)}#garbi-plp .it.cur{background:rgba(255,255,255,.1)}' +
      '#garbi-plp .th{position:relative;flex:none;width:132px;height:74px;border-radius:9px;background:#222 center/cover no-repeat;overflow:hidden}' +
      '#garbi-plp .ln{position:absolute;right:5px;bottom:5px;background:rgba(0,0,0,.8);color:#fff;font-size:11.5px;line-height:15px;font-weight:500;padding:1px 5px;border-radius:5px}' +
      '#garbi-plp .now{position:absolute;left:0;top:0;right:0;bottom:0;background:rgba(0,0,0,.55);display:flex;align-items:center;justify-content:center;color:#fff}' +
      '#garbi-plp .tx{flex:1 1 auto;min-width:0;padding-top:1px}#garbi-plp .tt{font-size:14px;line-height:19px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}#garbi-plp .by{font-size:12px;line-height:17px;color:#aaa;margin-top:2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
      '#garbi-plp .em{padding:26px 20px;text-align:center;color:#aaa;font-size:13.5px}' +
      '#garbi-plb{position:fixed;right:14px;bottom:18px;z-index:3;width:46px;height:46px;border-radius:50%;background:#272727;color:#f1f1f1;display:flex;align-items:center;justify-content:center;box-shadow:0 2px 10px rgba(0,0,0,.5);-webkit-tap-highlight-color:transparent}';
    var ppTop = function () { var pc = document.querySelector('#player-container-id') || document.querySelector('.player-container'); var b = pc ? pc.getBoundingClientRect().bottom : 0; return Math.round(b > 60 && b < innerHeight * 0.6 ? b : innerWidth * 9 / 16); };
    var ppClose = function () {
      if (!PP) return false;
      var o = PP; PP = null; ppKey = '';
      try { sessionStorage.setItem('garbiPlpOpen', '0'); } catch (e) {}
      try { B.pageSheet(false); } catch (e) {}
      window.__garbiCloseSheet = ppPrev; ppPrev = null;
      try { o.animate([{ transform: 'translateY(0)' }, { transform: 'translateY(100%)' }], { duration: 170, easing: 'cubic-bezier(.4,0,1,1)', fill: 'forwards' }).onfinish = function () { o.remove(); }; } catch (e) { o.remove(); }
      setTimeout(function () { if (o.isConnected) o.remove(); plPanel(); }, 260);
      return true;
    };
    var ppOpen = function () {
      if (PP) return;
      if (!ppSt || !ppSt.isConnected) { ppSt = document.createElement('style'); ppSt.id = 'garbi-plp-st'; ppSt.textContent = window.__garbiLC(ppCss); (document.head || document.documentElement).appendChild(ppSt); }
      PP = el('div'); PP.id = 'garbi-plp'; PP.style.top = ppTop() + 'px';
      ['click', 'touchstart', 'touchend', 'pointerdown', 'pointerup', 'mousedown', 'mouseup'].forEach(function (n) { PP.addEventListener(n, function (e) { e.stopPropagation(); }, n === 'click' ? false : { passive: true }); });
      document.body.appendChild(PP);
      try { PP.animate([{ transform: 'translateY(100%)' }, { transform: 'translateY(0)' }], { duration: 250, easing: 'cubic-bezier(.2,.8,.2,1)' }); } catch (e) {}
      try { sessionStorage.setItem('garbiPlpOpen', '1'); } catch (e) {}
      ppPrev = window.__garbiCloseSheet; window.__garbiCloseSheet = function () { return ppClose(); };
      try { B.pageSheet(true); } catch (e) {}
      if (PILL) { PILL.remove(); PILL = null; }
      ppKey = '';
    };
    var ppDraw = function () {
      if (!PP) return;
      var d = AN.pl, cur = AN.cur, items = d ? d.items : [], idx = -1;
      for (var i = 0; i < items.length; i++) if (items[i].id === cur) { idx = i; break; }
      var key = (d ? d.id + '|' + items.length + '|' + (items[0] || {}).id : '-') + '|' + cur + '|' + AN.loop + '|' + AN.shuffle;
      if (key === ppKey) return; ppKey = key;
      var keep = PP.querySelector('.ls') ? PP.querySelector('.ls').scrollTop : -1, same = PP.dataset.cur === cur;
      PP.dataset.cur = cur; PP.textContent = '';
      PP.appendChild(el('div', 'gr'));
      var hd = el('div', 'hd'), ht = el('div', 'ht'), h1 = el('div', 'h1', (d && d.title) || __garbiT('Lista de reproducción'));
      if (d && idx >= 0) h1.appendChild(el('span', '', '  ·  ' + (idx + 1) + '/' + (d.total || items.length)));
      ht.appendChild(h1);
      var h2 = el('div', 'h2'); if (d && d.owner) h2.appendChild(el('span', '', d.owner)); ht.appendChild(h2);
      hd.appendChild(ht);
      var xb = el('div', 'ib'); xb.setAttribute('role', 'button'); xb.setAttribute('aria-label', __garbiT('Cerrar')); xb.appendChild(svg(ICON.x, 24)); xb.addEventListener('click', ppClose); hd.appendChild(xb);
      PP.appendChild(hd);
      var tb = el('div', 'tb');
      var mk = function (ic, on, label, fn) { var b = el('div', 'ib' + (on ? ' on' : '')); b.setAttribute('role', 'button'); b.setAttribute('aria-label', label); b.appendChild(svg(ic, 23)); b.addEventListener('click', fn); tb.appendChild(b); };
      mk(ICON.loop, AN.loop, __garbiT('Repetir la lista'), function () { AN.loop = !AN.loop; relist(); snack(AN.loop ? __garbiT('Al acabar, la lista vuelve a empezar') : __garbiT('Sin repetir la lista')); });
      mk(ICON.shuf, AN.shuffle, __garbiT('Orden aleatorio'), function () { AN.shuffle = !AN.shuffle; relist(); snack(AN.shuffle ? __garbiT('Orden aleatorio') : __garbiT('En el orden de la lista')); });
      PP.appendChild(tb);
      var ls = el('div', 'ls');
      if (!items.length) ls.appendChild(el('div', 'em', __garbiT('Cargando la lista…')));
      var curEl = null;
      items.forEach(function (it) {
        var r = el('div', 'it' + (it.id === cur ? ' cur' : ''));
        var th = el('div', 'th'); th.style.backgroundImage = 'url("https://i.ytimg.com/vi/' + it.id + '/mqdefault.jpg")';
        if (it.len) th.appendChild(el('div', 'ln', it.len));
        if (it.id === cur) { var nw = el('div', 'now'); nw.appendChild(svg('M8 5v14l11-7z', 26)); th.appendChild(nw); curEl = r; }
        r.appendChild(th);
        var tx = el('div', 'tx'); tx.appendChild(el('div', 'tt', it.t)); if (it.by) tx.appendChild(el('div', 'by', it.by)); r.appendChild(tx);
        r.addEventListener('click', function () { if (it.id === AN.cur) return; try { if (window.__garbiCtl && window.__garbiCtl.go) window.__garbiCtl.go(it.id); else location.href = '/watch?v=' + it.id; } catch (e) {} });
        ls.appendChild(r);
      });
      PP.appendChild(ls);
      if (same && keep >= 0) ls.scrollTop = keep;
      else if (curEl) ls.scrollTop = Math.max(0, curEl.offsetTop - ls.offsetTop - 8);
    };
    /* tras cambiar repetir/aleatorio: el «siguiente» se vuelve a calcular con la lista que ya se tiene */
    var relist = function () {
      var n = fromQueue(AN.cur);
      AN.next = n; if (n) AN.expect = n;
      save(); ppKey = ''; ppDraw();
    };
    var plPanel = function () {
      var onWatch = location.pathname.indexOf('/watch') === 0, has = onWatch && !!AN.mix && (AN.list || !!AN.pl);
      if (!has) { if (PP) { var o = PP; PP = null; o.remove(); try { B.pageSheet(false); } catch (e) {} window.__garbiCloseSheet = ppPrev; ppPrev = null; } if (PILL) { PILL.remove(); PILL = null; } return; }
      var want = '0'; try { want = sessionStorage.getItem('garbiPlpOpen') || '0'; } catch (e) {}
      if (want === '1' && AN.list && !PP) ppOpen();
      if (PP) { PP.style.top = ppTop() + 'px'; ppDraw(); return; }
      if (!PILL || !PILL.isConnected) {
        if (!ppSt || !ppSt.isConnected) { ppSt = document.createElement('style'); ppSt.id = 'garbi-plp-st'; ppSt.textContent = window.__garbiLC(ppCss); (document.head || document.documentElement).appendChild(ppSt); }
        PILL = el('div'); PILL.id = 'garbi-plb'; PILL.setAttribute('role', 'button'); PILL.setAttribute('aria-label', __garbiT('Ver la lista'));
        PILL.appendChild(svg(ICON.list, 24));
        PILL.addEventListener('click', function (e) { e.stopPropagation(); ppOpen(); ppDraw(); });
        document.body.appendChild(PILL);
      }
    };
    setInterval(function () { try { plPanel(); } catch (e) {} }, 600);

    window.__garbiAutoNext = function (cur) {
      if (!cur) return '';
      if (AN.cur !== cur) {
        var fb = ''; try { fb = sessionStorage.getItem('garbiNxtFb') || ''; } catch (e) {}
        var inMix = !!AN.mix && (cur === AN.expect || AN.queue.indexOf(cur) >= 0);
        /* El Mix solo empieza con un vídeo de música que hayas elegido TÚ. Si a este vídeo se ha llegado solo (era el
           «siguiente» de otro), no se abre ningún Mix aunque sea música: sigue la reproducción automática normal. */
        /* «ha llegado solo» = lo ha puesto la app (botón «siguiente» o fin del vídeo anterior), que lo deja apuntado */
        var auto = ''; try { auto = sessionStorage.getItem('garbiAuto') || ''; } catch (e) {}
        AN.manual = auto !== cur;
        if (!inMix) { AN.mix = ''; AN.queue = []; }            /* vídeo de fuera de la lista: fuera del Mix */
        /* abierto desde una lista de reproducción (Ver más tarde, una lista tuya, un Mix de YouTube…): los siguientes
           son los de esa lista, en su orden */
        var fromList = ''; try { fromList = AN.manual ? (B.listFor(cur) || '') : ''; } catch (e) {}
        if (fromList) { AN.mix = fromList; AN.queue = []; inMix = false; AN.list = true; AN.pl = null; try { sessionStorage.setItem('garbiPlpOpen', '1'); } catch (e) {} }
        else if (!AN.mix) { AN.list = false; AN.pl = null; }
        AN.cur = cur; AN.at = Date.now();
        if (AN.hist[AN.hist.length - 1] !== cur) AN.hist.push(cur);
        if (AN.hist.length > 60) AN.hist = AN.hist.slice(-60);
        AN.next = inMix ? fromQueue(cur) : '';                 /* dentro del Mix: al momento, de la lista conocida */
        if (AN.next) AN.expect = AN.next;
        save();
        note('— nuevo vídeo ' + cur + ' · ' + (AN.manual ? 'ELEGIDO A MANO' : 'ha llegado solo') + (fromList ? ' · DESDE LA LISTA ' + fromList : '') + ' · esperado=' + (AN.expect || '-') + ' · mix=' + (AN.mix || '-') + ' · sesión=' + (IT.sap() ? 'sí' : 'NO'));
        try { ask(cur, 0); } catch (e) { note('ERROR ' + e); }
        setTimeout(function () { if (AN.cur === cur) try { askWeb(cur); } catch (e) {} }, 1500);
      }
      return AN.next;
    };
    /* aún se está preguntando a YouTube: mejor esperar un instante que coger un vídeo cualquiera de la lista de abajo */
    window.__garbiAutoNextPending = function () { return !AN.next && !!AN.at && Date.now() - AN.at < 4000 && !!IT.sap(); };
  })();

  /* ---------- hojas (abajo) dentro de la página ---------- */
  var SH = null;
  var closeSheet = function () { if (SH) { SH.remove(); SH = null; try { B.pageSheet(false); } catch (e) {} } };
  window.__garbiCloseSheet = function () { var w = !!SH; closeSheet(); return w; };
  var sheet = function (title) {
    closeSheet();
    SH = el('div'); SH.id = 'garbi-sh';
    var p = el('div', 'gs-p'); p.appendChild(el('div', 'gs-h'));
    if (title) p.appendChild(el('div', 'gs-ti', title));
    SH.appendChild(p);
    SH.addEventListener('click', function (e) { if (e.target === SH) closeSheet(); });
    var y0 = null;
    p.addEventListener('touchstart', function (e) { if (p.scrollTop <= 0) y0 = e.touches[0].clientY; }, { passive: true });
    p.addEventListener('touchmove', function (e) { if (y0 == null) return; var dy = e.touches[0].clientY - y0; if (dy > 0) p.style.transform = 'translateY(' + dy + 'px)'; }, { passive: true });
    p.addEventListener('touchend', function () { if (y0 == null) return; var m = /translateY\((\d+)/.exec(p.style.transform); y0 = null; if (m && +m[1] > 90) closeSheet(); else p.style.transform = ''; });
    document.body.appendChild(SH);
    try { B.pageSheet(true); } catch (e) {}
    return p;
  };

  /* «Guardar en…»: tus listas, con el icono marcado donde ya está el vídeo */
  var saveSheet = function (vid) {
    var p = sheet(__garbiT('Guardar en…'));
    var load = el('div', 'gs-load', __garbiT('Cargando tus listas…')); p.appendChild(load);
    IT.call('playlist/get_add_to_playlist', { videoIds: [vid], excludeWatchLater: false }).then(function (j) {
      load.remove();
      var pls = [];
      try { (j.contents[0].addToPlaylistRenderer.playlists || []).forEach(function (x) { if (x.playlistAddToOptionRenderer) pls.push(x.playlistAddToOptionRenderer); }); } catch (e) {}
      var txt = function (t) { return t ? (t.simpleText || (t.runs || []).map(function (r) { return r.text; }).join('')) : ''; };
      var priv = { PRIVATE: __garbiT('Privada'), PUBLIC: __garbiT('Pública'), UNLISTED: __garbiT('Oculta') };
      pls.forEach(function (pl) {
        var on = pl.containsSelectedVideos === 'ALL';
        var row = el('div', 'gs-row');
        var th = el('div', 'gs-th'); th.appendChild(svg(P.list, 20)); row.appendChild(th);
        var n = el('div', 'gs-n'); n.appendChild(el('div', '', txt(pl.title))); n.appendChild(el('div', '', priv[pl.privacy] || '')); row.appendChild(n);
        var ic = el('div'); ic.appendChild(svg(on ? P.saveOn : P.save)); row.appendChild(ic);
        row.addEventListener('click', function () {
          var add = !on;
          IT.call('browse/edit_playlist', { playlistId: pl.playlistId, actions: [add ? { addedVideoId: vid, action: 'ACTION_ADD_VIDEO' } : { removedVideoId: vid, action: 'ACTION_REMOVE_VIDEO_BY_VIDEO_ID' }] })
            .then(function () {
              on = add; ic.textContent = ''; ic.appendChild(svg(on ? P.saveOn : P.save)); ic.classList.remove('garbi-pop2'); void ic.offsetWidth; ic.classList.add('garbi-pop2');
              snack((add ? __garbiT('Guardado en ') : __garbiT('Quitado de ')) + txt(pl.title));
            }).catch(needLogin);
        });
        p.appendChild(row);
      });
      var nb = el('div', 'gs-btn'); nb.appendChild(svg(P.plus, 20)); nb.appendChild(el('span', '', __garbiT('Nueva lista')));
      nb.addEventListener('click', function () { newList(vid); });
      p.appendChild(nb);
    }).catch(function (e) { closeSheet(); needLogin(e); });
  };
  var newList = function (vid) {
    var p = sheet(__garbiT('Nueva lista'));
    var inp = el('input'); inp.placeholder = __garbiT('Elige un título'); inp.maxLength = 150; p.appendChild(inp);
    var priv = 'PRIVATE';
    var pv = el('div', 'gs-row'); var pvT = el('div', 'gs-n'); pvT.appendChild(el('div', '', __garbiT('Visibilidad'))); var pvV = el('div', '', __garbiT('Privada')); pvT.appendChild(pvV); pv.appendChild(pvT);
    var order = ['PRIVATE', 'UNLISTED', 'PUBLIC'], names = { PRIVATE: __garbiT('Privada'), UNLISTED: __garbiT('Oculta'), PUBLIC: __garbiT('Pública') };
    pv.addEventListener('click', function () { priv = order[(order.indexOf(priv) + 1) % 3]; pvV.textContent = names[priv]; });
    p.appendChild(pv);
    var ok = el('div', 'gs-btn gs-pri', __garbiT('Crear'));
    ok.addEventListener('click', function () {
      var t = inp.value.trim(); if (!t) { inp.focus(); return; }
      IT.call('playlist/create', { title: t, privacyStatus: priv, videoIds: [vid] }).then(function () { closeSheet(); snack(__garbiT('Guardado en ') + t); }).catch(needLogin);
    });
    p.appendChild(ok);
    setTimeout(function () { inp.focus(); }, 250);
  };
  /* información de los comentarios (botón ⓘ) */
  var commentsInfo = function () {
    var p = sheet(__garbiT('Información sobre los comentarios'));
    p.appendChild(el('div', 'gs-tx', __garbiT('Con «Destacados» ves primero los comentarios más relevantes. Con «Más recientes» ves todos los comentarios por orden de llegada, incluidos los que podrían ser spam.')));
  };
  window.__garbiSave = saveSheet;
  /* menú de opciones (hoja de abajo) para otras partes de la app */
  window.__garbiMenu = function (title, items) {
    var p = sheet(title || '');
    items.forEach(function (it) {
      var r = el('div', 'gs-row');
      if (it.ic) r.appendChild(svg(it.ic, 24));
      r.appendChild(el('div', 'gs-n', it.t));
      r.addEventListener('click', function () { closeSheet(); try { it.fn(); } catch (e) {} });
      p.appendChild(r);
    });
  };

  /* ---------- me gusta ---------- */
  var setLike = function (vid, on) {
    return IT.call(on ? 'like/like' : 'like/removelike', { target: { videoId: vid } });
  };

  /* ---------- página del vídeo ---------- */
  var vidOf = function (href) { var m = /[?&]v=([\w-]{6,})/.exec(href || ''); return m ? m[1] : ''; };
  var STOP = 'ytm-comments-entry-point-header-renderer, ytm-item-section-renderer[section-identifier="related-items"], ytm-related-chip-cloud-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-engagement-panel, ytm-reel-shelf-renderer, ytm-shorts-lockup-view-model, #garbi-wi';
  var cleanTitle = function () { return (document.title || '').replace(/\s*-\s*YouTube\s*$/, '').trim(); };
  var findTitleEl = function (t) {
    if (!t) return null;
    var c = document.querySelectorAll('h1, h2, h3, .slim-video-information-title, .slim-video-metadata-title, [class*="title"]');
    for (var i = 0; i < c.length; i++) {
      var e = c[i];
      if (e.closest('#garbi-wi, ytm-engagement-panel, ytm-media-item, ytm-video-with-context-renderer, ytm-compact-video-renderer')) continue;
      if ((e.textContent || '').trim() === t && e.getBoundingClientRect().height > 0) return e;
    }
    return null;
  };
  var sectionOf = function (t) {
    var cur = t, best = null;
    while (cur && cur.parentElement && cur.parentElement !== document.body) {
      var par = cur.parentElement;
      if (par.matches('ytm-app, ytm-watch, #app, .page-container, ytm-single-column-watch-next-results-renderer') || par.querySelector(STOP)) break;
      cur = par; best = cur;
    }
    return best;
  };
  var btnBy = function (root, re, notRe) {
    var bs = root.querySelectorAll('button, [role="button"]');
    for (var i = 0; i < bs.length; i++) {
      var l = (bs[i].getAttribute('aria-label') || bs[i].textContent || '').trim();
      if (re.test(l) && !(notRe && notRe.test(l))) return bs[i];
    }
    return null;
  };
  /* El botón «Me gusta» de la página. Antes se buscaba cualquier botón que dijera «me gusta» en alguna parte, y el
     botón del título (que lleva «… 1 K Me gusta …» en su descripción) salía primero: al pulsar el pulgar se abría
     la descripción. Ahora se busca por su sitio en la página y, si no, por una etiqueta que EMPIECE así. */
  var likeBtn = function (root) {
    var i, b, q = root.querySelectorAll('like-button-view-model button, #like-button button, ytm-like-button-renderer button, segmented-like-dislike-button-view-model button, toggle-button-view-model button');
    var bad = /no me gusta|dislike|visualizaci|views|je n.aime pas|不喜欢|踩|नापसंद|ez zai\w* [^.]{0,40}gustatzen|ez zait gustatzen|vues|观看|बार देखा|ikustaldi/i;
    for (i = 0; i < q.length; i++) {
      b = q[i];
      if (b.closest('dislike-button-view-model, #dislike-button, #garbi-wi')) continue;
      if (bad.test(b.getAttribute('aria-label') || '')) continue;
      if (b.closest('like-button-view-model, #like-button') || /me gusta|like|j.aime|赞|顶|पसंद|gustatzen zai|gustatu zai|gustatu izan/i.test(b.getAttribute('aria-label') || '')) return b;
    }
    q = root.querySelectorAll('button, [role="button"]');
    for (i = 0; i < q.length; i++) {
      b = q[i];
      if (b.closest('#garbi-wi')) continue;
      var l = (b.getAttribute('aria-label') || b.textContent || '').trim();
      if (l.length > 90 || bad.test(l)) continue;
      if (/^(me gusta|like\b|indica que te gusta|marcar? .{0,30}me gusta|a [\d.,]+ .{0,40}les gusta)/i.test(l) || /^[\d.,]+\s*(K|M|mil|mill\.?)?\s*me gusta$/i.test(l)) return b;
    }
    return null;
  };
  /* ---------- suscripción con elección de campana (Todas · Personalizadas · Ninguna) ---------- */
  var isSubTxt = function (b) {
    var t = ((b.getAttribute('aria-label') || '') + ' ' + (b.textContent || '')).replace(/\s+/g, ' ').trim();
    if (/\d[\d.,]*\s*(K|M|mil|mill\.?|万|亿)?\s*(de\s+)?(suscriptor|subscriber|abonné|harpidedun|位订阅者|सदस्य)/i.test(t)) return false;   // «30,6 K suscriptores» no es el botón
    if (b.closest('yt-subscribe-button-view-model, ytm-subscribe-button-renderer')) return true;        // por estructura: vale en cualquier idioma
    return /suscribirse|suscribir(te|me)?\b|suscrit[oa]\b|subscribe|(anular|cancelar)( la| tu)? suscripci|s.abonner|abonné|désabonner|订阅|सदस्यता|harpidetu|harpidetza/i.test(t);
  };
  var findSub = function (root) {
    var bs = (root || document).querySelectorAll('button, [role="button"]');
    for (var i = 0; i < bs.length; i++) if (!bs[i].closest('#garbi-wi, #garbi-chb, #garbi-sh') && isSubTxt(bs[i])) return bs[i];
    return null;
  };
  var subbedOf = function (b) { return !!b && /suscrit|subscribed|anular|abonné|désabonner|已订阅|退订|सदस्यता ली|harpidetuta|utzi harpidetza|kendu [^.]*harpidetza/i.test((b.getAttribute('aria-label') || '') + ' ' + b.textContent); };
  var findBell = function (root) {
    var bs = (root || document).querySelectorAll('button[aria-label], [role="button"][aria-label]');
    for (var i = 0; i < bs.length; i++) {
      if (bs[i].closest('#garbi-wi, #garbi-chb, #garbi-sh')) continue;
      if (/notificaci|notification|campana/i.test(bs[i].getAttribute('aria-label'))) return bs[i];
    }
    return null;
  };
  var LV = { all: /^todas|^all/i, pers: /^personaliz|^personali/i, none: /^ninguna|^none/i };
  /* campana por la API de YouTube (cuando la página no tiene el botón de la campana) */
  var chanPath = function (root) {
    var m = /^\/(@[^/]+|channel\/UC[\w-]+)/.exec(location.pathname);
    if (m) return '/' + m[1];
    var a = (root || document).querySelector('a[href^="/@"], a[href^="/channel/UC"]');
    return a ? a.getAttribute('href').split(/[?#]/)[0] : '';
  };
  var bellApi = function (root, lv) {
    var path = chanPath(root);
    if (!path) return Promise.reject('nochan');
    var cid = /^\/channel\/(UC[\w-]+)/.exec(path);
    var getId = cid ? Promise.resolve(cid[1]) : IT.call('navigation/resolve_url', { url: 'https://www.youtube.com' + path }).then(function (j) {
      var id = j && j.endpoint && j.endpoint.browseEndpoint && j.endpoint.browseEndpoint.browseId;
      if (!id) throw 'nochan'; return id;
    });
    return getId.then(function (id) { return IT.call('browse', { browseId: id }); }).then(function (j) {
      var want = LV[lv], found = null;
      var txt = function (t) { return t ? (t.simpleText || (t.runs || []).map(function (r) { return r.text; }).join('') || t.content || '') : ''; };
      var walk = function (o, d) {
        if (!o || typeof o !== 'object' || found || d > 40) return;
        var ep = o.serviceEndpoint || o.command || o.onTap;
        var params = null;
        var findP = function (x, dd) {
          if (!x || typeof x !== 'object' || params || dd > 8) return;
          if (x.modifyChannelNotificationPreferenceEndpoint) { params = x.modifyChannelNotificationPreferenceEndpoint.params; return; }
          for (var k in x) findP(x[k], dd + 1);
        };
        if (ep) findP(ep, 0);
        if (params) {
          var label = txt(o.text) || txt(o.title) || (o.text && o.text.content) || '';
          if (want.test(label.trim())) { found = params; return; }
        }
        for (var k in o) walk(o[k], d + 1);
      };
      walk(j, 0);
      if (!found) throw 'nobell';
      return IT.call('notification/modify_channel_preference', { params: found });
    });
  };
  /* abre el menú de la campana de YouTube y elige la opción (Todas/Personalizadas/Ninguna) */
  var setBell = function (root, lv, done) {
    var tries = 0;
    var wait = setInterval(function () {
      var bell = findBell(root);
      if (!bell && ++tries < 10) return;
      clearInterval(wait);
      if (!bell) { bellApi(root, lv).then(function () { if (done) done(true); }).catch(function () { if (done) done(false); }); return; }
      bell.click();
      var n = 0;
      var pick = setInterval(function () {
        var its = document.querySelectorAll('[role="menuitem"], [role="option"], ytm-menu-service-item-renderer, ytm-menu-item, .menu-item, ytm-bottom-sheet-renderer button, yt-list-item-view-model, [class*="list-item"]');
        for (var i = 0; i < its.length; i++) {
          var t = (its[i].textContent || '').trim();
          if (LV[lv].test(t)) { clearInterval(pick); (its[i].querySelector('button') || its[i]).click(); if (done) done(true); return; }
        }
        if (++n > 25) { clearInterval(pick); bellApi(root, lv).then(function () { if (done) done(true); }).catch(function () { if (done) done(false); }); }
      }, 100);
    }, 200);
  };
  var BELL_ALL = 'M7.58 4.08 6.15 2.65C3.75 4.48 2.17 7.3 2.03 10.5h2c.15-2.65 1.51-4.97 3.55-6.42zm12.39 6.42h2c-.15-3.2-1.73-6.02-4.12-7.85l-1.42 1.43c2.02 1.45 3.39 3.77 3.54 6.42zM18 11c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2v-5zm-6 11c.14 0 .27-.01.4-.04.65-.14 1.18-.58 1.44-1.18.1-.24.15-.5.15-.78h-4c.01 1.1.9 2 2.01 2z';
  var BELL_OFF = 'M20 18.69 7.84 6.14 5.27 3.49 4 4.76l2.8 2.8v.01c-.52.99-.8 2.16-.8 3.42v5l-2 2v1h13.73l2 2L21 19.72l-1-1.03zM12 22c1.11 0 2-.89 2-2h-4c0 1.11.89 2 2 2zm6-7.32V11c0-3.08-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68c-.15.03-.29.08-.42.12-.1.03-.2.07-.3.11h-.01c-.01 0-.01 0-.02.01-.23.09-.46.2-.68.31 0 0-.01 0-.01.01L18 14.68z';
  /* el botón «Suscribirse / Suscrito/a ▾» de la app: siempre deja elegir la campana */
  var subMenu = function (root, name, after) {
    var sb = findSub(root);
    if (!sb) { snack(__garbiT('No se ha encontrado el botón de suscripción')); return; }
    var subbed = subbedOf(sb);
    var levels = [
      { t: __garbiT('Todas'), s: __garbiT('Te avisamos de todos los vídeos nuevos'), ic: BELL_ALL, k: 'all' },
      { t: __garbiT('Personalizadas'), s: __garbiT('Solo algunos avisos, elegidos por YouTxuf'), ic: P.bell, k: 'pers' },
      { t: __garbiT('Ninguna'), s: __garbiT('Suscrito, pero sin avisos'), ic: BELL_OFF, k: 'none' }
    ];
    var p = sheet(subbed ? __garbiT('Notificaciones') : __garbiT('Suscribirse') + (name ? ' a ' + name : ''));
    if (!subbed) p.appendChild(el('div', 'gs-tx', __garbiT('Elige qué avisos quieres recibir de este canal.')));
    levels.forEach(function (L) {
      var r = el('div', 'gs-row');
      r.appendChild(svg(L.ic, 24));
      var n = el('div', 'gs-n'); n.appendChild(el('div', '', L.t)); n.appendChild(el('div', '', L.s)); r.appendChild(n);
      r.addEventListener('click', function () {
        closeSheet();
        var fin = function () { setTimeout(function () { if (after) after(); }, 400); };
        if (!subbed) {
          sb.click();
          if (L.k === 'pers') { snack(__garbiT('Te has suscrito')); fin(); return; }
          setTimeout(function () {
            setBell(root, L.k, function (ok) { snack(ok ? 'Te has suscrito · Notificaciones: ' + L.t.toLowerCase() : __garbiT('Te has suscrito')); fin(); });
          }, 700);
        } else {
          setBell(root, L.k, function (ok) { snack(ok ? __garbiT('Notificaciones: ') + L.t.toLowerCase() : __garbiT('No se ha podido cambiar la campana')); fin(); });
        }
      });
      p.appendChild(r);
    });
    if (subbed) {
      var u = el('div', 'gs-row'); u.appendChild(svg('M15 8c0-1.42-.5-2.73-1.33-3.76.42-.14.86-.24 1.33-.24 2.21 0 4 1.79 4 4s-1.79 4-4 4c-.43 0-.84-.09-1.23-.21-.03-.01-.06-.02-.1-.03A5.98 5.98 0 0 0 15 8zm1.66 5.13C18.03 14.06 19 15.32 19 17v3h4v-3c0-2.18-3.58-3.47-6.34-3.87zM9 4c2.21 0 4 1.79 4 4s-1.79 4-4 4-4-1.79-4-4 1.79-4 4-4zm0 9c2.67 0 8 1.34 8 4v3H1v-3c0-2.66 5.33-4 8-4z', 24));
      u.appendChild(el('div', 'gs-n', __garbiT('Anular suscripción')));
      u.addEventListener('click', function () { closeSheet(); sb.click(); setTimeout(function () { if (after) after(); }, 1200); });
      p.appendChild(u);
    }
  };

  var chanCache = {};
  var chanInfo = function (vid, cb) {
    if (chanCache[vid]) { cb(chanCache[vid]); return; }
    fetch('https://www.youtube.com/oembed?format=json&url=' + encodeURIComponent('https://www.youtube.com/watch?v=' + vid))
      .then(function (r) { return r.json(); })
      .then(function (j) { var c = { url: (j.author_url || '').replace(/^https?:\/\/[^/]+/, ''), name: j.author_name || '' }; if (c.url) chanCache[vid] = c; cb(c.url ? c : null); })
      .catch(function () { cb(null); });
  };
  /* foto del canal sacada de su página (cuando la del vídeo no la trae) */
  var photoCache = {};
  var chanPhoto = function (path, cb) {
    if (photoCache[path]) { cb(photoCache[path]); return; }
    fetch(path, { credentials: 'same-origin' }).then(function (r) { return r.text(); }).then(function (h) {
      var m = /<meta property="og:image" content="([^"]+)"/.exec(h) || /<link rel="image_src" href="([^"]+)"/.exec(h)
        || /"avatar":\{"thumbnails":\[\{"url":"([^"]+)"/.exec(h) || /(https:\\?\/\\?\/yt3\.(?:ggpht|googleusercontent)\.com\\?\/[^"\\\s]+)/.exec(h);
      if (m) m[1] = m[1].replace(/\\\//g, '/');
      var u = m ? m[1].replace(/\\u0026/g, '&').replace(/=s\d+[^"]*$/, '=s88-c-k-c0x00ffffff-no-rj') : '';
      if (u) photoCache[path] = u;
      cb(u);
    }).catch(function () { cb(''); });
  };
  var WI = null, wiVid = '', wiSec = null;
  var buildWatch = function () {
    if (location.pathname !== '/watch') { if (WI) { WI.remove(); WI = null; } if (wiSec) { wiSec.classList.remove('garbi-hid'); wiSec = null; } return; }
    var vid = vidOf(location.href), t = cleanTitle();
    if (!vid || !t) return;
    if (WI && wiVid === vid && WI.isConnected && wiSec && wiSec.isConnected) { refreshWatch(); return; }
    var te = findTitleEl(t);
    if (!te) return;
    var sec = sectionOf(te);
    if (!sec) return;
    if (wiSec && wiSec !== sec) wiSec.classList.remove('garbi-hid');
    if (WI) WI.remove();
    wiVid = vid; wiSec = sec;
    WI = el('div'); WI.id = 'garbi-wi';
    WI.dataset.born = Date.now();
    var tt = el('div', 'gw-t'); WI.appendChild(tt);
    var m = el('div', 'gw-m'); var mt = el('div', 'gw-mt'); var mo = el('span', 'gw-more', __garbiT('más')); m.appendChild(mt); m.appendChild(mo); WI.appendChild(m);
    var openDesc = function () { var x = findTitleEl(cleanTitle()) || te; try { x.click(); } catch (e) {} var b = btnBy(sec, /^(más|mostrar más|\.\.\.más|more|plus|afficher plus|\.\.\.plus|更多|展开|ज़्यादा|और देखें|…?gehiago|erakutsi gehiago)$/i); if (b) b.click(); };
    tt.addEventListener('click', openDesc); m.addEventListener('click', openDesc);
    var r = el('div', 'gw-r');
    var av = el('img', 'gw-av'); r.appendChild(av);
    av.addEventListener('error', function () { av.removeAttribute('src'); });
    var sub = el('div', 'gw-sub'); r.appendChild(sub);
    r.appendChild(el('div', 'gw-sp'));
    var mk = function (d, rot) { var b = el('div', 'gw-i'); b.appendChild(svg(d, 24, rot)); r.appendChild(b); return b; };
    var bl = mk(P.like), bd = mk(P.like, true), bs = mk(P.share), bv = mk(P.save), bm = mk(P.more);
    bl.classList.add('garbi-acc'); bd.classList.add('garbi-acc'); bv.classList.add('garbi-acc'); sub.classList.add('garbi-acc');
    WI.appendChild(r);
    /* cajón de comentarios, como en la app: «Comentarios 127» y «Añade un comentario…» */
    var cc = el('div', 'gw-cc');
    var ch = el('div', 'gw-ch'); ch.appendChild(el('b', '', __garbiT('Comentarios'))); ch.appendChild(el('span', 'gw-cn', '')); cc.appendChild(ch);
    var cr = el('div', 'gw-cr garbi-acc');
    var me0 = null; try { me0 = JSON.parse(localStorage.getItem('garbiMe') || 'null'); } catch (e) {}
    var cav;
    if (me0 && me0.photo) { cav = el('img', 'gw-ca'); cav.src = me0.photo; } else cav = el('div', 'gw-ca', ((me0 && me0.name) || '').slice(0, 1).toUpperCase());
    cr.appendChild(cav); cr.appendChild(el('div', 'gw-ci', __garbiT('Añade un comentario…'))); cc.appendChild(cr);
    WI.appendChild(cc);
    var findComments = function () {
      var c = document.querySelector('ytm-comments-entry-point-header-renderer, ytm-comments-entry-point-teaser-renderer, [class*="comments-entry-point"], [class*="CommentsEntryPoint"]');
      if (c && !c.closest('#garbi-wi')) return c;
      var all = document.querySelectorAll('button, [role="button"], h2, h3, span, div');
      for (var i = 0; i < all.length; i++) {
        var e = all[i];
        if (e.closest('#garbi-wi, ytm-engagement-panel, #garbi-sh') || e.children.length > 6) continue;
        var t = (e.textContent || '').trim();
        if (/^(comentarios|comments|commentaires|iruzkinak)\b|^(评论|टिप्पणियां)/i.test(t) && t.length < 220) return e;
      }
      return null;
    };
    cc.addEventListener('click', function () {
      var c = findComments(), opened = function () { var p = document.querySelector('ytm-engagement-panel'); return document.body.hasAttribute('engagement-panel-open') || (p && p.getBoundingClientRect().height > 100 && getComputedStyle(p).display !== 'none'); };
      if (c) { var t = c.closest('button, [role="button"], a') || c.querySelector('button, [role="button"]') || c; try { t.click(); } catch (e) {} if (t !== c) setTimeout(function () { if (!opened()) try { c.click(); } catch (e) {} }, 250); }
      setTimeout(function () { if (!opened()) { try { B.openCommentsFor(vid); } catch (e) { snack(__garbiT('No se han podido abrir los comentarios')); } } }, c ? 800 : 0);
    });
    WI.__findComments = findComments;
    var clickOrig = function (re, notRe) { var b = btnBy(sec, re, notRe) || btnBy(document, re, notRe); if (b) { b.click(); return true; } return false; };
    var pop = function (b) { b.classList.remove('garbi-pop2'); void b.offsetWidth; b.classList.add('garbi-pop2'); };
    bl.addEventListener('click', function () { pop(bl); var ob = likeBtn(sec) || likeBtn(document); if (ob) ob.click(); else { var on = !bl.classList.contains('gw-on'); setLike(vid, on).then(function () { refreshWatch(on); }).catch(needLogin); } setTimeout(refreshWatch, 400); });
    bd.addEventListener('click', function () { pop(bd); if (!clickOrig(/no me gusta|dislike|je n.aime pas|不喜欢|踩|नापसंद|ez zai\w* [^.]{0,40}gustatzen|ez zait gustatzen/i)) IT.call('like/dislike', { target: { videoId: vid } }).catch(needLogin); setTimeout(refreshWatch, 400); });
    bs.addEventListener('click', function () { try { B.shareSheet(vid, cleanTitle(), false); } catch (e) {} });
    bv.addEventListener('click', function () { saveSheet(vid); });
    bm.addEventListener('click', function () { if (!clickOrig(/más acciones|more actions|otras acciones/i)) openDesc(); });
    var ownerLink = function () {
      var a = sec.querySelector('a[href^="/@"], a[href^="/channel/"], a[href^="/c/"], a[href^="/user/"]');
      if (a) return a;
      // sin enlace: la fila del canal (la que dice «… suscriptores»)
      var cs = sec.querySelectorAll('a, button, [role="button"], [class*="owner"], [class*="channel"]');
      for (var i = 0; i < cs.length; i++) if (/suscriptor|subscriber|abonné|订阅者|सदस्य|harpidedun/i.test(cs[i].textContent || '') && !isSubTxt(cs[i])) return cs[i];
      return null;
    };
    var openChannel = function (u) {
      var abs = u.indexOf('http') === 0 ? u.replace('://www.youtube.com', '://m.youtube.com') : 'https://m.youtube.com' + u;
      try { if (B.openBrowse) { B.openBrowse(abs); return; } } catch (e) {}
      go(abs);
    };
    av.addEventListener('click', function () {
      var a = ownerLink();
      if (a && a.getAttribute && a.getAttribute('href')) { openChannel(a.getAttribute('href')); return; }
      if (WI.dataset.ch) { openChannel(WI.dataset.ch); return; }
      chanInfo(vid, function (c) { if (c && c.url) openChannel(c.url); else if (a) a.click(); else snack(__garbiT('No se ha encontrado el canal')); });
    });
    // sin datos del canal en la página: se piden aparte (nombre y dirección)
    chanInfo(vid, function (c) { if (c && WI && wiVid === vid) { WI.dataset.ch = c.url; WI.dataset.chn = c.name;
      setTimeout(function () { if (WI && wiVid === vid && !av.getAttribute('src')) chanPhoto(c.url, function (u) { if (u && WI && wiVid === vid && !av.getAttribute('src')) av.src = u; }); }, 900); var mt0 = WI.querySelector('.gw-mt'); if (mt0) mt0.dataset.k = ''; refreshWatch(); } });
    var nameOf = function () { var a = sec.querySelector('a[href^="/@"]'); return a ? (a.textContent || '').trim().split('\n')[0] : ''; };
    sub.addEventListener('click', function () { subMenu(sec, '', function () { sub.dataset.k = ''; refreshWatch(); }); });
    sec.parentElement.insertBefore(WI, sec);
    sec.classList.add('garbi-hid');
    refreshWatch();
    WI.style.animation = 'garbiWiIn .28s cubic-bezier(.2,0,0,1) both';
    try { B.watchReady(vid); } catch (e) {}
  };
  var refreshWatch = function () {
    if (!WI || !wiSec) return;
    var sec = wiSec, t = cleanTitle();
    var tt = WI.querySelector('.gw-t'); if (tt.textContent !== t) tt.textContent = t;
    // canal
    var a = sec.querySelector('a[href^="/@"], a[href^="/channel/"], a[href^="/c/"], a[href^="/user/"]');
    var handle = '';
    if (a) { var h = a.getAttribute('href'); handle = /^\/@/.test(h) ? decodeURIComponent(h.slice(1).split(/[/?]/)[0]) : (a.textContent || '').trim(); }
    if (!handle && WI.dataset.ch) handle = /^\/@/.test(WI.dataset.ch) ? decodeURIComponent(WI.dataset.ch.slice(1)) : (WI.dataset.chn || '');
    var img = sec.querySelector('img[src*="yt3."], img[src*="ggpht"], ytm-profile-icon img, a[href^="/@"] img');
    var av = WI.querySelector('.gw-av'); var src = img && (img.currentSrc || img.src || img.getAttribute('data-src') || '');
    if (src && /^data:|^about:/.test(src)) src = '';
    if (src && av.getAttribute('src') !== src) av.src = src;
    // sin foto en la página: se saca de la página del canal (una vez por vídeo, y otra si falla)
    if (!av.getAttribute('src')) {
      var cp = (a && a.getAttribute('href') ? a.getAttribute('href').split(/[?#]/)[0] : '') || WI.dataset.ch || '';
      var tries = +(WI.dataset.avTry || 0), now = Date.now();
      if (cp && tries < 3 && now - (+(WI.dataset.avAt || 0)) > 2500 && now - (+(WI.dataset.born || now)) > 800) {
        WI.dataset.avTry = tries + 1; WI.dataset.avAt = now;
        var forVid = wiVid;
        chanPhoto(cp, function (u) { if (u && WI && wiVid === forVid && !av.getAttribute('src')) av.src = u; });
      }
    }
    // me gusta
    var lb = likeBtn(sec) || likeBtn(document);
    var db = btnBy(sec, /no me gusta|dislike|je n.aime pas|不喜欢|踩|नापसंद|ez zai\w* [^.]{0,40}gustatzen|ez zait gustatzen/i);
    var likes = lb ? ((lb.textContent || '').trim() || ((lb.getAttribute('aria-label') || '').match(/\d[\d.,]*\s*(K|M|mil)?/) || [''])[0]) : '';
    var lon = lb && lb.getAttribute('aria-pressed') === 'true', don = db && db.getAttribute('aria-pressed') === 'true';
    var bl = WI.querySelectorAll('.gw-i')[0], bd = WI.querySelectorAll('.gw-i')[1];
    var setIco = function (b, on, rot) { if (b.dataset.on === String(on)) return; b.dataset.on = String(on); b.textContent = ''; b.appendChild(svg(on ? P.likeOn : P.like, 24, rot)); b.classList.toggle('gw-on', on); };
    setIco(bl, !!lon, false); setIco(bd, !!don, true);
    // visitas y fecha: el texto más corto de la sección que hable de visualizaciones
    var meta = '';
    var all = sec.querySelectorAll('span, div');
    for (var i = 0; i < all.length; i++) {
      var tx = (all[i].textContent || '').trim();
      if (/visualizaci|vistas|views|vues|观看|बार देखा|ikustaldi/i.test(tx) && tx.length < 90 && (!meta || tx.length < meta.length)) meta = tx;
    }
    var mt = WI.querySelector('.gw-mt');
    var agoT = ''; try { agoT = (window.__garbiAgoData && window.__garbiAgoData.cur[wiVid]) || ''; } catch (e) {}
    if (agoT && /hace\s+\d|\bago\b/i.test(meta)) agoT = '';            /* YouTube ya la pone */
    var key = handle + '|' + likes + '|' + meta + '|' + agoT;
    if (mt.dataset.k !== key) {
      mt.dataset.k = key; mt.textContent = '';
      if (handle) mt.appendChild(el('b', '', handle));
      var parts = [];
      if (likes && /\d/.test(likes)) parts.push(likes + ' Me gusta');
      if (meta) parts.push(meta.replace(/\s*\.\.\.\s*más$/i, ''));
      if (agoT) parts.push(agoT);
      mt.appendChild(document.createTextNode(parts.join('  ·  ')));
    }
    // número de comentarios
    try {
      var cn = WI.querySelector('.gw-cn'), ce = WI.__findComments && WI.__findComments();
      var cm = ce ? /(?:comentarios|comments|commentaires|iruzkinak|评论|टिप्पणियां)\s*([\d.,]+(?:\s?(?:K|M|mil))?)/i.exec((ce.textContent || '').replace(/\s+/g, ' ')) : null;
      if (cm && cn.textContent !== cm[1]) cn.textContent = cm[1];
    } catch (e) {}
    // suscripción
    var sb = findSub(sec);
    var subbed = sb && /suscrit|subscribed|anular|abonné|désabonner|已订阅|退订|सदस्यता ली|harpidetuta|utzi harpidetza|kendu [^.]*harpidetza/i.test((sb.getAttribute('aria-label') || '') + ' ' + sb.textContent);
    var sub = WI.querySelector('.gw-sub');
    var sk = sb ? (subbed ? 'on' : 'off') : 'none';
    if (sub.dataset.k !== sk) {
      sub.dataset.k = sk; sub.textContent = '';
      sub.style.display = sb ? '' : 'none';
      sub.classList.toggle('gw-no', !subbed);
      if (subbed) { sub.appendChild(svg(P.bell, 22)); sub.appendChild(svg(P.down, 18)); }
      else sub.appendChild(el('span', '', __garbiT('Suscribirse')));
    }
  };

  /* ---------- ⓘ en la cabecera de los comentarios ---------- */
  var addCommentsInfo = function () {
    var heads = document.querySelectorAll('ytm-engagement-panel .engagement-panel-section-list-header, ytm-engagement-panel-title-header-renderer, ytm-engagement-panel [class*="header"]');
    for (var i = 0; i < heads.length; i++) {
      var h = heads[i];
      if (h.querySelector('.garbi-ci') || !/comentarios|comments|commentaires|评论|टिप्पणियां|iruzkinak/i.test((h.textContent || '').slice(0, 60))) continue;
      var t = h.querySelector('h2, .engagement-panel-section-list-header-title, [class*="title"]');
      if (!t || !/^(comentarios|comments|commentaires|评论|टिप्पणियां|iruzkinak)/i.test((t.textContent || '').trim())) continue;
      var b = el('span', 'garbi-ci'); b.appendChild(svg(P.info, 22));
      b.addEventListener('click', function (e) { e.stopPropagation(); e.preventDefault(); commentsInfo(); }, true);
      t.parentElement.insertBefore(b, t.nextSibling);
      break;
    }
  };

  /* ---------- tarjetas de Inicio: me gusta, comentarios y guardar ---------- */
  var liked = {};
  /* ---------- tarjetas de Inicio como en la app: título arriba; foto, canal y visitas; me gusta, comentar, guardar y ⋯ ---------- */
  var DOTS = 'M7.5 12c0 .83-.67 1.5-1.5 1.5s-1.5-.67-1.5-1.5.67-1.5 1.5-1.5 1.5.67 1.5 1.5zm4.5-1.5c-.83 0-1.5.67-1.5 1.5s.67 1.5 1.5 1.5 1.5-.67 1.5-1.5-.67-1.5-1.5-1.5zm6 0c-.83 0-1.5.67-1.5 1.5s.67 1.5 1.5 1.5 1.5-.67 1.5-1.5-.67-1.5-1.5-1.5z';
  var shortNum = function (t) {
    // «Alan Barroso · 4,8 K visualizaciones · hace 1 hora» -> canal, «4,8 K», «hace 1 h»
    var parts = t.split(/\s*[·•]\s*/).map(function (x) { return x.trim(); }).filter(Boolean);
    var ch = '', views = '', ago = '';
    parts.forEach(function (x) {
      if (/visualiz|vistas|views|espectador/i.test(x)) views = x.replace(/\s*(de\s+)?(visualizaciones|visualización|vistas|views)\s*/i, '').trim();
      else if (/^hace|ago$|emitido|transmitido|^programado/i.test(x)) ago = x.replace(/\bhoras?\b/, 'h').replace(/\bminutos?\b/, 'min').replace(/\bsegundos?\b/, 's').replace(/\bdías?\b/, 'd').replace(/\bsemanas?\b/, 'sem').replace(/\bmeses\b|\bmes\b/, 'm').replace(/\baños?\b/, 'a');
      else if (!ch) ch = x;
    });
    return { ch: ch, views: views, ago: ago };
  };
  var addFeedActions = function () {
    if (location.pathname === '/watch' || /^\/(shorts|embed)/.test(location.pathname)) return;
    var items = document.querySelectorAll('ytm-rich-item-renderer ytm-media-item:not([data-garbi-fa]), ytm-rich-item-renderer ytm-video-with-context-renderer:not([data-garbi-fa])');
    for (var i = 0; i < items.length; i++) {
      var it = items[i];
      var a = it.querySelector('a[href*="/watch?v="]');
      var vid = a ? vidOf(a.getAttribute('href')) : '';
      if (!vid) { it.setAttribute('data-garbi-fa', '1'); continue; }
      var title = it.querySelector('h3, [class*="headline"], .media-item-headline');
      var thumbA = null;
      var imgs = it.querySelectorAll('a[href*="/watch?v="]');
      for (var k = 0; k < imgs.length; k++) if (imgs[k].querySelector('img, [class*="thumbnail"]')) { thumbA = imgs[k]; break; }
      if (!title || !thumbA || !(title.textContent || '').trim()) continue;   // aún sin pintar: se vuelve a mirar luego
      it.setAttribute('data-garbi-fa', '1');
      // el bloque de datos de YouTube: el antepasado del título más alto que no incluye la miniatura
      var det = title;
      while (det.parentElement && det.parentElement !== it && !det.parentElement.contains(thumbA)) det = det.parentElement;
      if (det.contains(thumbA)) continue;
      var avImg = det.querySelector('img');
      var avLink = det.querySelector('a[href^="/@"], a[href^="/channel/"], a[href^="/c/"], a[href^="/user/"]');
      var menuBtn = det.querySelector('ytm-menu-renderer button, button[aria-label*="cciones"], button[aria-label*="enú"], ytm-menu-renderer');
      var titleTxt = (title.textContent || '').trim();
      var dc = det.cloneNode(true);
      Array.prototype.forEach.call(dc.querySelectorAll('h3, [class*="headline"], ytm-menu-renderer, button, [class*="menu"]'), function (x) { x.remove(); });
      var rest = (dc.textContent || '').replace(titleTxt, ' ').replace(/\s+/g, ' ').trim();
      var bl0 = shortNum(rest);
      var card = el('div', 'garbi-card');
      var tt = el('div', 'gc-t', titleTxt); card.appendChild(tt);
      var row = el('div', 'gc-r');
      var av = el('img', 'gc-av'); if (avImg && (avImg.currentSrc || avImg.src)) av.src = avImg.currentSrc || avImg.src; row.appendChild(av);
      var info = el('div', 'gc-i');
      info.appendChild(el('div', 'gc-c', bl0.ch));
      var meta = el('div', 'gc-m');
      if (bl0.views) { meta.appendChild(svg('M8 5v14l11-7z', 12)); meta.appendChild(el('span', '', bl0.views)); }
      if (bl0.ago) meta.appendChild(el('span', '', bl0.ago));
      info.appendChild(meta);
      row.appendChild(info);
      var fa = el('div', 'garbi-fa');
      row.appendChild(fa);
      card.appendChild(row);
      (function (vid, fa, card, tt, av, avLink, menuBtn, a) {
        var mk = function (d) { var b = el('i'); b.appendChild(svg(d, 22)); fa.appendChild(b); return b; };
        var bl = mk(liked[vid] ? P.likeOn : P.like), bc = mk(P.comment), bv = mk(P.save), bm = mk(DOTS);
        bl.classList.add('garbi-acc'); bv.classList.add('garbi-acc');
        var stop = function (e) { e.preventDefault(); e.stopPropagation(); };
        ['click', 'touchstart', 'pointerdown', 'mousedown'].forEach(function (ev) {
          fa.addEventListener(ev, function (e) { e.stopPropagation(); if (ev === 'click') e.preventDefault(); }, ev === 'touchstart' ? { passive: true } : false);
        });
        bl.addEventListener('click', function (e) {
          stop(e);
          var on = !liked[vid];
          setLike(vid, on).then(function () {
            liked[vid] = on; bl.textContent = ''; bl.appendChild(svg(on ? P.likeOn : P.like, 22));
            bl.classList.remove('garbi-pop2'); void bl.offsetWidth; bl.classList.add('garbi-pop2');
            snack(on ? __garbiT('Te gusta este vídeo') : __garbiT('Ya no te gusta este vídeo'));
          }).catch(needLogin);
        });
        bc.addEventListener('click', function (e) { stop(e); try { B.openWatch('/watch?v=' + vid + '&garbi_c=1'); } catch (x) {} });
        bv.addEventListener('click', function (e) { stop(e); saveSheet(vid); });
        bm.addEventListener('click', function (e) { stop(e); if (menuBtn) { var b = menuBtn.matches('button') ? menuBtn : (menuBtn.querySelector('button') || menuBtn); b.click(); } });
        tt.addEventListener('click', function () { a.click(); });
        card.querySelector('.gc-i').addEventListener('click', function () { a.click(); });
        av.addEventListener('click', function (e) { e.stopPropagation(); if (avLink) avLink.click(); else a.click(); });
      })(vid, fa, card, tt, av, avLink, menuBtn, thumbA);
      det.parentElement.insertBefore(card, det.nextSibling);
      det.classList.add('garbi-hid');
      it.classList.add('garbi-c2');
    }
  };

  /* ---------- «Tú»: cabecera de la cuenta y «Mi biblioteca» ---------- */
  var youSt = el('style');
  youSt.textContent = [
    '#garbi-you{font-family:Roboto,Arial,sans-serif;color:#f1f1f1;padding:16px 16px 4px;background:#0f0f0f}',
    '#garbi-you .yh{display:flex;align-items:center;gap:16px}',
    '#garbi-you .yav{width:72px;height:72px;border-radius:50%;object-fit:cover;background:#e8453c;flex:none;display:flex;align-items:center;justify-content:center;font-size:34px;color:#fff;font-weight:500}',
    '#garbi-you .yn{font-size:24px;font-weight:700;line-height:30px}',
    '#garbi-you .yhd{font-size:12px;color:#aaa;margin-top:2px}',
    '#garbi-you .yb{display:flex;gap:8px;margin-top:16px}',
    '#garbi-you .yb div{flex:1;height:36px;border-radius:18px;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:500;background:rgba(255,255,255,.1)}',
    '#garbi-you .yb div.p{background:#f6d0c1;color:#0f0f0f}',
    '#garbi-you .yb div:active{opacity:.7}',
    '#garbi-lib{font-family:Roboto,Arial,sans-serif;color:#f1f1f1;padding:8px 0 24px;background:#0f0f0f}',
    '#garbi-lib .lt{font-size:20px;font-weight:700;padding:12px 16px 8px}',
    '#garbi-lib .lc{display:flex;gap:8px;padding:4px 16px 12px;overflow-x:auto}',
    '#garbi-lib .lc div{flex:none;display:flex;align-items:center;gap:2px;padding:7px 12px;border-radius:8px;background:rgba(255,255,255,.1);font-size:14px;font-weight:500}',
    '#garbi-lib .lc div.on{background:#f1f1f1;color:#0f0f0f}',
    '#garbi-lib .li{display:flex;align-items:center;gap:14px;padding:6px 16px}',
    '#garbi-lib .li:active{background:rgba(255,255,255,.08)}',
    '#garbi-lib .lth{width:144px;height:81px;border-radius:10px;background:#272727;display:flex;align-items:center;justify-content:center;color:#aaa;flex:none;position:relative;overflow:hidden}',
    '#garbi-lib .lth img{width:100%;height:100%;object-fit:cover}',
    '#garbi-lib .lth span{position:absolute;right:6px;bottom:6px;background:rgba(0,0,0,.7);border-radius:4px;padding:2px;display:flex;color:#fff}',
    '#garbi-lib .ln{flex:1;min-width:0}',
    '#garbi-lib .ln div:first-child{font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-lib .ln div+div{font-size:12px;color:#aaa;margin-top:3px}'
  ].join('\n');
  var acct = null, acctLoading = false, libData = null, libLoading = false, libSort = 'recent', libKind = 'all';
  var loadAcct = function () {
    if (acct || acctLoading || !IT.sap()) return;
    acctLoading = true;
    IT.call('account/account_menu', {}).then(function (j) {
      var h = null;
      try { h = j.actions[0].openPopupAction.popup.multiPageMenuRenderer.header.activeAccountHeaderRenderer; } catch (e) {}
      var t = function (x) { return x ? (x.simpleText || (x.runs || []).map(function (r) { return r.text; }).join('')) : ''; };
      if (h) acct = { name: t(h.accountName), handle: t(h.channelHandle), photo: (((h.accountPhoto || {}).thumbnails || []).slice(-1)[0] || {}).url || '' };
    }).catch(function () {}).then(function () { acctLoading = false; });
  };
  var loadLib = function () {
    if (libData || libLoading || !IT.sap()) return;
    libLoading = true;
    IT.call('playlist/get_add_to_playlist', { videoIds: ['dQw4w9WgXcQ'], excludeWatchLater: false }).then(function (j) {
      var out = [];
      try {
        (j.contents[0].addToPlaylistRenderer.playlists || []).forEach(function (x, i) {
          var r = x.playlistAddToOptionRenderer; if (!r) return;
          out.push({ id: r.playlistId, title: (r.title.simpleText || (r.title.runs || []).map(function (q) { return q.text; }).join('')), privacy: r.privacy, order: i });
        });
      } catch (e) {}
      libData = out;
    }).catch(function () { libData = []; }).then(function () { libLoading = false; });
  };
  var go = function (u) {
    var a = document.createElement('a'); a.href = u; a.style.display = 'none';
    (document.querySelector('ytm-app') || document.body).appendChild(a); a.click(); setTimeout(function () { a.remove(); }, 50);
  };
  /* ====== página «Tú» propia, como la de la app: cabecera, Historial, Mi biblioteca y pie ====== */
  var you2St = el('style');
  you2St.textContent = [
    'html.garbi-youpg ytm-browse>*:not(#garbi-yp){display:none!important}',
    'html.garbi-youpg #garbi-dlrow{display:none!important}',
    'html.garbi-youpg,html.garbi-youpg body,html.garbi-youpg ytm-app,html.garbi-youpg ytm-browse{background:#0f0f0f!important}',
    '#garbi-yp{font-family:Roboto,Arial,sans-serif;color:#f1f1f1;min-height:100vh;padding-bottom:80px;background:radial-gradient(120% 420px at 0% 0%,#4a1a08 0%,#2a1109 38%,rgba(15,15,15,0) 100%) no-repeat #0f0f0f}',
    '@keyframes gypIn{from{opacity:0}}',
    '#garbi-yp .cond{font-family:"Roboto Condensed","sans-serif-condensed",Roboto,sans-serif;font-weight:700;letter-spacing:-.2px}',
    '#garbi-yp .yh{display:flex;align-items:center;gap:16px;padding:20px 16px 0}',
    '#garbi-yp .yav{width:76px;height:76px;border-radius:50%;object-fit:cover;background:#f4511e;flex:none;display:flex;align-items:center;justify-content:center;font-size:38px;color:#fff}',
    '#garbi-yp .yn{font-size:26px;line-height:30px}',
    '#garbi-yp .yhd{font-size:12px;color:#aaa;margin-top:6px}',
    '#garbi-yp .yb{display:flex;gap:10px;padding:16px 16px 0}',
    '#garbi-yp .yb div{flex:1;height:40px;border-radius:20px;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:500;background:rgba(255,255,255,.1)}',
    '#garbi-yp .yb div.p{background:#f8d3c5;color:#0f0f0f}',
    '#garbi-yp .tap:active{opacity:.6}',
    '#garbi-yp .st{display:flex;align-items:center;gap:4px;font-size:20px;padding:26px 16px 12px}',
    '#garbi-yp .hs{display:flex;gap:12px;overflow-x:auto;padding:0 16px 4px;scrollbar-width:none}',
    '#garbi-yp .hs::-webkit-scrollbar,#garbi-yp .lc::-webkit-scrollbar{display:none}',
    '#garbi-yp .hc{flex:none;width:156px}',
    '#garbi-yp .hc.s{width:88px}',
    '#garbi-yp .ht{position:relative;width:100%;aspect-ratio:16/9;border-radius:10px;overflow:hidden;background:#272727}',
    '#garbi-yp .hc.s .ht{aspect-ratio:9/16}',
    '#garbi-yp .ht img{width:100%;height:100%;object-fit:cover;display:block}',
    '#garbi-yp .ht b{position:absolute;right:5px;bottom:5px;background:rgba(0,0,0,.75);border-radius:4px;padding:1px 4px;font-size:11px;font-weight:500}',
    '#garbi-yp .hr{display:flex;align-items:flex-start;margin-top:8px}',
    '#garbi-yp .hn{flex:1;min-width:0;font-size:13px;line-height:17px;font-weight:500;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}',
    '#garbi-yp .hm{width:22px;flex:none;color:#f1f1f1;margin-right:-6px}',
    '#garbi-yp .hb{font-size:11px;color:#aaa;margin-top:3px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-yp .lc{display:flex;gap:8px;padding:0 16px 14px;overflow-x:auto}',
    '#garbi-yp .lc div{flex:none;display:flex;align-items:center;gap:4px;height:34px;padding:0 12px;border-radius:8px;background:rgba(255,255,255,.1);font-size:14px;font-weight:500}',
    '#garbi-yp .lc div.on{background:#f1f1f1;color:#0f0f0f}',
    '#garbi-yp .li{display:flex;align-items:center;gap:16px;padding:9px 8px 9px 16px}',
    '#garbi-yp .li:active{background:rgba(255,255,255,.07)}',
    '#garbi-yp .lw{position:relative;width:140px;flex:none;padding-top:6px}',
    '#garbi-yp .lw:before{content:"";position:absolute;left:8px;right:8px;top:0;height:10px;border-radius:8px 8px 0 0;background:rgba(255,255,255,.28)}',
    '#garbi-yp .lw.one{padding-top:0}#garbi-yp .lw.one:before{display:none}',
    '#garbi-yp .lth{position:relative;width:140px;height:79px;border-radius:10px;background:#272727;overflow:hidden;display:flex;align-items:center;justify-content:center;color:#f1f1f1}',
    '#garbi-yp .lth img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:0;transition:opacity .25s}',
    '#garbi-yp .lth img.ok{opacity:1}',
    '#garbi-yp .lth span{position:absolute;right:6px;bottom:6px;background:rgba(0,0,0,.72);border-radius:4px;padding:2px;display:flex;color:#fff}',
    '#garbi-yp .lth em{position:absolute;inset:0;background:#272727;display:flex;align-items:center;justify-content:center}',
    '#garbi-yp .ln{flex:1;min-width:0}',
    '#garbi-yp .ln div:first-child{font-size:15px;line-height:20px;font-weight:500;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}',
    '#garbi-yp .ln div+div{font-size:12px;color:#aaa;margin-top:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-yp .lm{width:40px;height:40px;display:flex;align-items:center;justify-content:center;flex:none;border-radius:50%}',
    '#garbi-yp .ft{border-top:1px solid rgba(255,255,255,.1);margin-top:22px;padding:26px 16px 0;text-align:center;font-size:12px;font-weight:500;line-height:28px}',
    '#garbi-yp .ft span{margin:0 12px;white-space:nowrap}',
    '#garbi-yp .ft p{color:#717171;font-weight:400;margin:22px 0 0}',
    '#garbi-yp .sk{height:79px;margin:9px 16px;border-radius:10px;background:linear-gradient(90deg,#1c1c1c,#2a2a2a,#1c1c1c);background-size:200% 100%;animation:gypSk 1.2s linear infinite}',
    '@keyframes gypSk{to{background-position:-200% 0}}'
  ].join('\n');
  var txtOf = function (t) { return t ? (typeof t === 'string' ? t : (t.simpleText || t.content || (t.runs || []).map(function (r) { return r.text; }).join(''))) : ''; };
  var YP = { hist: null, histLoading: false, lists: null, listsLoading: false, thumbs: {}, sort: 'recent', kind: 'all', drawn: '' };
  try { YP.thumbs = JSON.parse(sessionStorage.getItem('garbiPlThumbs') || '{}'); } catch (e) {}
  var ypLoadHist = function () {
    if (YP.histLoading || (YP.hist && Date.now() - (YP.histAt || 0) < 45000)) return;
    YP.histLoading = true; YP.histAt = Date.now();
    IT.call('browse', { browseId: 'FEhistory' }).then(function (j) {
      var out = [], seen = {};
      var walk = function (o, d) {
        if (!o || typeof o !== 'object' || out.length >= 14 || d > 40) return;
        if (o.shortsLockupViewModel) {
          var sv = o.shortsLockupViewModel, m = /"videoId":"([\w-]{11})"/.exec(JSON.stringify(sv));
          if (m && !seen[m[1]]) { seen[m[1]] = 1; out.push({ id: m[1], t: txtOf((sv.overlayMetadata || {}).primaryText), by: '', len: '', s: true }); }
          return;
        }
        if (typeof o.videoId === 'string' && (o.title || o.headline)) {
          if (!seen[o.videoId]) {
            seen[o.videoId] = 1;
            out.push({ id: o.videoId, t: txtOf(o.title || o.headline), by: txtOf(o.shortBylineText || o.ownerText || o.longBylineText), len: txtOf(o.lengthText), s: !o.lengthText && /shorts/i.test(JSON.stringify(o.navigationEndpoint || {}).slice(0, 400)) });
          }
          return;
        }
        if (o.lockupViewModel && o.lockupViewModel.contentId && /VIDEO/.test(o.lockupViewModel.contentType || 'VIDEO')) {
          var lv = o.lockupViewModel, md = (lv.metadata || {}).lockupMetadataViewModel || {};
          if (!seen[lv.contentId] && /^[\w-]{11}$/.test(lv.contentId)) {
            seen[lv.contentId] = 1;
            var by = ''; try { by = txtOf(md.metadata.contentMetadataViewModel.metadataRows[0].metadataParts[0].text); } catch (e) {}
            var ln = (/"text":"(\d{1,2}:\d{2}(?::\d{2})?)"/.exec(JSON.stringify(lv.contentImage || {})) || [])[1] || '';
            out.push({ id: lv.contentId, t: txtOf(md.title), by: by, len: ln, s: false });
          }
          return;
        }
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) walk(o[i], d + 1); return; }
        for (var k in o) walk(o[k], d + 1);
      };
      walk(j, 0);
      if (out.length || !YP.hist) YP.hist = out;
    }).catch(function () { if (!YP.hist) YP.hist = []; }).then(function () { YP.histLoading = false; });
  };
  var ypLoadLists = function () {
    if (YP.listsLoading || (YP.lists && Date.now() - (YP.listsAt || 0) < 120000)) return;
    YP.listsLoading = true; YP.listsAt = Date.now();
    var fromAgg = IT.call('browse', { browseId: 'FEplaylist_aggregation' }).then(function (j) {
      var out = [], seen = {};
      var walk = function (o, d) {
        if (!o || typeof o !== 'object' || d > 40) return;
        var lv = o.lockupViewModel;
        if (lv && lv.contentId && /PLAYLIST|PODCAST|ALBUM/.test(lv.contentType || '')) {
          if (!seen[lv.contentId]) {
            seen[lv.contentId] = 1;
            var md = (lv.metadata || {}).lockupMetadataViewModel || {}, sub = [];
            try { md.metadata.contentMetadataViewModel.metadataRows.forEach(function (r) { (r.metadataParts || []).forEach(function (p) { var x = txtOf(p.text); if (x && sub.length < 3 && !/ver la lista|view full/i.test(x)) sub.push(x); }); }); } catch (e) {}
            var th = (/"url":"(https:[^"]*ytimg[^"]*)"/.exec(JSON.stringify(lv.contentImage || {})) || [])[1] || '';
            out.push({ id: lv.contentId, title: txtOf(md.title), sub: sub.join(' · '), th: th.replace(/\\u0026/g, '&') });
          }
          return;
        }
        var pr = o.playlistRenderer || o.gridPlaylistRenderer || o.compactPlaylistRenderer;
        if (pr && pr.playlistId && !seen[pr.playlistId]) {
          seen[pr.playlistId] = 1;
          var t2 = (/"url":"(https:[^"]*ytimg[^"]*)"/.exec(JSON.stringify(pr.thumbnail || pr.thumbnails || {})) || [])[1] || '';
          out.push({ id: pr.playlistId, title: txtOf(pr.title), sub: txtOf(pr.shortBylineText || pr.longBylineText), th: t2.replace(/\\u0026/g, '&') });
          return;
        }
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) walk(o[i], d + 1); return; }
        for (var k in o) walk(o[k], d + 1);
      };
      walk(j, 0);
      return out;
    }).catch(function () { return []; });
    var fromMine = IT.call('playlist/get_add_to_playlist', { videoIds: ['dQw4w9WgXcQ'], excludeWatchLater: false }).then(function (j) {
      var out = [], pv = { PRIVATE: __garbiT('Privada'), PUBLIC: __garbiT('Pública'), UNLISTED: __garbiT('Oculta') };
      try { (j.contents[0].addToPlaylistRenderer.playlists || []).forEach(function (x) { var r = x.playlistAddToOptionRenderer; if (r) out.push({ id: r.playlistId, title: txtOf(r.title), sub: (pv[r.privacy] || '') + ' · Lista de reproducción', th: '' }); }); } catch (e) {}
      return out;
    }).catch(function () { return []; });
    Promise.all([fromAgg, fromMine]).then(function (r) {
      var all = [], seen = {};
      r[0].concat(r[1]).forEach(function (p) { if (!seen[p.id]) { seen[p.id] = 1; all.push(p); } });
      var nl = all.filter(function (p) { return p.id !== 'LL' && p.id !== 'WL'; });
      if (nl.length || !YP.lists) YP.lists = nl;
      YP.listsLoading = false;
    });
  };
  /* portada de una lista: su primer vídeo */
  var ypThumb = function (id, img) {
    var set = function (v) { if (!v) return; img.onload = function () { img.classList.add('ok'); }; img.src = v.indexOf('http') === 0 ? v : 'https://i.ytimg.com/vi/' + v + '/mqdefault.jpg'; };
    if (YP.thumbs[id]) { set(YP.thumbs[id]); return; }
    IT.call('browse', { browseId: 'VL' + id }).then(function (j) {
      var m = /"videoId":"([\w-]{11})"/.exec(JSON.stringify(j));
      if (m) { YP.thumbs[id] = m[1]; try { sessionStorage.setItem('garbiPlThumbs', JSON.stringify(YP.thumbs)); } catch (e) {} set(m[1]); }
    }).catch(function () {});
  };
  var ypMenu = function (title, url, playUrl) {
    var items = [];
    if (playUrl) items.push({ t: __garbiT('Reproducir'), ic: 'M8 5v14l11-7z', fn: function () { go(playUrl); } });
    items.push({ t: __garbiT('Abrir'), ic: P.list, fn: function () { go(url); } });
    items.push({ t: __garbiT('Compartir'), ic: P.share, fn: function () { try { B.shareLink('https://www.youtube.com' + url, title); } catch (e) {} } });
    window.__garbiMenu(title, items);
  };
  var buildYou = function () {
    var on = /^\/feed\/(you|library)/.test(location.pathname) && !!IT.sap();
    document.documentElement.classList.toggle('garbi-youpg', on);
    var root = document.getElementById('garbi-yp');
    if (!on) { if (root) root.remove(); YP.drawn = ''; return; }
    if (!you2St.isConnected && document.head) document.head.appendChild(you2St);
    var host = document.querySelector('ytm-browse');
    if (!host) { document.documentElement.classList.remove('garbi-youpg'); return; }
    loadAcct(); ypLoadHist(); ypLoadLists();
    // nombre y @ de la página de YouTube mientras llega (o si falla) la consulta de la cuenta
    // datos de la cuenta: la consulta, o lo que diga la página de YouTube, o lo guardado de la última vez
    if (!YP.me) { try { YP.me = JSON.parse(localStorage.getItem('garbiMe') || 'null'); } catch (e) {} if (!YP.me) YP.me = { name: '', handle: '', photo: '' }; }
    var me = YP.me, before = me.name + me.handle + me.photo;
    if (acct) { me.name = acct.name || me.name; me.handle = acct.handle || me.handle; me.photo = acct.photo || me.photo; }
    if (!me.name || !me.handle) {
      var kids = host.children, ytTxt = '';
      for (var ki = 0; ki < kids.length; ki++) if (kids[ki].id !== 'garbi-yp') ytTxt += ' ' + (kids[ki].textContent || '');
      if (!me.handle) { var hm = /@[A-Za-z0-9_.\-]{3,30}/.exec(ytTxt); if (hm) me.handle = hm[0].replace(/(Ver|Cambiar|Cuenta).*$/, ''); }
      if (!me.name) {
        var hs = host.querySelectorAll('h1, h2, h3, [class*="title"], [class*="name"]');
        for (var i = 0; i < hs.length && !me.name; i++) { if (hs[i].closest('#garbi-yp, #garbi-dlrow')) continue; var tx = (hs[i].textContent || '').trim(); if (tx && tx.length < 40 && tx.indexOf('@') < 0 && !/historial|biblioteca|listas|descargas|ajustes/i.test(tx)) me.name = tx; }
      }
    }
    if (!me.photo) { var pi = document.querySelector('ytm-topbar-menu-button-renderer img, ytm-pivot-bar-renderer img'); if (pi && (pi.currentSrc || pi.src)) me.photo = pi.currentSrc || pi.src; }
    if (me.name + me.handle + me.photo !== before) { try { localStorage.setItem('garbiMe', JSON.stringify(me)); } catch (e) {} }
    var name = me.name, handle = me.handle, photo = me.photo;
    var key = [name, handle, photo, YP.hist ? YP.hist.map(function (v) { return v.id; }).join(',') : -1, YP.lists ? YP.lists.map(function (v) { return v.id; }).join(',') : -1, YP.sort, YP.kind].join('|');
    if (root && root.isConnected && YP.drawn === key) return;
    YP.drawn = key;
    var keepX = root ? (root.querySelector('.hs') || {}).scrollLeft || 0 : 0;
    if (root) root.remove();
    root = el('div'); root.id = 'garbi-yp';
    // cabecera
    var yh = el('div', 'yh');
    var av;
    if (photo) { av = el('img', 'yav'); av.src = photo; } else av = el('div', 'yav', (name || '?').slice(0, 1).toUpperCase());
    yh.appendChild(av);
    var nn = el('div'); nn.appendChild(el('div', 'yn cond', name || __garbiT('Tu cuenta'))); nn.appendChild(el('div', 'yhd', handle)); yh.appendChild(nn);
    root.appendChild(yh);
    var yb = el('div', 'yb');
    var b1 = el('div', 'p tap', __garbiT('Ver canal')); b1.addEventListener('click', function () { go(handle ? '/' + handle : '/channel'); });
    var b2 = el('div', 'tap', __garbiT('Cambiar de cuenta')); b2.addEventListener('click', function () { try { B.openLogin(); } catch (e) {} });
    yb.appendChild(b1); yb.appendChild(b2); root.appendChild(yb);
    // historial
    var st = el('div', 'st cond tap'); st.appendChild(el('span', '', __garbiT('Historial'))); st.appendChild(svg('M9.4 18.4l-.7-.7 5.6-5.7-5.6-5.6.7-.7 6.4 6.3z', 22));
    st.addEventListener('click', function () { go('/feed/history'); });
    root.appendChild(st);
    var hsb = el('div', 'hs');
    if (!YP.hist) { for (var s0 = 0; s0 < 3; s0++) { var sk = el('div', 'hc'); var skt = el('div', 'ht'); sk.appendChild(skt); hsb.appendChild(sk); } }
    else if (!YP.hist.length) hsb.appendChild(el('div', 'hb', __garbiT('Aquí aparecerán los vídeos que veas.')));
    else YP.hist.forEach(function (v) {
      var c = el('div', 'hc' + (v.s ? ' s' : ''));
      var ht = el('div', 'ht'); var im = el('img'); im.loading = 'lazy'; im.src = 'https://i.ytimg.com/vi/' + v.id + '/' + (v.s ? 'oar2' : 'mqdefault') + '.jpg';
      im.onerror = function () { if (!/mqdefault/.test(im.src)) im.src = 'https://i.ytimg.com/vi/' + v.id + '/mqdefault.jpg'; };
      ht.appendChild(im); if (v.len) ht.appendChild(el('b', '', v.len)); c.appendChild(ht);
      var hr = el('div', 'hr'); hr.appendChild(el('div', 'hn', v.t));
      if (!v.s) { var hm2 = el('div', 'hm'); hm2.appendChild(svg(DOTS, 20)); hm2.addEventListener('click', function (e) { e.stopPropagation(); window.__garbiMenu(v.t, [
        { t: __garbiT('Guardar en una lista'), ic: P.save, fn: function () { saveSheet(v.id); } },
        { t: __garbiT('Compartir'), ic: P.share, fn: function () { try { B.shareSheet(v.id, v.t, false); } catch (x) {} } }]); }); hr.appendChild(hm2); }
      c.appendChild(hr);
      if (v.by) c.appendChild(el('div', 'hb', v.by));
      c.addEventListener('click', function () { go(v.s ? '/shorts/' + v.id : '/watch?v=' + v.id); });
      hsb.appendChild(c);
    });
    root.appendChild(hsb);
    // biblioteca
    root.appendChild(el('div', 'st cond', __garbiT('Mi biblioteca')));
    var lc = el('div', 'lc');
    var c1 = el('div', 'tap'); c1.appendChild(el('span', '', YP.sort === 'recent' ? __garbiT('Recientes') : 'A-Z')); c1.appendChild(svg(P.down, 18));
    c1.addEventListener('click', function () { YP.sort = YP.sort === 'recent' ? 'az' : 'recent'; buildYou(); });
    var c2 = el('div', 'tap' + (YP.kind === 'lists' ? ' on' : ''), __garbiT('Listas de reproducción')); c2.addEventListener('click', function () { YP.kind = YP.kind === 'lists' ? 'all' : 'lists'; buildYou(); });
    var c3 = el('div', 'tap', __garbiT('Música')); c3.addEventListener('click', function () { location.href = 'https://music.youtube.com/library'; });
    lc.appendChild(c1); lc.appendChild(c2); lc.appendChild(c3); root.appendChild(lc);
    var rows = [];
    if (YP.kind === 'all') {
      rows.push({ t: __garbiT('Vídeos que me gustan'), s: __garbiT('Privado'), u: '/playlist?list=LL', pl: 'LL', badge: P.like });
      rows.push({ t: __garbiT('Ver más tarde'), s: __garbiT('Privado'), u: '/playlist?list=WL', pl: 'WL', badge: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 18.5a8.5 8.5 0 1 1 0-17 8.5 8.5 0 0 1 0 17zM12.7 7h-1.4v5.6l4.5 2.7.7-1.2-3.8-2.3V7z' });
    }
    var pls = (YP.lists || []).slice();
    if (YP.sort === 'az') pls.sort(function (a, b) { return a.title.localeCompare(b.title); });
    pls.forEach(function (p) { rows.push({ t: p.title, s: p.sub || __garbiT('Lista de reproducción'), u: '/playlist?list=' + p.id, pl: p.id, th: p.th, badge: P.list }); });
    if (YP.kind === 'all' && YP.lists) {
      rows.push({ t: __garbiT('Mis vídeos'), s: '', u: (handle ? '/' + handle : '/channel') + '/videos', one: true, center: 'M10 8v8l6-4-6-4zm11-5H3v18h18V3zm-1 17H4V4h16v16z' });
      rows.push({ t: __garbiT('Descargas'), s: __garbiT('Vídeos y música descargados con la app'), fn: function () { try { B.openDownloads(); } catch (e) {} }, one: true, center: 'M17 18v1H6v-1h11zm-.5-6.6-.7-.7-3.8 3.7V4h-1v10.4l-3.8-3.7-.7.7 5 5 5-5z' });
        }
    rows.forEach(function (r) {
      var li = el('div', 'li');
      var lw = el('div', 'lw' + (r.one ? ' one' : ''));
      var th = el('div', 'lth');
      if (r.pl) { var im = el('img'); th.appendChild(im); if (r.th) { im.onload = function () { im.classList.add('ok'); }; im.src = r.th; } else ypThumb(r.pl, im); }
      if (r.center) { var em = el('em'); em.appendChild(svg(r.center, 30)); th.appendChild(em); }
      if (r.badge) { var bd = el('span'); bd.appendChild(svg(r.badge, 16)); th.appendChild(bd); }
      lw.appendChild(th); li.appendChild(lw);
      var n = el('div', 'ln'); n.appendChild(el('div', '', r.t)); if (r.s) n.appendChild(el('div', '', r.s)); li.appendChild(n);
      var mb = el('div', 'lm'); mb.appendChild(svg(DOTS, 22));
      mb.addEventListener('click', function (e) { e.stopPropagation(); ypMenu(r.t, r.u, r.pl && YP.thumbs[r.pl] ? '/watch?v=' + YP.thumbs[r.pl] + '&list=' + r.pl : ''); });
      li.appendChild(mb);
      if (r.fn) mb.style.visibility = 'hidden';
      li.addEventListener('click', function () { if (r.fn) r.fn(); else go(r.u); });
      root.appendChild(li);
    });
    if (!YP.lists) { root.appendChild(el('div', 'sk')); root.appendChild(el('div', 'sk')); }
    // pie
    var ft = el('div', 'ft');
    [[__garbiT('Cómo funciona YouTube'), 'https://www.youtube.com/howyoutubeworks?hl=' + window.__garbiHl], [__garbiT('Política de Privacidad'), 'https://policies.google.com/privacy?hl=' + window.__garbiHl], [__garbiT('Términos del Servicio'), 'https://www.youtube.com/t/terms?hl=' + window.__garbiHl]].forEach(function (l) {
      var s1 = el('span', 'tap', l[0]); s1.addEventListener('click', function () { try { B.openExternal(l[1]); } catch (e) {} }); ft.appendChild(s1); ft.appendChild(document.createTextNode(' '));
    });
    ft.appendChild(el('p', '', __garbiT('YouTube, una empresa de Google')));
    root.appendChild(ft);
    host.insertBefore(root, host.firstChild);
    var nh = root.querySelector('.hs'); if (nh && keepX) nh.scrollLeft = keepX;
  };

  /* ---------- canales: «Suscrito/a ▾» con campana y botón «Comunidad» ---------- */
  var chSt = el('style');
  chSt.textContent = [
    '#garbi-chb{display:flex;gap:8px;padding:12px 16px 4px;font-family:Roboto,Arial,sans-serif}',
    '#garbi-chb div{flex:1;height:36px;border-radius:18px;display:flex;align-items:center;justify-content:center;gap:6px;font-size:14px;font-weight:500;background:rgba(255,255,255,.1);color:#f1f1f1}',
    '#garbi-chb div.w{background:#f1f1f1;color:#0f0f0f}',
    '#garbi-chb div:active{opacity:.7}',
    '#garbi-chb div.s{flex:0 0 44px}',
    /* «Más recientes · Populares · Más antiguos» de la pestaña Vídeos del canal: siempre a la vista */
    '.channel-page-grid-header,.channel-page-grid-header chip-bar-view-model{display:block!important;visibility:visible!important}'
  ].join('\n');
  var chKey = '';
  var buildChannel = function () {
    var m = /^\/(@[^/]+|channel\/[^/]+|c\/[^/]+|user\/[^/]+)/.exec(location.pathname);
    var box = document.getElementById('garbi-chb');
    if (!m) { if (box) box.remove(); return; }
    if (!chSt.isConnected && document.head) document.head.appendChild(chSt);
    var root = document.querySelector('ytm-browse') || document;
    var sb = null, bs = root.querySelectorAll('button, [role="button"]');
    for (var i = 0; i < bs.length && i < 80; i++) {
      if (bs[i].closest('#garbi-chb, ytm-media-item, ytm-video-with-context-renderer')) continue;
      if (isSubTxt(bs[i])) { sb = bs[i]; break; }
    }
    if (!sb) return;
    var subbed = /suscrit|subscribed/i.test(sb.textContent + ' ' + (sb.getAttribute('aria-label') || ''));
    var key = m[1] + '|' + subbed;
    if (box && box.isConnected && chKey === key) return;
    chKey = key;
    if (box) box.remove();
    // contenedor del botón original (el más alto que solo tenga botones)
    var wrap = sb, up = sb.parentElement;
    while (up && up !== root && !up.querySelector('img, h1, a[href*="/watch"]') && up.textContent.trim().length < 60) { wrap = up; up = up.parentElement; }
    box = el('div'); box.id = 'garbi-chb';
    var b1 = el('div', (subbed ? '' : 'w ') + 'garbi-acc');
    if (subbed) { b1.appendChild(svg(P.bell, 20)); b1.appendChild(el('span', '', 'Suscrito/a')); b1.appendChild(svg(P.down, 18)); }
    else b1.appendChild(el('span', '', __garbiT('Suscribirse')));
    var chName = (document.title || '').replace(/\s*-\s*YouTube\s*$/, '').trim();
    b1.addEventListener('click', function () { subMenu(wrap.parentElement || root, chName, function () { chKey = ''; }); });
    var b2 = el('div'); b2.appendChild(svg('M16.67 13.13C18.04 14.06 19 15.32 19 17v3h4v-3c0-2.18-3.57-3.47-6.33-3.87zM15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4c-.47 0-.91.1-1.33.24C14.5 5.27 15 6.58 15 8s-.5 2.73-1.33 3.76c.42.14.86.24 1.33.24zm-6 0c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0-6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2zm0 7c-2.67 0-8 1.34-8 4v3h16v-3c0-2.66-5.33-4-8-4zm6 5H3v-.99C3.2 16.29 6.3 15 9 15s5.8 1.29 6 2v1z', 20));
    b2.appendChild(el('span', '', __garbiT('Comunidad')));
    b2.addEventListener('click', function () { go('/' + m[1] + '/posts'); });
    /* buscar dentro del canal: la página de YouTube ya trae su cuadro «Buscar en el canal» */
    var b3 = el('div', 's'); b3.setAttribute('aria-label', __garbiT('Buscar en el canal'));
    b3.appendChild(svg('M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z', 20));
    b3.addEventListener('click', function () { go('/' + m[1] + '/search'); });
    box.appendChild(b1); box.appendChild(b2); box.appendChild(b3);
    wrap.parentElement.insertBefore(box, wrap);
    wrap.classList.add('garbi-hid');
  };

  /* ---------- Shorts en Inicio: rejilla de 2 × 2 como en la app (en vez de la tira que se desliza) ---------- */
  var sgSt = el('style');
  sgSt.textContent = [
    '.garbi-sgrid{display:grid!important;grid-template-columns:1fr 1fr!important;gap:4px!important;overflow:visible!important;padding:0 4px 4px!important;margin:0!important;transform:none!important;width:auto!important;white-space:normal!important}',
    '.garbi-sgrid>*{width:auto!important;min-width:0!important;max-width:none!important;margin:0!important;padding:0!important;flex:none!important}',
    '.garbi-sgrid>*:nth-child(n+5){display:none!important}',
    'html.garbi-nh ytm-rich-section-renderer ytm-rich-item-renderer,.garbi-sgrid ytm-rich-item-renderer{background:transparent!important;margin:0!important;border-radius:10px!important}',
    '.garbi-sgrid img{border-radius:0!important;width:100%!important;object-fit:cover!important}',
    '.garbi-sgrid>* a[href^="/shorts/"]{border-radius:0!important}'
  ].join('\n');
  var shortsGrid = function () {
    if (!document.documentElement.classList.contains('garbi-nh')) return;
    if (!sgSt.isConnected && document.head) document.head.appendChild(sgSt);
    var links = document.querySelectorAll('ytm-browse a[href^="/shorts/"]');
    var seen = [];
    for (var i = 0; i < links.length; i++) {
      // el contenedor de las fichas: el padre común con varios hijos que llevan a un Short
      var t = links[i], par = null;
      while (t && t.parentElement) {
        var p = t.parentElement, n = 0;
        for (var c = p.firstElementChild; c && n < 2; c = c.nextElementSibling) if (c !== t && c.querySelector && c.querySelector('a[href^="/shorts/"]')) n++;
        if (n >= 1) { par = p; break; }
        t = p;
        if (t.matches && t.matches('ytm-rich-section-renderer, ytm-browse')) break;
      }
      if (!par || seen.indexOf(par) >= 0 || par.classList.contains('garbi-sgrid')) { if (par && seen.indexOf(par) < 0) seen.push(par); continue; }
      if (par.matches('ytm-rich-grid-renderer, .rich-grid-renderer-contents, ytm-section-list-renderer')) continue;   // es la lista de vídeos, no una tira de Shorts
      seen.push(par);
      par.classList.add('garbi-sgrid');
    }
  };

  /* ---------- Shorts: botón «Guardar» en la columna de la derecha, como en la app ---------- */
  var shortsSave = function () {
    /* retirado a petición: el Short se queda con los botones de YouTube (me gusta, comentarios, compartir) en todos los idiomas */
    var old = document.querySelectorAll('.garbi-ssave'); for (var o = 0; o < old.length; o++) old[o].remove();
    return;
    var m = /^\/shorts\/([\w-]{6,})/.exec(location.pathname);
    if (!m) return;
    var likes = document.querySelectorAll('button[aria-label], [role="button"][aria-label]');
    for (var i = 0; i < likes.length; i++) {
      var lb = likes[i];
      var al = lb.getAttribute('aria-label') || '';
      if (!/^(me gusta|like|j.aime|赞|顶|पसंद|gustatzen zai|adierazi (?!ez )[^.]*gustatzen zai|adierazi [^.]*gustatu zai|gustatu izan)/i.test(al) || /no me gusta|dislike|je n.aime pas|不喜欢|踩|नापसंद|ez zai\w* [^.]{0,40}gustatzen|ez zait gustatzen/i.test(al)) continue;
      var r0 = lb.getBoundingClientRect();
      if (r0.width === 0 || r0.left < innerWidth * 0.6) continue;   // solo el de la columna visible
      // la columna: el antepasado con varios botones uno debajo de otro
      var isShareB = function (x) { return /^(compartir|share|partager|partekatu|分享|शेयर)/i.test(x.getAttribute('aria-label') || ''); };
      // la columna: la barra de acciones del Short; si no, el antepasado más cercano que contiene también «Compartir»
      var col = lb.closest('reel-action-bar-view-model'), share = null, c, bb, k;
      if (!col) {
        for (var up = lb.parentElement; up && up !== document.body && !col; up = up.parentElement) {
          bb = up.querySelectorAll('button[aria-label]');
          for (k = 0; k < bb.length; k++) if (isShareB(bb[k])) { col = up; break; }
        }
      }
      if (!col) return;                                   // sin columna segura no se pinta (mejor nada que fuera de sitio)
      if (col.querySelector('.garbi-ssave')) return;
      // dónde va: antes del botón de compartir (si se encuentra), si no al final
      for (c = col.firstElementChild; c && !share; c = c.nextElementSibling) {
        bb = c.matches('button[aria-label]') ? [c] : c.querySelectorAll('button[aria-label]');
        for (k = 0; k < bb.length; k++) if (isShareB(bb[k])) { share = c; break; }
      }
      var w = el('div', 'garbi-ssave garbi-acc');
      w.style.cssText = 'display:flex;flex-direction:column;align-items:center;gap:4px;margin:0 0 16px;color:#fff;font:500 12px Roboto,Arial,sans-serif;text-shadow:0 1px 2px rgba(0,0,0,.6);cursor:pointer';
      var ib = el('div');
      ib.style.cssText = 'width:48px;height:48px;border-radius:50%;background:rgba(0,0,0,.25);display:flex;align-items:center;justify-content:center;filter:drop-shadow(0 1px 2px rgba(0,0,0,.5))';
      ib.appendChild(svg(P.save, 28));
      w.appendChild(ib);
      w.appendChild(el('span', '', __garbiT('Guardar')));
      var vid = m[1];
      w.addEventListener('click', function (e) { e.stopPropagation(); e.preventDefault(); var mm = /^\/shorts\/([\w-]{6,})/.exec(location.pathname); saveSheet(mm ? mm[1] : vid); }, true);
      ['touchstart', 'pointerdown', 'mousedown'].forEach(function (ev) { w.addEventListener(ev, function (e) { e.stopPropagation(); }, ev === 'touchstart' ? { passive: true } : false); });
      if (share) col.insertBefore(w, share); else col.appendChild(w);
      return;
    }
  };

  /* ---------- listas (Vídeos que me gustan, Ver más tarde…): filtros Todo · Vídeos · Shorts ---------- */
  var plKind = 'all';
  var plChips = function () {
    var box = document.getElementById('garbi-plc');
    if (location.pathname !== '/playlist') { if (box) box.remove(); plKind = 'all'; return; }
    var ITEMS = 'ytm-playlist-video-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-shorts-lockup-view-model';
    var first = document.querySelector(ITEMS);
    if (!first) return;
    if (!box || !box.isConnected) {
      box = el('div'); box.id = 'garbi-plc';
      box.style.cssText = window.__garbiLC('display:flex;gap:8px;padding:10px 12px 6px;background:#0f0f0f;font:500 14px Roboto,Arial,sans-serif');
      [['all', __garbiT('Todo')], ['videos', __garbiT('Vídeos')], ['shorts', 'Shorts']].forEach(function (k) {
        var c = el('div', '', k[1]);
        c.dataset.k = k[0];
        c.addEventListener('click', function () { plKind = k[0]; paint(); });
        box.appendChild(c);
      });
      var host = first.parentElement;
      while (host.parentElement && host.parentElement.querySelectorAll(ITEMS).length === host.querySelectorAll(ITEMS).length && !host.parentElement.matches('ytm-browse, ytm-app, body')) host = host.parentElement;
      host.parentElement.insertBefore(box, host);
    }
    var paint = function () {
      Array.prototype.forEach.call(box.children, function (c) {
        var on = c.dataset.k === plKind;
        c.style.cssText = window.__garbiLC('padding:7px 12px;border-radius:8px;' + (on ? 'background:#f1f1f1;color:#0f0f0f' : 'background:rgba(255,255,255,.1);color:#f1f1f1'));
      });
      var its = document.querySelectorAll(ITEMS);
      for (var i = 0; i < its.length; i++) {
        var it = its[i];
        if (it.parentElement && it.parentElement.closest(ITEMS)) continue;
        var isS = /shorts/i.test(it.tagName) || !!it.querySelector('a[href^="/shorts/"]');
        // en las listas los Shorts suelen ir como vídeos verticales de menos de 3 minutos con la etiqueta «SHORTS»
        if (!isS) { var t = it.textContent || ''; isS = /\bshorts?\b/i.test(t) && /#shorts|\bshorts\b/i.test(t); }
        var ok = plKind === 'all' || (plKind === 'shorts' ? isS : !isS);
        it.classList.toggle('garbi-hid', !ok);
      }
    };
    paint();
  };

  /* ---------- cabecera de las listas: portada difuminada, título, «Reproducir todo» ---------- */
  var plhSt = el('style');
  plhSt.textContent = [
    '#garbi-plh{position:relative;overflow:hidden;font-family:Roboto,Arial,sans-serif;color:#fff;padding:20px 16px 16px}',
    '#garbi-plh .pb{position:absolute;inset:-40px;background-size:cover;background-position:center;filter:blur(28px) saturate(1.3);opacity:.55;transform:scale(1.2)}',
    '#garbi-plh .pg{position:absolute;inset:0;background:linear-gradient(180deg,rgba(15,15,15,.1),#0f0f0f 92%)}',
    '#garbi-plh .pc{position:relative}',
    '#garbi-plh .pi{width:100%;max-width:420px;aspect-ratio:16/9;border-radius:14px;background:#272727 center/cover;margin:0 auto 16px;box-shadow:0 8px 30px rgba(0,0,0,.5)}',
    '#garbi-plh .pt{font-size:26px;line-height:32px;font-weight:700;font-family:"Roboto Condensed","sans-serif-condensed",Roboto,sans-serif}',
    '#garbi-plh .po{font-size:14px;font-weight:500;margin-top:8px;display:flex;align-items:center;gap:8px}',
    '#garbi-plh .pm{font-size:12px;color:rgba(255,255,255,.75);margin-top:6px}',
    '#garbi-plh .pr{display:flex;align-items:center;gap:10px;margin-top:14px}',
    '#garbi-plh .pp{flex:1;height:40px;border-radius:20px;background:#fff;color:#0f0f0f;display:flex;align-items:center;justify-content:center;gap:6px;font-size:15px;font-weight:500}',
    '#garbi-plh .pk{width:40px;height:40px;border-radius:50%;background:rgba(255,255,255,.15);display:flex;align-items:center;justify-content:center}',
    '#garbi-plh .pp:active,#garbi-plh .pk:active{opacity:.7}'
  ].join('\n');
  var plhKey = '';
  var plHeader = function () {
    var box = document.getElementById('garbi-plh');
    if (location.pathname !== '/playlist') { if (box) box.remove(); plhKey = ''; return; }
    var list = (new URLSearchParams(location.search)).get('list') || '';
    var ITEMS = 'ytm-playlist-video-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-shorts-lockup-view-model';
    var first = document.querySelector(ITEMS);
    var t = cleanTitle();
    if (!first || !t || !list) return;
    var fa = first.querySelector('a[href*="/watch?v="], a[href^="/shorts/"]');
    var fv = fa ? (vidOf(fa.getAttribute('href')) || ((/\/shorts\/([\w-]+)/.exec(fa.getAttribute('href')) || [])[1] || '')) : '';
    var key = list + '|' + t + '|' + fv;
    if (box && box.isConnected && plhKey === key) return;
    // cabecera de YouTube: lo que tiene el título encima del primer vídeo
    // (El mismo título está también en la barra de arriba de YouTube, que la app tiene escondida: si se cogía ese, la
    //  cabecera propia salía arriba del todo y la de YouTube se quedaba debajo, repetida. Vale el que está en la
    //  cabecera de verdad: la que se ve, es alta y habla de «N vídeos» o lleva la imagen de la lista.)
    var hd = null, fallback = null, cs = document.querySelectorAll('h1, h2, [class*="title"], [class*="Title"]');
    for (var i = 0; i < cs.length; i++) {
      if (cs[i].closest('#garbi-plh, ytm-mobile-topbar-renderer, [class*="topbar"], [class*="Topbar"], header, ' + ITEMS)) continue;
      if ((cs[i].textContent || '').trim() !== t) continue;
      var h0 = cs[i];
      while (h0.parentElement && !h0.parentElement.contains(first) && !h0.parentElement.matches('ytm-browse, ytm-app, body')) h0 = h0.parentElement;
      if (h0.contains(first)) continue;
      var r0 = h0.getBoundingClientRect();
      if (r0.height < 8 || getComputedStyle(h0).display === 'none') continue;          /* escondida: no es esta */
      if (r0.height > 110 && (/\d[\d.,]*\s*(vídeos?|videos?)/i.test(h0.textContent || '') || h0.querySelector('img'))) { hd = h0; break; }
      if (!fallback) fallback = h0;
    }
    if (!hd) hd = fallback;
    if (!hd) return;
    // datos de la cabecera de YouTube: dueño y «Lista de reproducción · Privado · N vídeos…»
    var htxt = (hd.textContent || '').replace(t, ' ').replace(/\s+/g, ' ').trim();
    var owner = '', meta = '';
    var ownA = hd.querySelector('a[href^="/@"], a[href^="/channel/"]');
    if (ownA) owner = (ownA.textContent || '').trim();
    var mm = /(\d[\d.,]*\s*(vídeos?|videos?|vidéos?|bideo|个视频|वीडियो))/i.exec(htxt);
    var priv = /privad|privé|私享|निजी|pribatu/i.test(htxt) ? __garbiT('Privado') : /oculta/i.test(htxt) ? __garbiT('Oculta') : /públic/i.test(htxt) ? __garbiT('Pública') : '';
    meta = [__garbiT('Lista de reproducción'), priv, mm ? mm[1] : ''].filter(Boolean).join(' · ');
    plhKey = key;
    if (box) box.remove();
    if (!plhSt.isConnected && document.head) document.head.appendChild(plhSt);
    box = el('div'); box.id = 'garbi-plh';
    var th = fv ? 'https://i.ytimg.com/vi/' + fv + '/hqdefault.jpg' : '';
    var pb = el('div', 'pb'); if (th) pb.style.backgroundImage = 'url("' + th + '")'; box.appendChild(pb);
    box.appendChild(el('div', 'pg'));
    var pc = el('div', 'pc');
    var pi = el('div', 'pi'); if (th) pi.style.backgroundImage = 'url("' + th + '")'; pc.appendChild(pi);
    pc.appendChild(el('div', 'pt', t));
    if (owner) { var po = el('div', 'po'); po.appendChild(el('span', '', 'de ' + owner)); pc.appendChild(po); }
    pc.appendChild(el('div', 'pm', meta));
    var pr = el('div', 'pr');
    var pp = el('div', 'pp'); pp.appendChild(svg('M8 5v14l11-7z', 22)); pp.appendChild(el('span', '', __garbiT('Reproducir todo')));
    pp.addEventListener('click', function () { if (fv) go('/watch?v=' + fv + '&list=' + list); });
    pr.appendChild(pp);
    var mk = function (d, fn) { var k = el('div', 'pk'); k.appendChild(svg(d, 22)); k.addEventListener('click', fn); pr.appendChild(k); };
    // aleatorio: empieza por un vídeo cualquiera de la lista
    mk('M10.59 9.17 5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z', function () {
      var all = document.querySelectorAll(ITEMS), pick = all[Math.floor(Math.random() * all.length)];
      var pa = pick && pick.querySelector('a[href*="/watch?v="]'); var pv = pa ? vidOf(pa.getAttribute('href')) : fv;
      if (pv) go('/watch?v=' + pv + '&list=' + list);
    });
    mk(P.share, function () { try { B.shareLink('https://www.youtube.com/playlist?list=' + list, t); } catch (e) {} });
    pc.appendChild(pr);
    box.appendChild(pc);
    hd.parentElement.insertBefore(box, hd);
    hd.classList.add('garbi-hid');
    // «Shorts guardados» y listas solo de Shorts: rejilla de 3 columnas
    var its = document.querySelectorAll(ITEMS), ns = 0;
    for (var j = 0; j < its.length; j++) if (its[j].querySelector('a[href^="/shorts/"]') || /shorts/i.test(its[j].tagName)) ns++;
    if (its.length >= 3 && ns / its.length > 0.8) {
      /* Solo si ese padre contiene de verdad las fichas. Si cada ficha va en su propio envoltorio, el «padre» de la
         primera es solo su envoltorio: partirlo en 3 columnas dejaba esa primera ficha a un tercio de su hueco
         (estrecha, con la letra cortada) y las demás bien. En ese caso no se toca: ya las coloca la rejilla de Shorts. */
      var par = first.parentElement, inPar = 0;
      for (var q = 0; q < par.children.length; q++) if (par.children[q].matches(ITEMS) || par.children[q].querySelector(ITEMS)) inPar++;
      if (inPar >= 3) {
        par.style.cssText += ';display:grid!important;grid-template-columns:repeat(3,1fr)!important;gap:2px!important';
        Array.prototype.forEach.call(par.children, function (c) { c.style.minWidth = '0'; c.style.margin = '0'; });
      }
    }
  };

  /* ---------- tu propio canal: «Estadísticas» y «Editar canal» ---------- */
  var ownChannel = function () {
    var m = /^\/(@[^/]+)/.exec(location.pathname);
    var box = document.getElementById('garbi-own');
    if (!m) { if (box) box.remove(); return; }
    loadAcct();
    if (!acct || !acct.handle || decodeURIComponent(m[1]).toLowerCase() !== acct.handle.toLowerCase()) { if (box) box.remove(); return; }
    if (box && box.isConnected) return;
    if (!chSt.isConnected && document.head) document.head.appendChild(chSt);
    // va donde iría «Suscribirse»: bajo la descripción del canal (antes de las pestañas)
    var tabs = document.querySelector('ytm-browse [role="tablist"], ytm-browse .scbrr-tabs, ytm-browse ytm-tab-renderer, ytm-browse [class*="tab-bar"]');
    var root = document.querySelector('ytm-browse');
    if (!root) return;
    box = el('div'); box.id = 'garbi-own';
    box.style.cssText = 'display:flex;gap:8px;padding:12px 16px 4px;font-family:Roboto,Arial,sans-serif';
    var mk = function (d, label, fn) {
      var b = el('div'); b.style.cssText = window.__garbiLC('flex:1;height:36px;border-radius:18px;display:flex;align-items:center;justify-content:center;gap:6px;font-size:14px;font-weight:500;background:rgba(255,255,255,.1);color:#f1f1f1');
      b.appendChild(svg(d, 20)); b.appendChild(el('span', '', label)); b.addEventListener('click', fn); box.appendChild(b);
    };
    mk('M9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4zm2 2H5V5h14v14zm0-16H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2z', __garbiT('Estadísticas'), function () { try { B.openExternal('https://studio.youtube.com/channel/analytics'); } catch (e) {} });
    mk('M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34a.996.996 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z', __garbiT('Editar canal'), function () { try { B.openExternal('https://studio.youtube.com/channel/editing/profile'); } catch (e) {} });
    if (tabs) { var tb = tabs; while (tb.parentElement && tb.parentElement !== root && tb.parentElement.children.length < 2) tb = tb.parentElement; tb.parentElement.insertBefore(box, tb); }
    else root.insertBefore(box, root.firstChild);
  };

  /* ---------- «Seguir viendo»: fila en Inicio con los vídeos que dejaste a medias (la app guarda por dónde ibas) ---------- */
  var rsSt = el('style');
  /* diseño «barra fina»: una sola línea por vídeo, como un mini reproductor (miniatura, título, lo que queda, botón rojo);
     si hay varios vídeos a medias se pasa de uno a otro deslizando de lado */
  rsSt.textContent = [
    '#garbi-rs{font-family:Roboto,Arial,sans-serif;color:#f1f1f1;padding:6px 0 8px;width:100%;flex:0 0 100%;grid-column:1/-1;box-sizing:border-box}',
    '#garbi-rs .rr{display:flex;gap:8px;overflow-x:auto;padding:0 12px;scroll-snap-type:x mandatory;scroll-padding:0 12px;scrollbar-width:none;-webkit-overflow-scrolling:touch}',
    '#garbi-rs .rr::-webkit-scrollbar{display:none}',
    '#garbi-rs .rc{position:relative;flex:0 0 100%;min-width:0;height:60px;display:flex;align-items:center;gap:10px;padding-right:6px;box-sizing:border-box;background:#212121;border-radius:12px;overflow:hidden;scroll-snap-align:start;-webkit-tap-highlight-color:transparent}',
    '#garbi-rs .rr.many .rc{flex-basis:calc(100% - 22px)}',
    '#garbi-rs .rt{flex:0 0 92px;width:92px;height:60px;background:#272727}',
    '#garbi-rs .rt img{width:100%;height:100%;object-fit:cover;display:block}',
    '#garbi-rs .rm{flex:1 1 auto;min-width:0}',
    '#garbi-rs .rn{font-size:13.5px;font-weight:500;line-height:1.25;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-rs .ra{font-size:12px;color:#aaa;margin-top:3px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
    '#garbi-rs .rp{flex:0 0 36px;width:36px;height:36px;border-radius:18px;background:#f00;display:flex;align-items:center;justify-content:center}',
    /* (el degradado vacío es para que el tema claro no toque este blanco: va sobre rojo) */
    '#garbi-rs .rp:before{content:"";display:block;margin-left:3px;background:linear-gradient(transparent,transparent);border-left:11px solid #fff;border-top:7px solid transparent;border-bottom:7px solid transparent}',
    '#garbi-rs .rx{flex:0 0 32px;width:32px;height:44px;color:#aaa;display:flex;align-items:center;justify-content:center;font-size:20px;line-height:1}',
    '#garbi-rs .rb{position:absolute;left:0;right:0;bottom:0;height:3px;background:rgba(255,255,255,.18)}',
    '#garbi-rs .rb i{display:block;height:100%;background:#f00}'
  ].join('\n');
  var rsKey = '', rsAt = 0;
  var rsFmt = function (s) { s = Math.max(0, Math.round(s)); var h = Math.floor(s / 3600), m = Math.floor(s % 3600 / 60), x = s % 60; return (h ? h + ':' + (m < 10 ? '0' : '') : '') + m + ':' + (x < 10 ? '0' : '') + x; };
  /* que la barra no quede metida debajo de la fila de pestañas (Inicio, Suscripciones…): si se pisan, se baja lo justo */
  var rsFit = function (box) {
    if (!box || !box.isConnected || (window.scrollY || 0) > 2) return;
    var cb = document.querySelector('ytm-feed-filter-chip-bar-renderer') || document.getElementById('garbi-chipspace');
    if (!cb) return;
    var cur = parseFloat(box.style.marginTop) || 0, over = cb.getBoundingClientRect().bottom - (box.getBoundingClientRect().top - cur);
    var want = over > 0 && over < 200 ? Math.ceil(over) + 2 : 0;
    if (Math.abs(want - cur) > 1) box.style.marginTop = want + 'px';
  };
  var resumeRow = function () {
    var box = document.getElementById('garbi-rs');
    var home = location.pathname === '/' && B.resumeList;
    if (!home) { if (box) box.remove(); rsKey = ''; return; }
    rsFit(box);
    var now = Date.now();
    if (box && box.isConnected && now - rsAt < 4000) return;
    rsAt = now;
    var raw = ''; try { raw = B.resumeList() || '[]'; } catch (e) { raw = '[]'; }
    var host = document.querySelector('ytm-browse ytm-rich-grid-renderer') || document.querySelector('ytm-browse');
    if (!host) return;
    if (box && box.isConnected && raw === rsKey) return;
    rsKey = raw;
    var list = []; try { list = JSON.parse(raw); } catch (e) {}
    if (box) box.remove();
    if (!list.length) return;
    if (!rsSt.isConnected && document.head) document.head.appendChild(rsSt);
    box = el('div'); box.id = 'garbi-rs';
    var rr = el('div', 'rr' + (list.length > 1 ? ' many' : ''));
    list.forEach(function (v) {
      var c = el('div', 'rc'), t = el('div', 'rt');
      var im = el('img'); im.loading = 'lazy'; im.src = 'https://i.ytimg.com/vi/' + v.id + '/mqdefault.jpg'; t.appendChild(im);
      c.appendChild(t);
      var m = el('div', 'rm');
      m.appendChild(el('div', 'rn', v.title || 'Vídeo'));
      m.appendChild(el('div', 'ra', 'Seguir viendo · quedan ' + rsFmt(v.d - v.t)));
      c.appendChild(m);
      c.appendChild(el('div', 'rp'));
      var x = el('div', 'rx', '×'); x.setAttribute('aria-label', __garbiT('Quitar de Seguir viendo'));
      x.addEventListener('click', function (e) { e.stopPropagation(); e.preventDefault(); try { B.resumeRemove(v.id); } catch (e2) {} c.remove(); rsKey = ''; rsAt = 0; if (!rr.children.length) box.remove(); else if (rr.children.length < 2) rr.classList.remove('many'); });
      c.appendChild(x);
      var bar = el('div', 'rb'), fill = el('i'); fill.style.width = Math.max(3, Math.min(100, v.t / v.d * 100)) + '%'; bar.appendChild(fill); c.appendChild(bar);
      c.addEventListener('click', function () { try { B.openWatch('/watch?v=' + v.id); } catch (e) {} });
      rr.appendChild(c);
    });
    box.appendChild(rr);
    /* delante del primer vídeo de Inicio (así va debajo de la fila de pestañas, no detrás) */
    var first = host.querySelector('ytm-rich-item-renderer, ytm-rich-section-renderer, ytm-item-section-renderer');
    if (first && first.parentNode) first.parentNode.insertBefore(box, first); else host.insertBefore(box, host.firstChild);
    rsFit(box);
  };

  /* ---------- mantener pulsado un vídeo de una lista: la app enseña un resumen de 10 segundos de todo el vídeo ---------- */
  (function () {
    var tm = 0, sx = 0, sy = 0, fired = 0;
    var CARD = 'ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-playlist-video-renderer, ytm-video-card-renderer, .rc';
    var cancel = function () { if (tm) { clearTimeout(tm); tm = 0; } };
    document.addEventListener('touchstart', function (e) {
      cancel();
      if (!B.videoSummary || e.touches.length !== 1) return;
      var t = e.target; if (!t || !t.closest) return;
      if (t.closest('#garbi-wi, #garbi-np, #garbi-sh, button, [role="button"], .rx, input, textarea')) return;
      var card = t.closest(CARD); if (!card) return;
      var a = card.querySelector('a[href*="/watch?v="]') || (t.closest('a[href*="/watch?v="]'));
      var id = '';
      if (a) { var m = /[?&]v=([A-Za-z0-9_-]{11})/.exec(a.getAttribute('href') || ''); if (m) id = m[1]; }
      if (!id && card.classList.contains('rc')) { var im = card.querySelector('img'); var m2 = im && /\/vi\/([A-Za-z0-9_-]{11})\//.exec(im.src); if (m2) id = m2[1]; }
      if (!id) return;
      var h = card.querySelector('h3, h4, .media-item-headline, [class*="headline"], [class*="video-title"], .rn');
      var title = h ? (h.textContent || '').trim() : '';
      sx = e.touches[0].clientX; sy = e.touches[0].clientY;
      tm = setTimeout(function () {
        tm = 0;
        var ok = false; try { ok = B.videoSummary(id, title); } catch (x) {}
        if (ok) fired = Date.now();
      }, 520);
    }, { capture: true, passive: true });
    document.addEventListener('touchmove', function (e) { if (tm && e.touches[0] && (Math.abs(e.touches[0].clientX - sx) > 10 || Math.abs(e.touches[0].clientY - sy) > 10)) cancel(); }, { capture: true, passive: true });
    document.addEventListener('touchend', cancel, { capture: true, passive: true });
    document.addEventListener('touchcancel', cancel, { capture: true, passive: true });
    window.addEventListener('scroll', cancel, { capture: true, passive: true });
    /* el toque que acaba el gesto no abre el vídeo */
    var eat = function (e) { if (Date.now() - fired < 900) { e.preventDefault(); e.stopPropagation(); e.stopImmediatePropagation(); } };
    document.addEventListener('click', eat, true);
    document.addEventListener('contextmenu', eat, true);
  })();

  var tick = function () {
    putSt();
    try { resumeRow(); } catch (e) {}
    try { buildWatch(); } catch (e) {}
    try { addCommentsInfo(); } catch (e) {}
    try { addFeedActions(); } catch (e) {}
    try { buildYou(); } catch (e) {}
    try { buildChannel(); } catch (e) {}
    try { shortsGrid(); } catch (e) {}
    try { shortsSave(); } catch (e) {}
    try { plChips(); } catch (e) {}
    try { plHeader(); } catch (e) {}
    try { ownChannel(); } catch (e) {}
  };
  /* Tarjetas de relleno de YouTube (los bloques grises que pinta mientras carga: al abrir una página, al pedir más
     vídeos al final de una lista…). Se reconocen por su nombre («ghost» / «skeleton» en la etiqueta o en la clase) y por
     estar vacías. En su lugar queda una ruedecilla de carga centrada, la misma de toda la app, en una franja baja.
     Cada sitio donde aparece una se apunta (Ajustes → «Copiar dónde se han quitado tarjetas de relleno»). */
  (function () {
    var st = null, seen = {}, n = 0;
    var css = '@keyframes garbi-gspin{to{transform:rotate(360deg)}}' +
      '.garbi-gh{position:relative!important;display:block!important;min-height:76px!important;max-height:76px!important;height:76px!important;overflow:hidden!important;background:none!important;border:0!important;box-shadow:none!important;margin:0!important;padding:0!important;animation:none!important}' +
      '.garbi-gh>*{visibility:hidden!important;animation:none!important}' +
      '.garbi-gh::before{content:none!important}' +
      '.garbi-gh::after{content:""!important;position:absolute!important;left:50%!important;top:50%!important;width:26px!important;height:26px!important;margin:-13px 0 0 -13px!important;box-sizing:border-box!important;border-radius:50%!important;border:2.5px solid rgba(255,255,255,.16)!important;border-top-color:#f1f1f1!important;background:none!important;animation:garbi-gspin .8s linear infinite!important;visibility:visible!important}' +
      '.garbi-gh~.garbi-gh{display:none!important}';        /* varias seguidas: una sola ruedecilla */
    var isGhost = function (e) {
      var tg = e.tagName || '', cl = typeof e.className === 'string' ? e.className : '';
      return /GHOST|SKELETON/.test(tg) || /(^|[\s_-])ghost|Ghost/.test(cl) || /ghost/i.test(e.id || '');
    };
    var mark = function (e) {
      if (e.classList.contains('garbi-gh') || e.closest('#garbi-yp, #garbi-wi, .garbi-gh, [id^="garbi-"]')) return;
      if ((e.textContent || '').trim().length > 0) return;                    /* con texto: no es relleno */
      var im = e.querySelector('img'); if (im && im.complete && im.naturalWidth > 40) return;
      var r = e.getBoundingClientRect(); if (r.width < 40 || r.height < 24) return;
      /* la más exterior que siga siendo relleno */
      var top = e;
      for (var p = e.parentElement, k = 0; p && k < 4; p = p.parentElement, k++) { if (isGhost(p) && !(p.textContent || '').trim()) top = p; else break; }
      if (top.classList.contains('garbi-gh')) return;
      if (!st) { st = document.createElement('style'); st.id = 'garbi-ghs'; st.textContent = window.__garbiLC(css); (document.head || document.documentElement).appendChild(st); }
      top.classList.add('garbi-gh');
      var key = location.pathname.replace(/[\w-]{11,}/g, '…') + ' · ' + top.tagName.toLowerCase() + (typeof top.className === 'string' && top.className ? '.' + top.className.replace(/\s*garbi-gh\s*/, ' ').trim().split(/\s+/).slice(0, 2).join('.') : '')
        + ' (dentro de ' + (top.parentElement ? top.parentElement.tagName.toLowerCase() : '?') + ')';
      if (!seen[key]) { seen[key] = 1; try { B.ghostSeen(key); } catch (x) {} }
    };
    var scan = function () {
      try {
        var q = document.querySelectorAll('[class*="ghost"], [class*="Ghost"], [id*="ghost"]');
        for (var i = 0; i < q.length && i < 80; i++) if (isGhost(q[i])) mark(q[i]);
        if (++n % 3 === 0) {             /* las que solo se distinguen por su etiqueta (ytm-ghost-…) */
          var all = document.getElementsByTagName('*');
          if (all.length < 9000) for (var j = 0; j < all.length; j++) { var tg = all[j].tagName; if (tg.indexOf('-') > 0 && /GHOST|SKELETON/.test(tg)) mark(all[j]); }
        }
      } catch (x) {}
    };
    setInterval(scan, 350);
    scan();
  })();
  /* página del vídeo: en las tarjetas de la lista de abajo, «… visualizaciones» pasa a «… visualizaciones • hace 2 días» */
  if (window.__garbiRole === 'watch') setInterval(function () {
    try {
      var D = window.__garbiAgoData; if (!D || location.pathname.indexOf('/watch') !== 0) return;
      var cards = document.querySelectorAll('ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, yt-lockup-view-model');
      for (var i = 0; i < cards.length && i < 60; i++) {
        var c = cards[i]; if (c.dataset.gago) continue;
        var a = c.querySelector('a[href*="/watch?v="]'); if (!a) continue;
        var id = vidOf(a.getAttribute('href')), ago = id && D.map[id];
        if (!ago) {
          if (id && window.__garbiAgoWant) { var cr = c.getBoundingClientRect(); if (cr.bottom > -100 && cr.top < innerHeight + 300) window.__garbiAgoWant(id); }
          continue;
        }
        c.dataset.gago = '1';
        if (/hace\s+\d+\s+\w|\d+\s+\w+\s+ago/i.test(c.textContent || '')) continue;        /* ya lo dice */
        var leaf = null, els = c.querySelectorAll('span, div');
        for (var k = 0; k < els.length; k++) {
          var tx = (els[k].textContent || '').trim();
          if (/visualizaci|vistas|views|espectador|watching/i.test(tx) && tx.length < 60 && (!leaf || tx.length <= (leaf.textContent || '').trim().length)) leaf = els[k];
        }
        if (!leaf) continue;
        var sp = document.createElement('span'); sp.className = 'garbi-ago'; sp.textContent = ' • ' + ago;
        sp.style.cssText = 'white-space:nowrap';
        leaf.appendChild(sp);
      }
    } catch (e) {}
  }, 800);
  setInterval(tick, 700);
  tick();
  /* cambio de página: se reacciona al momento y se avisa a la app cuando la nueva ya tiene contenido (para el fundido) */
  var lastPath = location.pathname + location.search, pendingSince = Date.now();
  setInterval(function () {
    var cur = location.pathname + location.search;
    if (cur !== lastPath) { lastPath = cur; pendingSince = Date.now(); tick(); }
    /* una lista recién abierta: su contenido no se ve hasta que está la cabecera propia (como mucho 2,6 s) y entonces aparece todo a la vez */
    var plw = location.pathname === '/playlist' && !!pendingSince && Date.now() - pendingSince < 2600 && !document.getElementById('garbi-plh');
    if (plw !== document.documentElement.classList.contains('garbi-plw')) {
      if (plw && !document.getElementById('garbi-plw-st')) { var pst = document.createElement('style'); pst.id = 'garbi-plw-st'; pst.textContent = 'html.garbi-plw ytm-browse{opacity:0!important}ytm-browse{transition:opacity .18s ease-out}'; (document.head || document.documentElement).appendChild(pst); }
      document.documentElement.classList.toggle('garbi-plw', plw);
    }
    if (!pendingSince) return;
    var el0 = Date.now() - pendingSince, ready = false;
    if (/^\/feed\/(you|library)/.test(location.pathname) && (IT.sap() || el0 < 1500)) {
      ready = !!document.getElementById('garbi-yp') && ((YP.hist && YP.lists) || el0 > 1400);
    } else if (location.pathname === '/playlist' && el0 < 2600) {
      /* una lista: no se enseña hasta que está puesta la cabecera propia (si no, se veía primero la de YouTube y
         medio segundo después cambiaba de golpe; con un Short el primero se notaba más). Se intenta montar ya. */
      if (!document.getElementById('garbi-plh')) { try { plHeader(); plChips(); shortsGrid(); } catch (e) {} }
      ready = !!document.getElementById('garbi-plh') && el0 > 120;
    } else if (!document.getElementById('garbi-yp')) {
      /* portada sin sesión: no tiene imágenes; está lista cuando ya se ve el cuadro de buscar */
      var sb = document.querySelector('ytm-search-bar-entry-point-view-model, [class*="search-bar-entry-point"]');
      if (sb && sb.getBoundingClientRect().height > 20 && el0 > 250) ready = true;
      /* Lista cuando ya hay a la vista una miniatura de un vídeo de verdad. No valen las imágenes sueltas (la barra de
         «Seguir viendo», restos de la página anterior) ni las tarjetas grises de relleno que YouTube pinta mientras
         carga: enseñar eso era la «pantalla de carga fea». Pasado un rato sin tarjetas, vale cualquier imagen. */
      var ITEMS = 'ytm-rich-item-renderer, ytm-rich-section-renderer, ytm-reel-shelf-renderer, ytm-shorts-lockup-view-model, yt-lockup-view-model, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-item-section-renderer, ytm-backstage-post-renderer, ytm-playlist-video-renderer, ytm-channel-renderer, ytm-grid-video-renderer';
      var ghost = false;
      if (!ready && el0 < 3500) {
        var gh = document.querySelectorAll('[class*="ghost"], [class*="Ghost"], [id*="ghost"], [class*="skeleton"], [class*="Skeleton"]');
        for (var g = 0; g < gh.length && g < 40 && !ghost; g++) {
          if (gh[g].closest('#garbi-yp, #garbi-wi')) continue;
          var gr = gh[g].getBoundingClientRect();
          if (gr.width > 60 && gr.height > 40 && gr.top < innerHeight && gr.bottom > 0 && getComputedStyle(gh[g]).visibility !== 'hidden') ghost = true;
        }
      }
      var ims = document.querySelectorAll('ytm-browse img, ytm-rich-grid-renderer img');
      for (var i = 0; i < ims.length && i < 40 && !ready && !ghost && el0 > 150; i++) {
        if (el0 < 1800 && !ims[i].closest(ITEMS)) continue;
        var r = ims[i].getBoundingClientRect();
        if (ims[i].complete && ims[i].naturalWidth > 40 && r.width > 60 && r.top < innerHeight && r.bottom > 0) ready = true;
      }
    }
    if (ready || el0 > 4000) { pendingSince = 0; try { B.pageReady(); } catch (e) {} }
  }, 90);
})();

/* «Reproducción en feeds» desactivada (o solo con Wi-Fi): los vídeos de Inicio no empiezan solos */
(function () {
  if (window.__garbiFeedPlay) return;
  window.__garbiFeedPlay = 1;
  var B = window.GarbiBridge;
  if (!B || !B.feedPlay || !/(^|\.)youtube\.com$/.test(location.hostname)) return;
  var st = document.createElement('style');
  st.textContent = 'html.garbi-nofp ytm-rich-item-renderer video,html.garbi-nofp .inline-player-container,html.garbi-nofp ytm-inline-playback-renderer,html.garbi-nofp .video-inline-player{opacity:0!important;pointer-events:none!important}';
  var on = true, last = 0;
  setInterval(function () {
    if (location.pathname === '/watch' || /^\/(shorts|embed)/.test(location.pathname)) return;
    var now = Date.now();
    if (now - last > 5000) { last = now; try { on = B.feedPlay(); } catch (e) { on = true; } }
    if (!st.isConnected && document.head) document.head.appendChild(st);
    document.documentElement.classList.toggle('garbi-nofp', !on);
    if (on) return;
    var vs = document.querySelectorAll('video');
    for (var i = 0; i < vs.length; i++) { try { if (!vs[i].paused) { vs[i].pause(); vs[i].muted = true; } } catch (e) {} }
  }, 600);
})();

/* Historial: buscador y filtros (Todo · Vídeos · Shorts · Pódcasts · Música), como en la app oficial */
(function () {
  if (window.__garbiHist) return;
  window.__garbiHist = 1;
  if (!/(^|\.)youtube\.com$/.test(location.hostname) || /^music\./.test(location.hostname)) return;
  var NS = 'http://www.w3.org/2000/svg';
  var st = document.createElement('style');
  st.textContent = '#garbi-hb{padding:8px 12px 4px;background:#0f0f0f;font-family:Roboto,Arial,sans-serif}'
    + '#garbi-hb .hs{display:flex;align-items:center;gap:10px;height:40px;border-radius:20px;background:rgba(255,255,255,.1);padding:0 14px;color:#aaa}'
    + '#garbi-hb input{flex:1;min-width:0;background:transparent;border:0;outline:none;color:#f1f1f1;font-size:15px}'
    + '#garbi-hb input::placeholder{color:#aaa}'
    + '#garbi-hb .hc{display:flex;gap:8px;overflow-x:auto;padding:12px 0 4px;scrollbar-width:none}'
    + '#garbi-hb .hc::-webkit-scrollbar{display:none}'
    + '#garbi-hb .hc div{flex:none;padding:7px 12px;border-radius:8px;background:rgba(255,255,255,.1);color:#f1f1f1;font-size:14px;font-weight:500}'
    + '#garbi-hb .hc div.on{background:#f1f1f1;color:#0f0f0f}'
    + '.garbi-hh{display:none!important}';
  var kind = 'all', q = '';
  var ITEMS = 'ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-media-item, ytm-reel-shelf-renderer, ytm-shorts-lockup-view-model, ytm-reel-item-renderer, ytm-video-card-renderer';
  var typeOf = function (it) {
    if (/reel|shorts/i.test(it.tagName) || it.querySelector('a[href^="/shorts/"]')) return 'shorts';
    var t = it.textContent || '';
    if (/ - (Topic|Tema)\b|VEVO|music\.youtube/i.test(t)) return 'music';
    if (/p[oó]dcast|episodio/i.test(t)) return 'podcasts';
    return 'videos';
  };
  var apply = function () {
    var its = document.querySelectorAll(ITEMS);
    var ql = q.toLowerCase();
    for (var i = 0; i < its.length; i++) {
      var it = its[i];
      if (it.parentElement && it.parentElement.closest(ITEMS)) continue;
      var ty = typeOf(it);
      var okK = kind === 'all' || ty === kind || (kind === 'videos' && (ty === 'music' || ty === 'podcasts'));
      var okQ = !ql || (it.textContent || '').toLowerCase().indexOf(ql) >= 0;
      it.classList.toggle('garbi-hh', !(okK && okQ));
    }
  };
  var build = function () {
    var box = document.createElement('div'); box.id = 'garbi-hb';
    var hs = document.createElement('div'); hs.className = 'hs';
    var sv = document.createElementNS(NS, 'svg'); sv.setAttribute('viewBox', '0 0 24 24'); sv.setAttribute('width', '20'); sv.setAttribute('height', '20'); sv.style.fill = 'currentColor';
    var p = document.createElementNS(NS, 'path'); p.setAttribute('d', 'M20.87 20.17l-5.59-5.59C16.35 13.35 17 11.75 17 10c0-3.87-3.13-7-7-7s-7 3.13-7 7 3.13 7 7 7c1.75 0 3.35-.65 4.58-1.71l5.59 5.59.7-.71zM10 16c-3.31 0-6-2.69-6-6s2.69-6 6-6 6 2.69 6 6-2.69 6-6 6z'); sv.appendChild(p);
    hs.appendChild(sv);
    var inp = document.createElement('input'); inp.type = 'text'; inp.placeholder = __garbiT('Buscar en el historial de reproducciones'); inp.value = q;
    inp.addEventListener('input', function () { q = inp.value; apply(); });
    hs.appendChild(inp);
    box.appendChild(hs);
    var hc = document.createElement('div'); hc.className = 'hc';
    [['all', __garbiT('Todo')], ['videos', __garbiT('Vídeos')], ['shorts', 'Shorts'], ['podcasts', __garbiT('Pódcasts')], ['music', __garbiT('Música')]].forEach(function (k) {
      var c = document.createElement('div'); c.textContent = k[1]; if (k[0] === kind) c.className = 'on';
      c.addEventListener('click', function () { kind = k[0]; Array.prototype.forEach.call(hc.children, function (x) { x.className = ''; }); c.className = 'on'; apply(); window.scrollTo(0, 0); });
      hc.appendChild(c);
    });
    box.appendChild(hc);
    return box;
  };
  setInterval(function () {
    var on = location.pathname === '/feed/history';
    var box = document.getElementById('garbi-hb');
    if (!on) { if (box) box.remove(); return; }
    if (!st.isConnected && document.head) document.head.appendChild(st);
    if (!box || !box.isConnected) {
      var host = document.querySelector('ytm-browse ytm-section-list-renderer, ytm-browse .page-container, ytm-browse');
      if (!host) return;
      host.insertBefore(build(), host.firstChild);
    }
    apply();
  }, 700);
})();

/* Al escribir un comentario: fila de emojis rápidos encima, como en la app oficial */
(function () {
  if (window.__garbiEmoji) return;
  window.__garbiEmoji = 1;
  if (!/(^|\.)youtube\.com$/.test(location.hostname)) return;
  var EM = ['❤️', '😂', '🎉', '😍', '😢', '😮', '👏', '🔥', '🙌', '😅'];
  var insert = function (t, e) {
    t.focus();
    if (t.isContentEditable) { document.execCommand('insertText', false, e); return; }
    var s = t.selectionStart != null ? t.selectionStart : t.value.length, en = t.selectionEnd != null ? t.selectionEnd : s;
    var setter = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(t), 'value');
    var nv = t.value.slice(0, s) + e + t.value.slice(en);
    if (setter && setter.set) setter.set.call(t, nv); else t.value = nv;
    try { t.setSelectionRange(s + e.length, s + e.length); } catch (x) {}
    t.dispatchEvent(new Event('input', { bubbles: true }));
  };
  document.addEventListener('focusin', function (ev) {
    var t = ev.target;
    if (!t || !(t.tagName === 'TEXTAREA' || t.isContentEditable)) return;
    var ctx = t.closest('ytm-comment-simplebox-renderer, ytm-comment-dialog-renderer, ytm-commentbox, [class*="comment"], ytm-engagement-panel, ytm-backstage-post-dialog');
    if (!ctx) return;
    var host = t.parentElement;
    if (!host || host.parentElement && host.parentElement.querySelector(':scope > .garbi-emo')) return;
    var row = document.createElement('div'); row.className = 'garbi-emo';
    row.style.cssText = 'display:flex;justify-content:space-between;gap:2px;padding:6px 4px 8px;overflow-x:auto;font-size:24px;line-height:1';
    EM.forEach(function (e) {
      var b = document.createElement('span'); b.textContent = e;
      b.style.cssText = 'padding:4px;border-radius:50%;cursor:pointer;flex:none';
      b.addEventListener('pointerdown', function (x) { x.preventDefault(); });
      b.addEventListener('mousedown', function (x) { x.preventDefault(); });
      b.addEventListener('click', function (x) { x.preventDefault(); x.stopPropagation(); insert(t, e); });
      row.appendChild(b);
    });
    host.parentElement.insertBefore(row, host);
  }, true);
})();

/* Aviso «Antes de ir a YouTube» (privacidad y términos): si aun así aparece, se acepta solo */
(function () {
  if (window.__garbiConsent) return;
  window.__garbiConsent = 1;
  var n = 0, re = /^(aceptar todo|acepto|accept all|i agree|onartu guztiak)$/i;
  var iv = setInterval(function () {
    if (++n > 60) { clearInterval(iv); return; }
    try {
      var onConsent = /^consent\./.test(location.hostname);
      var box = onConsent ? document : document.querySelector('ytm-consent-bump-v2-renderer, ytd-consent-bump-v2-lightbox, .consent-bump-v2-lightbox');
      if (!box) return;
      var bs = box.querySelectorAll('button, [role="button"], input[type="submit"]');
      for (var i = 0; i < bs.length; i++) {
        var t = (bs[i].textContent || bs[i].value || bs[i].getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
        if (re.test(t)) { bs[i].click(); clearInterval(iv); return; }
      }
    } catch (e) {}
  }, 500);
})();

/* Sin sesión iniciada: fuera todo lo que depende de una cuenta (suscribirse, me gusta, guardar, comentar, denunciar…) */
(function () {
  if (window.__garbiAnonUi) return;
  window.__garbiAnonUi = 1;
  var css = [
    'html.garbi-anon .garbi-acc{display:none!important}',
    /* botones de la propia página (Shorts, canal, comentarios) */
    'html.garbi-anon ytm-subscribe-button-renderer,html.garbi-anon yt-subscribe-button-view-model,html.garbi-anon .ytSubscribeButtonViewModelHost,html.garbi-anon ytm-subscription-notification-toggle-button-renderer,',
    'html.garbi-anon ytm-like-button-renderer,html.garbi-anon like-button-view-model,html.garbi-anon dislike-button-view-model,html.garbi-anon segmented-like-dislike-button-view-model,',
    'html.garbi-anon ytm-comment-simplebox-renderer,html.garbi-anon ytm-comments-simplebox-renderer,html.garbi-anon ytm-comment-action-buttons-renderer,html.garbi-anon ytm-sponsor-button-renderer{display:none!important}',
    'html.garbi-anon .garbi-acc-item{display:none!important}'
  ].join('');
  var RE = /^(guardar( en .*)?|save( to .*)?|añadir a (la )?cola|no me interesa|not interested|no recomendar( este)? canal|don.t recommend channel|denunciar|report|enviar sugerencias|send feedback|añadir a .*lista.*|unirse|join|suscribirse|subscribe)$/i;
  setInterval(function () {
    var h = document.documentElement;
    if (!h) return;
    var anon = !/SAPISID=|LOGIN_INFO=/.test(document.cookie);
    h.classList.toggle('garbi-anon', anon);
    if (!anon) return;
    if (!document.getElementById('garbi-anon-ui')) {
      var st = document.createElement('style'); st.id = 'garbi-anon-ui'; st.textContent = css;
      (document.head || h).appendChild(st);
    }
    /* menús de ⋮ de la página: se quitan las opciones de cuenta */
    try {
      var its = document.querySelectorAll('bottom-sheet-container ytm-menu-service-item-renderer, bottom-sheet-container ytm-menu-navigation-item-renderer, bottom-sheet-container ytm-menu-item, bottom-sheet-container yt-list-item-view-model, ytm-menu-popup-renderer ytm-menu-service-item-renderer, ytm-menu-popup-renderer ytm-menu-navigation-item-renderer, yt-contextual-sheet-layout yt-list-item-view-model, #garbi-off2 .gs-it');
      for (var i = 0; i < its.length; i++) {
        if (its[i].classList.contains('garbi-acc-item')) continue;
        var t = (its[i].textContent || '').replace(/\s+/g, ' ').trim();
        if (RE.test(t)) its[i].classList.add('garbi-acc-item');
      }
    } catch (e) {}
  }, 400);
})();

/* Portada sin sesión: fuera el botón redondo de «Explorar» que hay a la izquierda del buscador */
(function () {
  if (window.__garbiNoExplore) return;
  window.__garbiNoExplore = 1;
  var lab = function (el) { return [el.getAttribute('aria-label'), el.getAttribute('title'), el.getAttribute('href'), String(el.className || '')].join(' '); };
  setInterval(function () {
    try {
      var box = document.querySelector('ytm-search-bar-entry-point-view-model, [class*="search-bar-entry-point"]');
      if (!box) return;
      var cs = box.querySelectorAll('button, a, [role="button"]'), hit = null, i;
      for (i = 0; i < cs.length && !hit; i++) if (/explor|compass|br[uú]jula|\/feed\/(explore|trending)/i.test(lab(cs[i]))) hit = cs[i];
      /* sin etiqueta reconocible: es el primer botón de la fila si no es ni el cuadro de buscar ni el micrófono */
      if (!hit && cs.length >= 3 && !/busca|search|voz|voice|micr/i.test(lab(cs[0])) && !cs[0].querySelector('input')) hit = cs[0];
      if (!hit || hit.dataset.garbiGone) return;
      hit.dataset.garbiGone = '1';
      var w = hit;                                         /* se quita también su envoltorio si solo lo contiene a él */
      while (w.parentElement && w.parentElement !== box && w.parentElement.children.length === 1) w = w.parentElement;
      w.style.setProperty('display', 'none', 'important');
    } catch (e) {}
  }, 400);
})();

/* Inicio: ninguna franja en negro puro; cualquier bloque ancho con fondo negro pasa al gris del fondo de la app */
(function () {
  if (window.__garbiNoBlack) return;
  window.__garbiNoBlack = 1;
  setInterval(function () {
    try {
      /* en todas las secciones de la app (no solo Inicio): Historial, Suscripciones, listas, canales, búsquedas… */
      if (!document.documentElement.classList.contains('garbi-nh') && window.__garbiRole !== 'browse') return;
      var els = document.querySelectorAll('body > *, ytm-app > *, ytm-app > * > *, ytm-browse > *, ytm-browse > * > *, ytm-browse > * > * > *, ytm-browse > * > * > * > *, ytm-browse > * > * > * > * > *');
      for (var i = 0; i < els.length && i < 600; i++) {
        var el = els[i];
        if (el.dataset.garbiBg || el.id === 'garbi-np' || /^(IMG|VIDEO|CANVAS|SVG|IFRAME)$/i.test(el.tagName)) continue;
        var r = el.getBoundingClientRect();
        if (r.width < innerWidth * .7 || r.height < 24) continue;
        var bg = getComputedStyle(el).backgroundColor;
        if (bg === 'rgb(0, 0, 0)' || bg === 'rgba(0, 0, 0, 1)') { el.dataset.garbiBg = '1'; el.style.setProperty('background-color', '#0f0f0f', 'important'); }
      }
    } catch (e) {}
  }, 500);
})();

/* Sin sesión, Inicio es SIEMPRE la portada del buscador: si YouTube devuelve una lista de vídeos en su lugar,
   se esconde y se pone una portada propia igual (logo, cuadro de buscar, micrófono y «Busca algo para empezar») */
(function () {
  if (window.__garbiAnonHome || window.__garbiRole !== 'browse') return;
  window.__garbiAnonHome = 1;
  var B = window.GarbiBridge, told = false;
  var NS = 'http://www.w3.org/2000/svg';
  var mk = function (tag, css, txt) { var e = document.createElement(tag); if (css) e.style.cssText = css; if (txt) e.textContent = txt; return e; };
  var sv = function (w, h, vb) { var s = document.createElementNS(NS, 'svg'); s.setAttribute('viewBox', vb); s.setAttribute('width', w); s.setAttribute('height', h); return s; };
  var sh = function (s, tag, at) { var e = document.createElementNS(NS, tag); for (var k in at) e.setAttribute(k, at[k]); s.appendChild(e); return e; };
  var build = function () {
    var box = mk('div', 'font-family:Roboto,Arial,sans-serif;color:#f1f1f1;padding:0'); box.id = 'garbi-ah';
    var c1 = mk('div', 'background:#1f1f1f;border-radius:18px;margin:0 0 14px;padding:62px 24px 50px;display:flex;flex-direction:column;align-items:center;gap:18px');
    var lg = sv(82, 58, '0 0 64 45');
    sh(lg, 'rect', { x: 0, y: 0, width: 64, height: 45, rx: 10, fill: '#f00' });
    sh(lg, 'rect', { x: 24, y: 11, width: 1.7, height: 34, rx: .8, fill: '#fff' });
    sh(lg, 'path', { d: 'M25.8 13.2 42.2 22.6 25.8 32.1Z', fill: '#fff' });
    c1.appendChild(lg);
    var row = mk('div', 'display:flex;align-items:center;gap:8px;width:100%');
    var pill = mk('div', 'flex:1;height:44px;border-radius:22px;background:rgba(255,255,255,.1);display:flex;align-items:center;padding:0 18px;color:#aaa;font-size:15px', __garbiT('Buscar en YouTxuf'));
    var mic = mk('div', 'width:44px;height:44px;border-radius:50%;background:rgba(255,255,255,.1);display:flex;align-items:center;justify-content:center;flex:none');
    var ms = sv(24, 24, '0 0 24 24');
    sh(ms, 'path', { fill: '#fff', d: 'M12 14c1.66 0 3-1.34 3-3V5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z' });
    mic.appendChild(ms);
    pill.addEventListener('click', function () { try { B.nativeSearch(false); } catch (e) {} });
    mic.addEventListener('click', function () { try { B.nativeSearch(true); } catch (e) {} });
    row.appendChild(pill); row.appendChild(mic); c1.appendChild(row); box.appendChild(c1);
    var c2 = mk('div', 'background:#1f1f1f;border-radius:18px;margin:0 0 14px;padding:36px 28px;text-align:center');
    c2.appendChild(mk('div', 'font-family:"Roboto Condensed","sans-serif-condensed",Roboto,sans-serif;font-weight:700;font-size:22px;margin-bottom:12px', __garbiT('Busca algo para empezar')));
    c2.appendChild(mk('div', 'color:#aaa;font-size:14px;line-height:1.5', __garbiT('Empieza a ver vídeos para que podamos crear un feed de vídeos acorde a tus gustos.')));
    box.appendChild(c2);
    return box;
  };
  var st = null;
  setInterval(function () {
    try {
      var h = document.documentElement, anon = !/SAPISID=|LOGIN_INFO=/.test(document.cookie);
      var home = location.pathname === '/' && /youtube\.com$/.test(location.hostname) && !location.hash;
      var real = document.querySelector('ytm-search-bar-entry-point-view-model, [class*="search-bar-entry-point"]');
      var feed = document.querySelector('ytm-browse ytm-rich-item-renderer, ytm-browse ytm-rich-section-renderer, ytm-browse yt-lockup-view-model, ytm-browse ytm-reel-shelf-renderer, ytm-browse ytm-shorts-lockup-view-model');
      var want = anon && home && !real && !!feed, box = document.getElementById('garbi-ah');
      if (!want) { if (box) box.remove(); h.classList.remove('garbi-ah'); told = false; return; }
      if (!st) { st = document.createElement('style'); st.textContent = 'html.garbi-ah ytm-browse{display:none!important}'; (document.head || h).appendChild(st); }
      h.classList.add('garbi-ah');
      if (!box || !box.isConnected) {
        var br = document.querySelector('ytm-browse');
        if (!br || !br.parentElement) return;
        br.parentElement.insertBefore(build(), br);
        window.scrollTo(0, 0);
      }
      if (!told) { told = true; try { B.pageReady(); } catch (e) {} }
    } catch (e) {}
  }, 150);
})();
