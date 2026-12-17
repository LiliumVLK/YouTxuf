(function () {
  'use strict';
  if (window.__garbiPC) return 'ok';
  window.__garbiPC = 1;
  var CSS = '__CSS__';
  var TRM = '__TR__', HL = '__HL__', LANG = HL.slice(0, 2).toLowerCase();
  var T = function (s) { return (TRM && typeof TRM === 'object' && TRM[s]) || s; };

  function putCss() {
    if (document.getElementById('garbi-pcss')) return;
    var p = document.head || document.documentElement;
    if (!p) return;
    var s = document.createElement('style');
    s.id = 'garbi-pcss';
    s.textContent = CSS;
    p.appendChild(s);
  }
  var revealed = false;
  window.__garbiReveal = function (on) {
    revealed = !!on;
    document.documentElement.classList.toggle('garbi-reveal', revealed);
    var pl = document.querySelector('.html5-video-player');
    if (pl && revealed) for (var i = 0; i < pl.children.length; i++) pl.children[i].style.removeProperty('display');
  };
  function hideChrome() {
    if (revealed) return;
    var pl = document.querySelector('.html5-video-player');
    if (!pl) return;
    for (var i = 0; i < pl.children.length; i++) {
      var c = pl.children[i];
      if (c.classList.contains('html5-video-container') || c.classList.contains('ytp-caption-window-container')) continue;
      if (c.style.getPropertyValue('display') !== 'none') c.style.setProperty('display', 'none', 'important');
    }
  }
  putCss();
  hideChrome();

  // que el reproductor no se entere de pantalla apagada / segundo plano
  try {
    [Document.prototype, document].forEach(function (o) {
      try { Object.defineProperty(o, 'hidden', { configurable: true, get: function () { return false; } }); } catch (x) {}
      try { Object.defineProperty(o, 'visibilityState', { configurable: true, get: function () { return 'visible'; } }); } catch (x) {}
    });
    var stop = function (e) { e.stopImmediatePropagation(); };
    document.addEventListener('visibilitychange', stop, true);
    window.addEventListener('visibilitychange', stop, true);
    window.addEventListener('pagehide', stop, true);
  } catch (e) {}

  var want = true, ccOn = false, errCode = 0, hooked = false;
  function mp() { return document.getElementById('movie_player'); }
  window.__garbiErrCb = function (c) { errCode = parseInt(c, 10) || 150; };

  setInterval(function () {
    putCss();
    hideChrome();
    var p = mp();
    if (p && !hooked && typeof p.addEventListener === 'function') {
      hooked = true;
      try { p.addEventListener('onError', '__garbiErrCb'); } catch (e) {}
    }
    /* página de vídeo de YouTube como motor: arranca en silencio («toca para activar el sonido»): con sonido */
    if (location.pathname.indexOf('/watch') === 0 && want) {
      try { if (p && p.isMuted && p.isMuted()) p.unMute(); } catch (e) {}
      try { if (p && p.getVolume && p.getVolume() < 5) p.setVolume(100); } catch (e) {}
      var vs = document.querySelectorAll('video');
      for (var k = 0; k < vs.length; k++) if (vs[k].muted) vs[k].muted = false;
    }
    if (p && typeof p.getPlayerState === 'function') {
      var s = p.getPlayerState();
      if (want && (s === 5 || s === -1)) { try { p.playVideo(); } catch (e) {} }   // arrancar solo
    }
  }, 300);

  var ccTranslate = true, ccSay = false;
  function pickTrack(p) {
    try {
      var l = p.getOption('captions', 'tracklist') || [];
      for (var i = 0; i < l.length; i++) if ((l[i].languageCode || '').indexOf(LANG) === 0) return l[i];
      return l[0] || null;
    } catch (e) { return null; }
  }

  /* directos: la duración que da la API salta (a veces suma una hora de más). El borde real del directo
     es el final de lo que deja buscar el propio reproductor (getProgressState). */
  function liveEnd(p, v, d) {
    try {
      if (p && p.getProgressState) {
        var ps = p.getProgressState();
        var vd = (p.getVideoData && p.getVideoData()) || {};
        if (ps && isFinite(ps.seekableEnd) && ps.seekableEnd > 0 && (vd.isLive || vd.isLiveContent || d > ps.seekableEnd + 60)) return ps.seekableEnd;
      }
    } catch (e2) {}
    return d;
  }
  /* [inicio, fin] de lo que se puede ver en un directo */
  function liveWin(p) {
    try {
      var ps = p.getProgressState && p.getProgressState();
      if (ps && isFinite(ps.seekableEnd) && ps.seekableEnd > 0) return [isFinite(ps.seekableStart) ? ps.seekableStart : 0, ps.seekableEnd];
    } catch (e) {}
    return null;
  }
  /* YouTube a veces deja de marcar isLive un momento: se recuerda por vídeo */
  var liveIds = {};
  function isLiveNow(p) {
    try {
      var vd = p.getVideoData() || {};
      if (vd.isLive && vd.video_id) liveIds[vd.video_id] = 1;
      return !!(vd.isLive || (vd.video_id && liveIds[vd.video_id]));
    } catch (e) { return false; }
  }
  window.__garbiCtl = {
    play: function () { want = true; var p = mp(); try { if (p && p.playVideo) p.playVideo(); } catch (e) {} var v = document.querySelector('video'); if (v && v.paused) { var r = v.play(); if (r && r.catch) r.catch(function () {}); } },
    pause: function () { want = false; var p = mp(); try { if (p && p.pauseVideo) p.pauseVideo(); } catch (e) {} var v = document.querySelector('video'); if (v && !v.paused) v.pause(); },
    toggle: function () {
      var v = document.querySelector('video');
      var playing = v ? (!v.paused && !v.ended) : false;
      var p = mp();
      if (!v && p && p.getPlayerState) { var s = p.getPlayerState(); playing = s === 1 || s === 3; }
      if (playing) this.pause(); else this.play();
    },
    pauseAll: function () { this.pause(); },
    seek: function (t) {
      var p = mp();
      if (!p || !p.seekTo) return;
      if (isLiveNow(p)) {
        var w = liveWin(p);
        if (w) { t = Math.min(Math.max(w[0] + t, w[0] + 1), w[1] - 2); }   /* la app manda tiempos relativos a la ventana */
      }
      p.seekTo(Math.max(0, t), true);
    },
    live: function () {
      var p = mp();
      try {
        var w = liveWin(p);
        if (w && p.seekTo) p.seekTo(w[1] - 1, true);   /* justo al final de lo emitido, sin pasarse (pasarse lo manda al principio) */
        else if (p && p.seekToLiveHead) p.seekToLiveHead();
      } catch (x) {}
      this.play();
    },
    /* más de 2× (mantener pulsado con dos dedos = 4×): el reproductor de YouTube no pasa de 2×, así que se le pone al
       vídeo directamente y se mantiene mientras dure */
    rate: function (r) {
      var p = mp();
      clearInterval(window.__garbiFast); window.__garbiFast = 0;
      if (r > 2) {
        try { if (p && p.setPlaybackRate) p.setPlaybackRate(2); } catch (e) {}
        var f = function () { var v = document.querySelector('video'); if (v && Math.abs(v.playbackRate - r) > 0.01) try { v.playbackRate = r; } catch (e) {} };
        f(); window.__garbiFast = setInterval(f, 250);
        return;
      }
      if (p && p.setPlaybackRate) p.setPlaybackRate(r);
      var v = document.querySelector('video');
      if (v && Math.abs(v.playbackRate - r) > 0.01) try { v.playbackRate = r; } catch (e) {}
    },
    load: function (id, t) { want = true; errCode = 0; var p = mp(); if (p && p.loadVideoById) p.loadVideoById({ videoId: id, startSeconds: t || 0 }); },
    ccTr: function (tr) { ccTranslate = !!tr; },
    cc: function (on, say) {
      ccOn = on; ccSay = !!say;
      var p = mp();
      if (!p || !p.loadModule) return;
      try {
        if (on) {
          p.loadModule('captions');
          setTimeout(function () {
            var tr = pickTrack(p); if (!tr) return;
            var o = { languageCode: tr.languageCode };
            /* no hay subtítulos en español: se pide a YouTube su traducción automática de los que haya */
            if (ccTranslate && (tr.languageCode || '').toLowerCase().indexOf(LANG) !== 0 && tr.is_translateable !== false) {
              o.translationLanguage = { languageCode: HL, languageName: HL };
              try { if (ccSay) window.GarbiBridge.snack(T('Subtítulos traducidos automáticamente al español') + (tr.languageName || tr.displayName ? ' (' + String(tr.languageName || tr.displayName) + ')' : '')); } catch (e2) {}
            }
            ccSay = false;
            try { p.setOption('captions', 'track', o); } catch (e3) { try { p.setOption('captions', 'track', { languageCode: tr.languageCode }); } catch (e4) {} }
          }, 600);
        }
        else { p.setOption('captions', 'track', {}); p.unloadModule('captions'); }
      } catch (e) {}
    },
    watch: function () {}, hold: function () {}, pip: function () {},
    seekPlay: function (t) { this.seek(t); this.play(); }
  };

  /* ---------- funciones extra (calidad, audio, imagen, subtítulos, vista previa) ---------- */
  var fitMode = 'contain';
  function styleEl(id) {
    var e = document.getElementById(id);
    if (!e) { e = document.createElement('style'); e.id = id; (document.head || document.documentElement).appendChild(e); }
    return e;
  }
  function applyFit() {
    styleEl('garbi-fit').textContent = fitMode === 'contain' ? '' :
      '.html5-main-video,video{width:100vw!important;height:100vh!important;left:0!important;top:0!important;object-fit:' + fitMode + '!important}';
  }
  /* ---- SONIDO: refuerzo de volumen (por encima del 100 %) y salto de silencios.
     El sonido del vídeo se hace pasar por un pequeño circuito de audio propio. Solo se monta cuando se pide
     alguna de las dos cosas, y nunca si no es seguro (si no arranca, el vídeo se quedaría mudo). */
  /*FX-START*/
  var FX = { ctx: null, el: null, src: null, gain: null, comp: null, sp: null, boost: 1, skip: false, quiet: 0, fast: false };
  function fxRate() { try { var p = mp(); var r = p && p.getPlaybackRate ? p.getPlaybackRate() : 1; return r > 0 ? r : 1; } catch (e) { return 1; } }
  function fxRoute() {
    try { FX.gain.disconnect(); } catch (e) {}
    FX.gain.gain.value = FX.boost;
    /* con refuerzo, un limitador evita que los picos se rompan; sin refuerzo, el sonido pasa tal cual */
    if (FX.boost > 1.01) { FX.gain.connect(FX.comp); } else FX.gain.connect(FX.ctx.destination);
  }
  function fxSlow() { if (FX.fast) { FX.fast = false; try { FX.el.playbackRate = fxRate(); } catch (e) {} } FX.quiet = 0; }
  function fxAttach(v, done) {
    try {
      if (FX.src && FX.el === v) { done(true); return; }
      /* solo con el vídeo servido por la propia página (blob:): con otro origen el circuito lo dejaría sin sonido */
      if (!/^blob:/.test(v.currentSrc || v.src || '')) { done(false); return; }
      if (!FX.ctx) FX.ctx = new (window.AudioContext || window.webkitAudioContext)();
      var build = function () {
        if (FX.ctx.state !== 'running') { done(false); return; }
        try {
          FX.src = FX.ctx.createMediaElementSource(v); FX.el = v;
          FX.gain = FX.ctx.createGain();
          FX.comp = FX.ctx.createDynamicsCompressor();
          FX.comp.threshold.value = -4; FX.comp.knee.value = 4; FX.comp.ratio.value = 16; FX.comp.attack.value = .003; FX.comp.release.value = .2;
          FX.comp.connect(FX.ctx.destination);
          FX.src.connect(FX.gain);
          /* escucha del nivel para el salto de silencios: va con el propio audio, así que funciona igual en segundo plano */
          FX.sp = FX.ctx.createScriptProcessor(1024, 1, 1);
          var mute = FX.ctx.createGain(); mute.gain.value = 0;
          FX.src.connect(FX.sp); FX.sp.connect(mute); mute.connect(FX.ctx.destination);
          FX.sp.onaudioprocess = function (e) {
            if (!FX.skip) { if (FX.fast) fxSlow(); return; }
            var el = FX.el;
            if (!el || el.paused || el.seeking || el.readyState < 3 || !isFinite(el.duration)) { fxSlow(); return; }
            var d = e.inputBuffer.getChannelData(0), pk = 0;
            for (var i = 0; i < d.length; i += 4) { var x = d[i] < 0 ? -d[i] : d[i]; if (x > pk) pk = x; }
            var ms = d.length / FX.ctx.sampleRate * 1000;
            if (pk < 0.006) {
              FX.quiet += ms * (FX.fast ? 3 : 1);
              /* medio segundo de silencio: se pasa deprisa (x3; más rápido el navegador ya no deja oír cuándo vuelve el sonido) */
              if (!FX.fast && FX.quiet >= 500 && el.duration - el.currentTime > 2) { FX.fast = true; try { el.playbackRate = 3; } catch (x2) {} }
            } else fxSlow();
          };
          FX.ctx.onstatechange = function () { if (FX.ctx.state !== 'running') { try { FX.ctx.resume(); } catch (e) {} } };
          fxRoute();
          done(true);
        } catch (e) { done(false); }
      };
      if (FX.ctx.state === 'running') build();
      else {
        var fired = false, once = function () { if (!fired) { fired = true; build(); } };
        try { var r = FX.ctx.resume(); if (r && r.then) r.then(once, once); } catch (e) {}
        setTimeout(once, 600);
      }
    } catch (e) { done(false); }
  }
  /** boost: 1 = normal, 2 = el doble…; skip: saltar los silencios. Devuelve por «done» si se ha podido. */
  function fxSet(boost, skip, done) {
    FX.boost = Math.max(1, Math.min(4, +boost || 1)); FX.skip = !!skip;
    var v = document.querySelector('video');
    if (FX.boost <= 1.01 && !FX.skip) { if (FX.src) { fxRoute(); fxSlow(); } done && done(true); return; }
    if (!v) { done && done(false); return; }
    fxAttach(v, function (ok) { if (ok) { fxRoute(); if (!FX.skip) fxSlow(); } done && done(ok); });
  }
  /*FX-END*/
  /* «Máxima posible»: cada vídeo empieza en la calidad más alta que tenga; si se queda cargando un rato, baja un
     escalón (y así hasta que vaya fluido). En el mismo vídeo ya no vuelve a subir. */
  var QORD = ['hd2160', 'hd1440', 'hd1080', 'hd720', 'large', 'medium', 'small', 'tiny'];
  var MAXQ = { on: false, vid: '', lv: [], i: 0, stall: 0, good: 0, last: -1 };
  function maxSet(p) {
    var q = MAXQ.lv[MAXQ.i]; if (!q) return;
    try { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange(q, q); if (p.setPlaybackQuality) p.setPlaybackQuality(q); } catch (e) {}
    MAXQ.stall = 0; MAXQ.good = 0;
  }
  setInterval(function () {
    if (!MAXQ.on) return;
    var p = mp(), v = document.querySelector('video');
    if (!p || !p.getAvailableQualityLevels || !p.getPlayerState) return;
    try {
      var id = ((p.getVideoData && p.getVideoData()) || {}).video_id || '';
      if (id !== MAXQ.vid || !MAXQ.lv.length) {
        var av = p.getAvailableQualityLevels() || [];
        var lv = QORD.filter(function (x) { return av.indexOf(x) >= 0; });
        if (!lv.length) return;
        MAXQ.vid = id; MAXQ.lv = lv; MAXQ.i = 0; MAXQ.last = -1;
        maxSet(p);
        return;
      }
      var st = p.getPlayerState(), t = v ? v.currentTime : (p.getCurrentTime ? p.getCurrentTime() : 0);
      if (st === 2 || st === 0 || st === 5 || (v && v.seeking)) { MAXQ.last = t; return; }       /* en pausa, acabado o buscando: no cuenta */
      var stuck = st === 3 || st === -1 || t === MAXQ.last;
      MAXQ.last = t;
      if (stuck) MAXQ.stall += 500; else { MAXQ.good += 500; MAXQ.stall = Math.max(0, MAXQ.stall - 250); }
      if (MAXQ.stall >= (MAXQ.good >= 8000 ? 5000 : 3500) && MAXQ.i < MAXQ.lv.length - 1) { MAXQ.i++; maxSet(p); }
    } catch (e) {}
  }, 500);
  window.__garbiExtra = {
    quality: function (q) {
      if (q === 'max') { MAXQ.on = true; MAXQ.vid = ''; MAXQ.lv = []; return; }
      MAXQ.on = false;
      var p = mp(); if (!p) return;
      try {
        if (q === 'auto') { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange('auto', 'auto'); }
        else { if (p.setPlaybackQualityRange) p.setPlaybackQualityRange(q, q); if (p.setPlaybackQuality) p.setPlaybackQuality(q); }
      } catch (e) {}
    },
    audio: function (i) {
      var p = mp(); if (!p) return;
      try { var l = p.getAvailableAudioTracks() || []; if (l[i]) p.setAudioTrack(l[i]); } catch (e) {}
    },
    /* refuerzo de volumen / salto de silencios; «say» = avisar si no se puede */
    fx: function (boost, skip, say) {
      fxSet(boost, skip, function (ok) { if (!ok && say) { try { window.GarbiBridge.snack(T('Este vídeo no deja cambiar el sonido ahora mismo')); } catch (e) {} } });
    },
    fit: function (m) { fitMode = m || 'contain'; applyFit(); },
    capStyle: function (css) { styleEl('garbi-cap').textContent = css || ''; }
  };
  function trackName(t, i) {
    try { var li = t.getLanguageInfo && t.getLanguageInfo(); if (li && li.getName) return li.getName(); } catch (e) {}
    try { if (t.name) return String(t.name); if (t.displayName) return String(t.displayName); } catch (e) {}
    return T('Pista ') + (i + 1);
  }
  function trackId(t) {
    try { var li = t.getLanguageInfo && t.getLanguageInfo(); if (li && li.getId) return li.getId(); } catch (e) {}
    try { return String(t.id || ''); } catch (e) { return ''; }
  }
  function sbSpec(p) {
    try { var r = p.getPlayerResponse && p.getPlayerResponse(); var s = r && r.storyboards && r.storyboards.playerStoryboardSpecRenderer; if (s && s.spec) return s.spec; } catch (e) {}
    try { var f = p.getStoryboardFormat && p.getStoryboardFormat(); if (typeof f === 'string' && f.indexOf('|') > 0) return f; } catch (e) {}
    return '';
  }
  /** Información para el menú: calidades, pistas de audio y miniaturas de la barra. */
  window.__garbiInfo = function () {
    var p = mp(), o = { ql: [], q: '', at: [], ati: -1, sb: '' };
    if (!p) return JSON.stringify(o);
    try { o.ql = (p.getAvailableQualityLevels && p.getAvailableQualityLevels()) || []; } catch (e) {}
    try { o.q = (p.getPlaybackQuality && p.getPlaybackQuality()) || ''; } catch (e) {}
    try {
      var l = (p.getAvailableAudioTracks && p.getAvailableAudioTracks()) || [], cur = p.getAudioTrack && p.getAudioTrack();
      var cid = cur ? trackId(cur) : '';
      for (var i = 0; i < l.length; i++) { o.at.push(trackName(l[i], i)); if (cid && trackId(l[i]) === cid) o.ati = i; }
    } catch (e) {}
    o.sb = sbSpec(p);
    return JSON.stringify(o);
  };


  /* ---- Descargar «grabando»: se guarda lo que la propia página mete en el vídeo (para los vídeos que YouTube
     no deja bajar desde fuera). Se fuerza H.264 + AAC (lo que el móvil sabe unir) y una calidad fija. */
  (function () {
    if (window.__garbiRec) return;
    var BR = window.GarbiBridge, on = false, ids = new WeakMap(), nextId = 1, lastRep = 0;
    var MS = window.MediaSource || window.ManagedMediaSource;
    if (!MS || !window.SourceBuffer || !BR || !BR.recChunk) return;
    var its = MS.isTypeSupported ? MS.isTypeSupported.bind(MS) : null;
    if (its) MS.isTypeSupported = function (t) { if (on && /vp0?9|av01|opus|vorbis|webm/i.test(String(t))) return false; return its(t); };
    var add = MS.prototype.addSourceBuffer;
    MS.prototype.addSourceBuffer = function (mime) {
      var sb = add.apply(this, arguments);
      try { var id = nextId++; ids.set(sb, id); if (on) BR.recInfo(id, String(mime)); } catch (e) {}
      return sb;
    };
    var ap = SourceBuffer.prototype.appendBuffer;
    function b64(u8) {
      var s = '', CH = 0x8000;
      for (var i = 0; i < u8.length; i += CH) s += String.fromCharCode.apply(null, u8.subarray(i, i + CH));
      return btoa(s);
    }
    SourceBuffer.prototype.appendBuffer = function (data) {
      if (on) {
        try {
          var id = ids.get(this); if (!id) { id = nextId++; ids.set(this, id); }
          var u8 = data instanceof ArrayBuffer ? new Uint8Array(data) : new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
          BR.recChunk(id, b64(u8));
        } catch (e) {}
      }
      return ap.apply(this, arguments);
    };
    var timer = 0;
    window.__garbiRec = {
      start: function (vid) {
        on = true;
        var p = document.getElementById('movie_player');
        try {
          var l = (p && p.getAvailableQualityLevels && p.getAvailableQualityLevels()) || [];
          var q = l.filter(function (x) { return x !== 'auto'; })[0] || 'hd1080';
          if (q === 'hd2160' || q === 'hd1440' || q === 'highres') q = 'hd1080';   // H.264 llega a 1080p
          p.setPlaybackQualityRange(q, q);
          p.loadVideoById({ videoId: vid, startSeconds: 0, suggestedQuality: q });
          p.mute && p.mute();
        } catch (e) {}
        clearInterval(timer);
        var rate = 2, lastT = -1, lastMove = Date.now(), kicks = 0;
        timer = setInterval(function () {
          var v = document.querySelector('video'), pp = document.getElementById('movie_player');
          if (!v) return;
          v.muted = true;
          if (v.paused) { try { pp.playVideo(); } catch (e) {} try { v.play(); } catch (e) {} }
          var d = isFinite(v.duration) ? v.duration : 0, t = v.currentTime || 0, now = Date.now();
          if (t > lastT + 0.05) { lastT = t; lastMove = now; kicks = 0; }
          else if (now - lastMove > 3000) {
            /* atascado esperando datos: más despacio, y si sigue, un empujoncito */
            lastMove = now;
            if (rate > 1) rate = Math.max(1, rate / 2);
            else if (kicks < 5) { kicks++; try { pp.seekTo(t + 0.2, true); } catch (e) {} try { pp.playVideo(); } catch (e) {} }
          }
          if (Math.abs(v.playbackRate - rate) > 0.01) try { v.playbackRate = rate; } catch (e) {}
          if (now - lastRep > 700) { lastRep = now; try { BR.recProgress(t, d); } catch (e) {} }
          if (d > 0 && (v.ended || t >= d - 0.3)) { window.__garbiRec.stop(true); }
          else if (kicks >= 5 && now - lastMove > 2900) { window.__garbiRec.stop(true); }   // no hay manera: se guarda lo que haya
        }, 250);
      },
      stop: function (ok) {
        if (!on) return;
        on = false;
        clearInterval(timer);
        var v = document.querySelector('video');
        try { if (v) { v.playbackRate = 1; v.muted = false; } var pp = document.getElementById('movie_player'); pp.unMute && pp.unMute(); } catch (e) {}
        try { BR.recDone(!!ok); } catch (e) {}
      }
    };
  })();

  window.__garbiState = function () {
    try { return stateNow(); } catch (e) { return JSON.stringify({ ready: false, err: 0 }); }
  };
  function num(f, def) { try { var v = f(); return typeof v === 'number' && isFinite(v) ? v : def; } catch (e) { return def; } }
  /* avisos de contenido («puede ser inapropiado…»): se aceptan solos, como si tocaras «Acepto» */
  var OKRX = /^(acepto|entiendo|lo entiendo|ver v[ií]deo|ver el v[ií]deo|continuar|confirmar|reproducir|i understand|i understand and wish to proceed|watch video|continue|confirm)/i;
  function acceptWarnings() {
    var bs = document.querySelectorAll('yt-player-interstitial-renderer button, ytm-player-interstitial-renderer button, .ytp-error button, ' +
      'ytm-player-error-message-renderer button, yt-playability-error-supported-renderers button, .player-interstitial button, ' +
      'ytd-enforcement-message-view-model button, tp-yt-paper-dialog button, [class*="interstitial"] button, [class*="interstitial"] a[role=button]');
    for (var i = 0; i < bs.length; i++) {
      var tx = (bs[i].textContent || bs[i].getAttribute('aria-label') || '').trim();
      if (OKRX.test(tx) && !/sesi[oó]n|sign in/i.test(tx)) { try { bs[i].click(); } catch (e) {} return true; }
    }
    return false;
  }
  function interstitial() {
    var e = document.querySelector('yt-player-interstitial-renderer, ytm-player-interstitial-renderer, .player-interstitial, ytm-player-error-message-renderer, yt-playability-error-supported-renderers');
    return !!(e && (e.textContent || '').trim().length > 0);
  }
  function playability(p) {
    var r = null;
    try { r = p && p.getPlayerResponse && p.getPlayerResponse(); } catch (e) {}
    var st = r && r.playabilityStatus ? r.playabilityStatus : null;
    return st ? { status: st.status || '', reason: st.reason || (st.errorScreen && JSON.stringify(st.errorScreen).slice(0, 400)) || '' } : null;
  }
  var everPlayed = false, gateN = 0;
  function stateNow() {
    var p = mp();
    var vv = document.querySelector('video');
    if (vv && vv.currentTime > 0.5) everPlayed = true;
    var pl = everPlayed ? null : playability(p);
    if (pl && /LOGIN_REQUIRED|AGE_CHECK_REQUIRED|AGE_VERIFICATION_REQUIRED/.test(pl.status)) gateN++; else gateN = 0;
    /* solo si de verdad no deja ver nada (varias comprobaciones seguidas y sin haber empezado nunca) */
    if ((gateN >= 3 || interstitial()) && !everPlayed) {
      /* YouTube quiere que inicies sesión o confirmes tu edad: eso solo se puede hacer en su página */
      var it = document.querySelector('yt-player-interstitial-renderer, ytm-player-interstitial-renderer, .player-interstitial, ytm-player-error-message-renderer, yt-playability-error-supported-renderers');
      return JSON.stringify({ ready: false, err: 9001, why: pl ? pl.status : 'INTERSTITIAL', txt: ((pl && pl.reason) || '') + ' ' + (it ? (it.textContent || '').slice(0, 200) : '') });
    }
    if (!p || typeof p.getPlayerState !== 'function') {
      var er = document.querySelector('.ytp-error');
      var shown = er && er.offsetParent !== null && (er.textContent || '').trim().length > 0;
      return JSON.stringify({ ready: false, err: shown ? 150 : errCode });
    }
    var s = num(function () { return p.getPlayerState(); }, -1), d = {};
    try { d = p.getVideoData() || {}; } catch (e) {}
    var v = document.querySelector('video');
    var t = num(function () { return p.getCurrentTime(); }, v ? v.currentTime : 0);
    // si la API se queda atrás, manda el vídeo real
    if (v && v.currentSrc) {
      if (!v.paused && !v.ended && s !== 1 && s !== 3) s = 1;
      if (v.paused && s === 1) s = 2;
      /* en directos el reloj del vídeo va con otra base: ahí manda la API */
      if (!isLiveNow(p) && Math.abs((v.currentTime || 0) - t) > 1.5) t = v.currentTime;
    }
    var dur = num(function () { return p.getDuration(); }, v && isFinite(v.duration) ? v.duration : 0), head = -1;
    if (isLiveNow(p)) {
      /* directo: la barra va del principio al final de lo que se puede ver (ventana del directo) */
      var w = liveWin(p);
      if (w) { t = Math.max(0, t - w[0]); dur = Math.max(1, w[1] - w[0]); }
      try { var ps0 = p.getProgressState(); if (ps0 && typeof ps0.isAtLiveHead === 'boolean') head = ps0.isAtLiveHead ? 1 : 0; } catch (e) {}
    } else dur = liveEnd(p, v, dur);
    return JSON.stringify({
      ready: true, st: s, p: s === 1 || ((s === 3 || s === -1) && want), t: t,
      d: dur,
      lf: num(function () { return p.getVideoLoadedFraction(); }, 0),
      rate: num(function () { return p.getPlaybackRate(); }, v ? v.playbackRate : 1),
      title: d.title || '', author: d.author || '', id: d.video_id || '', cc: ccOn,
      css: !!document.getElementById('garbi-pcss'),
      live: !!(d.isLive || d.isLiveContent && (v && !isFinite(v.duration)) || (p.classList && p.classList.contains('ytp-live')) || (v && v.duration === Infinity)),
      dvr: d.allowLiveDvr !== false, head: head,
      err: errCode || (d.errorCode ? 150 : 0)
    });
  }
  return 'ok';
})();
