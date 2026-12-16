/* 17 · (piezas comunes + animación) */
if (window.CanvasRenderingContext2D && !CanvasRenderingContext2D.prototype.roundRect) CanvasRenderingContext2D.prototype.roundRect = function (x, y, w, h, r) {
  r = Math.min(r || 0, w / 2, h / 2); this.moveTo(x + r, y); this.lineTo(x + w - r, y); this.quadraticCurveTo(x + w, y, x + w, y + r); this.lineTo(x + w, y + h - r);
  this.quadraticCurveTo(x + w, y + h, x + w - r, y + h); this.lineTo(x + r, y + h); this.quadraticCurveTo(x, y + h, x, y + h - r); this.lineTo(x, y + r); this.quadraticCurveTo(x, y, x + r, y); this.closePath();
};
/* Piezas comunes de las propuestas: dónde va cada cosa del rótulo (recuadro + «YouTxuf») y cómo pintarlo */
(function () {
  var G = window.G;
  G.WORD = 'YouTxuf';
  G.FONT = function (px) { return '700 ' + px + 'px Roboto, "Helvetica Neue", Arial, sans-serif'; };
  /* medidas del rótulo centrado en la pantalla */
  G.lock = function (e, wide) {
    var c = e.ctx, W = e.W, H = e.H, NL = G.WORD.length;
    var u = Math.min(W * (wide || .8) / 190, H * .2 / 45);
    var fs = 47 * u, SX = .8, xs = [], ws = [], x = 0;
    c.save(); c.font = G.FONT(fs);
    for (var i = 0; i < NL; i++) { var w = c.measureText(G.WORD[i]).width * SX * .97; xs.push(x); ws.push(w); x += w; }
    c.restore();
    var gap = 7 * u, total = 64 * u + gap + x, left = (W - total) / 2, cy = H / 2;
    var S = { dpr: e.dpr || 1, W: W, H: H, u: u, fs: fs, SX: SX, xs: xs, ws: ws, left: left, right: left + total, total: total, cy: cy, tx: left + 64 * u + gap, tw: x,
      base: cy + 16.5 * u, top: cy - 17 * u, bx: left + 32 * u, by: cy, floor: cy + 22.5 * u, diag: Math.hypot(W, H), cxs: [] };
    for (i = 0; i < NL; i++) S.cxs.push(S.tx + xs[i] + ws[i] / 2);
    return S;
  };
  /* ---- halos guardados (en vez de sombras difuminadas por fotograma, que en el móvil son lo más caro que hay) ---- */
  G.qBlur = function (b) { return b < 4.5 ? 3 : Math.round(b / 6) * 6; };
  G.qCol = function (s) {
    var m = /rgba?\(([^)]+)\)/.exec(s), r, g, b, a = 1;
    if (m) { var p = m[1].split(','); r = +p[0]; g = +p[1]; b = +p[2]; if (p.length > 3) a = +p[3]; }
    else if (s.charAt(0) === '#' && s.length === 7) { var n = parseInt(s.slice(1), 16); r = n >> 16; g = (n >> 8) & 255; b = n & 255; }
    else return s;
    var q = function (v) { return Math.min(255, Math.round(v / 24) * 24); };
    return 'rgba(' + q(r) + ',' + q(g) + ',' + q(b) + ',' + (Math.round(a * 10) / 10) + ')';
  };
  var BIG = 20000;
  G.letterGlow = function (S, i, q, col, ox, oy, ln) {
    var key = 'L' + i + '|' + q + '|' + col + '|' + ox + '|' + oy + (ln ? '|' + ln[1].toFixed(2) : ''), m = S._gl || (S._gl = {});
    if (m[key]) return m[key];
    var d = S.dpr, pad = Math.ceil(q * 1.6 + Math.max(Math.abs(ox), Math.abs(oy)) + 4);
    var w = Math.ceil(S.ws[i] / .97 * d * 1.15) + 2 * pad, h = Math.ceil(S.fs * 1.3 * d) + 2 * pad, ay = pad + Math.round(S.fs * d);
    var cv = document.createElement('canvas'); cv.width = w; cv.height = h;
    var x = cv.getContext('2d');
    x.shadowColor = col; x.shadowBlur = q; x.shadowOffsetX = BIG + ox; x.shadowOffsetY = oy;       /* solo queda la sombra: la letra se pinta fuera */
    x.translate(w / 2 - BIG, ay); x.scale(d * S.SX, d);
    x.font = G.FONT(S.fs); x.textAlign = 'center'; x.textBaseline = 'alphabetic'; x.fillStyle = '#000';
    if (ln) { x.strokeStyle = '#000'; x.lineWidth = ln[1]; x.lineJoin = 'round'; G.strokeClean(x, G.WORD[i], 0, 0); } else x.fillText(G.WORD[i], 0, 0);
    return (m[key] = { cv: cv, ax: w / 2, ay: ay });
  };
  G.boxGlow = function (S, q, col, boxColor) {
    var key = 'B' + q + '|' + col + '|' + boxColor, m = S._gl || (S._gl = {});
    if (m[key]) return m[key];
    var K = S.u * S.dpr, M = (q * 1.6 + 4) / K, rx = 22 - M, ry = 31.5 - M, rw = 64 + 2 * M, rh = 45 + 2 * M;
    var cv = document.createElement('canvas'); cv.width = Math.ceil(rw * K); cv.height = Math.ceil(rh * K);
    var x = cv.getContext('2d');
    x.shadowColor = col; x.shadowBlur = q; x.shadowOffsetX = BIG;
    x.translate(-BIG, 0); x.scale(K, K); x.translate(-rx, -ry);
    G.drawLogo(x, { pole: false, flag: false, skull: false, boxColor: boxColor });
    return (m[key] = { cv: cv, x: rx, y: ry, w: rw, h: rh });
  };
  /* punto de luz con halo, guardado por color y tamaño */
  var dots = {};
  G.glowDot = function (c, x, y, r, col, blur, dpr) {
    var q = G.qBlur(blur), rp = Math.max(1, Math.round(r * dpr * 2) / 2), key = col + '|' + q + '|' + rp, s = dots[key];
    if (!s) {
      var pad = Math.ceil(q * 1.6 + 3), n = Math.ceil(rp * 2) + 2 * pad, cv = document.createElement('canvas'); cv.width = cv.height = n;
      var k = cv.getContext('2d'); k.shadowColor = col; k.shadowBlur = q; k.fillStyle = col; k.beginPath(); k.arc(n / 2, n / 2, rp, 0, 7); k.fill();
      s = dots[key] = cv;
    }
    c.drawImage(s, x - s.width / 2 / dpr, y - s.height / 2 / dpr, s.width / dpr, s.height / dpr);
  };
  /* pasa a unidades del icono, con el recuadro en su sitio del rótulo */
  G.boxTf = function (c, S) { c.translate(S.left, S.cy); c.scale(S.u, S.u); c.translate(-22, -54); };
  /* una letra en su sitio; o = {dx, dy, rot, sx, sy, a, fill, stroke, lw, dash} */
  G.letter = function (c, S, i, o) {
    o = o || {};
    c.save();
    c.font = G.FONT(S.fs); c.textAlign = 'center'; c.textBaseline = 'alphabetic';
    if (o.a !== undefined) c.globalAlpha *= o.a;
    c.translate(S.cxs[i] + (o.dx || 0), S.base + (o.dy || 0));
    if (o.rot) c.rotate(o.rot);
    c.scale(S.SX * (o.sx === undefined ? 1 : o.sx), o.sy === undefined ? 1 : o.sy);
    if (o.py) c.translate(0, o.py);
    /* OPTIMIZACIÓN: si la letra lleva resplandor/sombra, no se difumina en cada fotograma: el halo se pinta una vez
       en un lienzo pequeño y luego solo se estampa debajo de la letra */
    var sb = c.shadowBlur;
    var solid = o.fill !== null && !o.stroke && !(o.fill && o.fill.indexOf('rgba') === 0), line = o.fill === null && o.stroke && !o.dash;
    if (sb > 1.5 && S.dpr && (solid || line)) {
      var gs = G.letterGlow(S, i, G.qBlur(sb), G.qCol(c.shadowColor), c.shadowOffsetX, c.shadowOffsetY, line ? [o.stroke, o.lw || 2] : null), d = S.dpr;
      c.save(); c.shadowColor = 'transparent'; c.scale(1 / S.SX, 1); c.drawImage(gs.cv, -gs.ax / d, -gs.ay / d, gs.cv.width / d, gs.cv.height / d); c.restore();
      c.shadowColor = 'transparent';
    }
    if (o.fill !== null) { c.fillStyle = o.fill || '#f1f1f1'; c.fillText(G.WORD[i], 0, 0); }
    if (o.stroke) { c.strokeStyle = o.stroke; c.lineWidth = o.lw || 2; c.lineJoin = 'round'; if (o.dash) { c.setLineDash(o.dash); c.lineDashOffset = o.dashOff || 0; } G.strokeClean(c, G.WORD[i], 0, 0); }
    c.restore();
  };
  /* el rótulo entero, quieto */
  G.lockup = function (c, S, ink, o) {
    c.save(); G.boxTf(c, S); G.drawLogo(c, o || {}); c.restore();
    for (var i = 0; i < G.WORD.length; i++) G.letter(c, S, i, { fill: ink });
  };
  /* el rótulo en un lienzo aparte (para trocearlo en píxeles, máscaras, etc.) */
  G.lockCanvas = function (e, S, ink, o) {
    var cv = document.createElement('canvas'); cv.width = e.c2.width; cv.height = e.c2.height;
    var c = cv.getContext('2d'); c.scale(e.dpr, e.dpr); G.lockup(c, S, ink, o);
    return cv;
  };
  G.damp = function (t, t0, len, freq, pow) { if (t < t0 || t > t0 + len) return 0; var q = (t - t0) / len; return Math.cos(q * freq) * Math.pow(1 - q, pow || 2.2); };
  /* nota corta tipo «pluck» */
  G.pluck = function (ac, o, t, f, vol, dur, type) { G.tone(ac, o, t, dur || .3, type || 'triangle', f, f, vol, .003); G.tone(ac, o, t, (dur || .3) * .5, 'sine', f * 2, f * 2, vol * .4, .003); };
})();

/* Piezas comunes de las propuestas «de juguete»: fondo blanco infinito, sombras blandas, confeti y ruidos infantiles */
(function () {
  var G = window.G;
  G.KC = ['#2aa7ff', '#ffc928', '#5fd13d', '#ff8a1f', '#a45cff', '#19c9c0', '#ff5fa2'];
  G.INK = '#16161a';
  /* fondo: blanco, con una sombra amplísima y muy suave donde estaría el suelo (da sensación de espacio sin fin) */
  G.kBg = function (c, W, H, S) {
    c.fillStyle = '#fff'; c.fillRect(0, 0, W, H);
    var fy = S.floor + 34 * S.u, g = c.createRadialGradient(W / 2, fy, 0, W / 2, fy, 300 * S.u);
    g.addColorStop(0, 'rgba(120,140,170,.10)'); g.addColorStop(1, 'rgba(120,140,170,0)');
    c.save(); c.translate(0, fy); c.scale(1, .32); c.translate(0, -fy); c.fillStyle = g; c.fillRect(-W, fy - 400 * S.u, W * 3, 800 * S.u); c.restore();
  };
  /* sombra blanda en el suelo */
  var shSpr = null;
  G.kShadow = function (c, x, y, rx, a) {
    if (rx <= 0 || a <= 0) return;
    if (!shSpr) {                                           /* la mancha se pinta una vez y luego solo se estampa (mucho más barato) */
      shSpr = document.createElement('canvas'); shSpr.width = shSpr.height = 128;
      var sc = shSpr.getContext('2d'), g = sc.createRadialGradient(64, 64, 0, 64, 64, 64); g.addColorStop(0, 'rgba(40,50,70,.26)'); g.addColorStop(1, 'rgba(40,50,70,0)');
      sc.fillStyle = g; sc.fillRect(0, 0, 128, 128);
    }
    var ga = c.globalAlpha; c.globalAlpha = ga * Math.min(1, a);
    c.drawImage(shSpr, x - rx, y - rx * .2, rx * 2, rx * .4);
    c.globalAlpha = ga;
  };
  /* aclarar / oscurecer un color #rrggbb */
  G.shade = function (hex, k) {
    var n = parseInt(hex.slice(1), 16), r = n >> 16, g = (n >> 8) & 255, b = n & 255, f = function (v) { return Math.round(k > 0 ? v + (255 - v) * k : v * (1 + k)); };
    return 'rgb(' + f(r) + ',' + f(g) + ',' + f(b) + ')';
  };
  /* bola de juguete con brillo */
  G.kBall = function (c, x, y, r, col, sx, sy) {
    c.save(); c.translate(x, y); c.scale(sx || 1, sy || 1);
    var g = c.createRadialGradient(-r * .35, -r * .4, r * .1, 0, 0, r); g.addColorStop(0, G.shade(col, .55)); g.addColorStop(.55, col); g.addColorStop(1, G.shade(col, -.22));
    c.fillStyle = g; c.beginPath(); c.arc(0, 0, r, 0, 7); c.fill();
    c.fillStyle = 'rgba(255,255,255,.75)'; c.beginPath(); c.ellipse(-r * .38, -r * .45, r * .22, r * .13, -.6, 0, 7); c.fill();
    c.restore();
  };
  /* estrella de cinco puntas */
  G.kStar = function (c, x, y, r, col, rot) {
    c.save(); c.translate(x, y); c.rotate(rot || 0); c.fillStyle = col; c.beginPath();
    for (var k = 0; k < 10; k++) { var a = -Math.PI / 2 + k * Math.PI / 5, rr = k % 2 ? r * .46 : r; c.lineTo(Math.cos(a) * rr, Math.sin(a) * rr); }
    c.closePath(); c.fill(); c.restore();
  };
  /* confeti que cae desde arriba y se queda en el suelo; ps = lista creada con G.kConfMake */
  G.kConfMake = function (n, S, W, seed, t0, spread) {
    var r = G.rng(seed), ps = [];
    for (var k = 0; k < n; k++) ps.push({ x: W / 2 + (r() - .5) * (S.total + 150 * S.u), t: t0 + r() * (spread || .9), v: (95 + r() * 80) * S.u, w: (2.2 + r() * 3.2) * S.u, col: G.KC[k % 7], rot: r() * 6, vr: (r() - .5) * 14, ph: r() * 6, fy: S.floor + (4 + r() * 34) * S.u, kind: k % 3, sw: (6 + r() * 12) * S.u });
    return ps;
  };
  G.kConf = function (c, ps, t, S, fade) {
    for (var k = 0; k < ps.length; k++) {
      var p = ps[k], q = t - p.t;
      if (q <= 0) continue;
      var y0 = -20, y = y0 + p.v * q + 60 * S.u * q * q, landed = y >= p.fy;
      if (landed) y = p.fy;
      var x = p.x + (landed ? 0 : Math.sin(q * 3 + p.ph) * p.sw);
      c.save(); c.globalAlpha = (fade === undefined ? 1 : fade);
      if (landed) G.kShadow(c, x, y + p.w * .4, p.w * 1.6, .5);
      c.translate(x, y); c.rotate(landed ? p.rot : p.rot + p.vr * q); if (!landed) c.scale(1, Math.cos(q * 9 + p.ph)); else c.scale(1, .45);
      c.fillStyle = p.col;
      if (p.kind === 0) { c.beginPath(); c.arc(0, 0, p.w * .6, 0, 7); c.fill(); }
      else if (p.kind === 1) c.fillRect(-p.w * .7, -p.w * .35, p.w * 1.4, p.w * .7);
      else { c.restore(); c.save(); c.globalAlpha = (fade === undefined ? 1 : fade); G.kStar(c, x, y, p.w * .9, p.col, landed ? p.rot : p.rot + p.vr * q); }
      c.restore();
    }
  };
  /* final común: el blanco pasa al negro de la app y el rótulo queda en blanco */
  G.kFinish = function (c, e, S, end) {
    if (end <= 0) return;
    c.fillStyle = (G.LIGHT ? 'rgba(242,242,242,' : 'rgba(15,15,15,') + end + ')'; c.fillRect(0, 0, e.W, e.H);
    c.save(); c.globalAlpha = end; G.lockup(c, S, G.LIGHT ? '#0f0f0f' : '#f1f1f1'); c.restore();
  };

  /* ---------- ruidos infantiles ---------- */
  /* xilófono de juguete */
  G.xylo = function (ac, o, t, f, v) { G.tone(ac, o, t, .45, 'sine', f, f, v, .002); G.tone(ac, o, t, .12, 'sine', f * 4, f * 4, v * .35, .002); G.tone(ac, o, t, .05, 'triangle', f * 9.2, f * 9.2, v * .12, .001); };
  /* «pop» de burbuja */
  G.pop = function (ac, o, t, v, f) { G.tone(ac, o, t, .07, 'sine', (f || 380), (f || 380) * 3.2, v, .002); G.noise(ac, o, t, .012, 'highpass', 2500, 2500, v * .5, .001); };
  /* «boing» de muelle: tono que tiembla y se apaga */
  G.boing = function (ac, o, t, f, v, dur) {
    dur = dur || .45;
    var os = ac.createOscillator(), lf = ac.createOscillator(), lg = ac.createGain(), g = ac.createGain();
    os.type = 'sine'; os.frequency.setValueAtTime(f, t); os.frequency.exponentialRampToValueAtTime(f * .55, t + dur);
    lf.frequency.setValueAtTime(26, t); lf.frequency.linearRampToValueAtTime(11, t + dur); lg.gain.setValueAtTime(f * .22, t); lg.gain.linearRampToValueAtTime(0, t + dur);
    lf.connect(lg); lg.connect(os.frequency); G.env(g, t, .004, v, 0, dur); os.connect(g); g.connect(o);
    os.start(t); lf.start(t); os.stop(t + dur + .05); lf.stop(t + dur + .05);
  };
  /* juguete de goma que pita: sube y baja */
  G.squeak = function (ac, o, t, f, v, dur) {
    dur = dur || .16;
    var os = ac.createOscillator(), g = ac.createGain(), bp = ac.createBiquadFilter();
    os.type = 'sawtooth'; os.frequency.setValueAtTime(f, t); os.frequency.exponentialRampToValueAtTime(f * 1.7, t + dur * .45); os.frequency.exponentialRampToValueAtTime(f * 1.1, t + dur);
    bp.type = 'bandpass'; bp.frequency.value = f * 2.2; bp.Q.value = 3;
    G.env(g, t, .008, v, dur * .5, dur * .5); os.connect(bp); bp.connect(g); g.connect(o); os.start(t); os.stop(t + dur + .1);
  };
  /* flauta de émbolo: desliza de un tono a otro */
  G.slide = function (ac, o, t, dur, f0, f1, v) {
    var os = ac.createOscillator(), lf = ac.createOscillator(), lg = ac.createGain(), g = ac.createGain();
    os.type = 'sine'; os.frequency.setValueAtTime(f0, t); os.frequency.exponentialRampToValueAtTime(f1, t + dur);
    lf.frequency.value = 7; lg.gain.value = 9; lf.connect(lg); lg.connect(os.frequency);
    G.env(g, t, .03, v, dur * .7, dur * .3); os.connect(g); g.connect(o); os.start(t); lf.start(t); os.stop(t + dur + .1); lf.stop(t + dur + .1);
    G.noise(ac, o, t, dur, 'bandpass', f0 * 2, f1 * 2, v * .12, .03, 6);
  };
  /* matasuegras / trompetilla de fiesta */
  G.horn = function (ac, o, t, f, v, dur) {
    dur = dur || .5;
    var os = ac.createOscillator(), g = ac.createGain(), bp = ac.createBiquadFilter(), lf = ac.createOscillator(), lg = ac.createGain();
    os.type = 'sawtooth'; os.frequency.setValueAtTime(f * .8, t); os.frequency.exponentialRampToValueAtTime(f, t + .06);
    lf.frequency.value = 5.5; lg.gain.value = f * .012; lf.connect(lg); lg.connect(os.frequency);
    bp.type = 'bandpass'; bp.frequency.value = f * 3; bp.Q.value = 1.4;
    G.env(g, t, .02, v, dur * .75, dur * .25); os.connect(bp); bp.connect(g); g.connect(o); os.start(t); lf.start(t); os.stop(t + dur + .1); lf.stop(t + dur + .1);
  };
  /* sonajero */
  G.rattle = function (ac, o, t, dur, v) { for (var k = 0; k < dur / .045; k++) G.noise(ac, o, t + k * .045, .03, 'bandpass', 5200, 4200, v * (k % 2 ? .6 : 1), .002, 2); };
  /* risita de juguete: pitidos cortos que bajan */
  G.giggle = function (ac, o, t, f, v, n) { for (var k = 0; k < (n || 5); k++) G.squeak(ac, o, t + k * .085, f * Math.pow(.93, k) * (k % 2 ? 1.08 : 1), v * (1 - k * .1), .07); };
})();

/* Piezas comunes de la tanda de 10 propuestas */
(function () {
  var G = window.G;
  /* recuadro en su sitio con bandera que brota a partir de flagT; o = {grow, sq, flagT, glow, glowCol, box:false para no pintar el recuadro} */
  G.boxFlag = function (c, S, t, o) {
    o = o || {};
    var grow = o.grow === undefined ? 1 : o.grow, sq = o.sq || 0, fT = o.flagT === undefined ? -1 : o.flagT;
    if (grow <= 0) return;
    c.save();
    c.translate(S.bx, S.floor); c.scale(grow * (1 + sq * .5), grow * (1 - sq)); c.translate(-S.bx, -S.floor);
    G.boxTf(c, S);
    if (o.glow && o.box !== false && o.glow * S.u > 1.5) {       /* halo del recuadro: estampado, no difuminado cada vez */
      var bg = G.boxGlow(S, G.qBlur(o.glow * S.u), G.qCol(o.glowCol || 'rgba(255,30,30,.85)'), o.boxColor);
      c.drawImage(bg.cv, bg.x, bg.y, bg.w, bg.h);
    }
    if (o.box !== false) G.drawLogo(c, { pole: false, flag: false, skull: false, boxColor: o.boxColor });
    c.shadowBlur = 0;
    if (fT >= 0 && t >= fT) {
      var pp = G.eOut(G.prog(t, fT, fT + .22)), tp = 76.5 - (76.5 - 42.3) * pp;
      c.save(); c.beginPath(); c.rect(44, tp, 6, 77 - tp); c.clip(); G.drawLogo(c, { box: false, flag: false, skull: false }); c.restore();
      var pf = G.prog(t, fT + .1, fT + .52);
      if (pf > 0) {
        var wob = .2 * G.damp(t, fT + .3, 1, 16, 1.6);
        c.save(); c.translate(47.8, 54.15); c.scale(Math.max(.001, G.back(pf, 2.7)) * (1 + wob), (.5 + .5 * G.eOut(pf)) * (1 - wob * .6)); c.transform(1, wob * .5, 0, 1, 0, 0); c.translate(-47.8, -54.15);
        G.drawLogo(c, { box: false, pole: false, skull: false }); c.globalAlpha *= G.clamp(pf * 3); G.drawLogo(c, { box: false, pole: false, flag: false });
        c.restore();
      }
    }
    c.restore();
  };
  var vgC = null;
  G.vignette = function (c, W, H, a) {
    if (a <= 0) return;
    if (!vgC || vgC._w !== W || vgC._h !== H) {              /* el oscurecido de los bordes se pinta una vez, pequeño, y se estira */
      vgC = document.createElement('canvas'); vgC.width = Math.ceil(W / 3); vgC.height = Math.ceil(H / 3); vgC._w = W; vgC._h = H;
      var x = vgC.getContext('2d'); x.scale(vgC.width / W, vgC.height / H);
      var vg = x.createRadialGradient(W / 2, H / 2, Math.min(W, H) * .3, W / 2, H / 2, Math.max(W, H) * .78); vg.addColorStop(0, 'rgba(0,0,0,0)'); vg.addColorStop(1, 'rgba(0,0,0,1)');
      x.fillStyle = vg; x.fillRect(0, 0, W, H);
    }
    var ga = c.globalAlpha; c.globalAlpha = ga * Math.min(1, a); c.drawImage(vgC, 0, 0, W, H); c.globalAlpha = ga;
  };
  /* final común: todo pasa al negro de la app con el rótulo en blanco */
  G.toApp = function (c, e, S, end) {
    if (end <= 0) return;
    c.save(); c.setTransform(e.dpr, 0, 0, e.dpr, 0, 0); c.globalAlpha = 1; c.globalCompositeOperation = 'source-over'; c.shadowBlur = 0;
    c.fillStyle = (G.LIGHT ? 'rgba(242,242,242,' : 'rgba(15,15,15,') + end + ')'; c.fillRect(0, 0, e.W, e.H);
    c.globalAlpha = end; G.lockup(c, S, G.LIGHT ? '#0f0f0f' : '#f1f1f1'); c.restore();
  };
  /* chispas: lista con G.sparksMake y pintado con gravedad */
  G.sparksMake = function (n, seed, vmin, vmax, up) {
    var r = G.rng(seed), ps = [];
    for (var k = 0; k < n; k++) ps.push({ a: up ? -Math.PI * (.1 + r() * .8) : r() * 6.283, v: vmin + r() * (vmax - vmin), s: .6 + r() * 1.2, l: .35 + r() * .5, c: r() });
    return ps;
  };
  G.sparks = function (c, ps, x, y, q, u, cols, grav) {
    if (q <= 0) return;
    for (var k = 0; k < ps.length; k++) {
      var p = ps[k], f = q / p.l;
      if (f >= 1) continue;
      var d = p.v * u * q, px = x + Math.cos(p.a) * d, py = y + Math.sin(p.a) * d + (grav || 260) * u * q * q;
      var d0 = p.v * u * Math.max(0, q - .035), px0 = x + Math.cos(p.a) * d0, py0 = y + Math.sin(p.a) * d0 + (grav || 260) * u * Math.pow(Math.max(0, q - .035), 2);
      c.globalAlpha = 1 - f; c.strokeStyle = cols[Math.floor(p.c * cols.length)]; c.lineWidth = p.s * u; c.lineCap = 'round';
      c.beginPath(); c.moveTo(px0, py0); c.lineTo(px, py); c.stroke();
    }
    c.globalAlpha = 1;
  };
})();

/* 8 · GLOBOS — sobre blanco: el recuadro rojo se hincha a soplidos como un globo; siete globos de colores suben
   trayendo cada letra colgada de su hilo y se quedan flotando; van explotando uno a uno («¡pum!») y cada letra cae
   en su sitio con un botecito; bandera, trompetilla y confeti */
(function () {
  var A = { name: 'Globos', dur: 5.6, three: false, midAt: .8, bg: '#fff' };
  var S, P, NL = 7;
  var PUFF = [.15, .45, .75], R0 = .55, RSTEP = .1, RISE = .95, POP0 = 2.05, PSTEP = .17, FLAG = POP0 + PSTEP * 6 + .45, END0 = 5, END1 = 5.4;
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    P = { conf: G.kConfMake(60, S, e.W, 31, FLAG + .1, 1), bits: G.sparksMake(NL * 9, 4, 40, 150) };
  };
  function popT(i) { return POP0 + i * PSTEP; }
  function balloon(c, x, y, r, col, sq) {
    c.save(); c.translate(x, y); c.scale(1 + sq, 1 - sq);
    var g = c.createRadialGradient(-r * .35, -r * .45, r * .1, 0, 0, r * 1.15); g.addColorStop(0, G.shade(col, .6)); g.addColorStop(.5, col); g.addColorStop(1, G.shade(col, -.25));
    c.fillStyle = g; c.beginPath(); c.ellipse(0, 0, r * .86, r, 0, 0, 7); c.fill();
    c.fillStyle = G.shade(col, -.2); c.beginPath(); c.moveTo(-r * .12, r * .98); c.lineTo(r * .12, r * .98); c.lineTo(0, r * 1.14); c.closePath(); c.fill();
    c.fillStyle = 'rgba(255,255,255,.7)'; c.beginPath(); c.ellipse(-r * .36, -r * .46, r * .16, r * .26, -.5, 0, 7); c.fill();
    c.restore();
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, i, k;
    var end = G.smooth(G.prog(t, END0, END1));
    G.kBg(c, W, H, S);
    /* recuadro: se hincha en tres soplidos */
    var gr = 0; for (k = 0; k < 3; k++) gr += (k === 0 ? .4 : .3) * G.elastic(G.prog(t, PUFF[k], PUFF[k] + .45));
    var wob = 0; for (k = 0; k < 3; k++) wob += .1 * G.damp(t, PUFF[k], .35, 16, 2);
    wob += .14 * G.damp(t, FLAG - .02, .5, 14, 2);
    if (gr > 0) {
      G.kShadow(c, S.bx, S.floor + 5 * u, 44 * u * Math.min(1, gr), 1);
      G.boxFlag(c, S, t, { grow: Math.min(1.0, gr), sq: -wob, flagT: FLAG });
      c.save(); c.translate(S.bx, S.floor); c.scale(Math.min(1, gr) * (1 - wob * .5), Math.min(1, gr) * (1 + wob)); c.translate(-S.bx, -S.floor); G.boxTf(c, S);
      c.fillStyle = 'rgba(255,255,255,.5)'; c.beginPath(); c.ellipse(32, 39, 6, 2.6, -.3, 0, 7); c.fill();          /* brillo de globo */
      c.restore();
      if (t < PUFF[2] + .5) for (k = 0; k < 3; k++) { var pq = G.prog(t, PUFF[k], PUFF[k] + .3); if (pq > 0 && pq < 1) { c.strokeStyle = 'rgba(120,140,170,' + (.5 * (1 - pq)) + ')'; c.lineWidth = u; for (var j = 0; j < 3; j++) { c.beginPath(); c.moveTo(S.left - (6 + 14 * pq) * u, S.cy + (j - 1) * 6 * u); c.lineTo(S.left - (14 + 22 * pq) * u, S.cy + (j - 1) * 9 * u); c.stroke(); } } }
    }
    /* globos con su letra colgando */
    for (i = 0; i < NL; i++) {
      var r0 = R0 + i * RSTEP, pt = popT(i), col = G.KC[i], R = 13 * u;
      if (t < r0) continue;
      var rp = G.eOut(G.prog(t, r0, r0 + RISE)), hang = 9 * u, popped = t >= pt;
      var bob = Math.sin(t * 2.4 + i * 1.3) * 2 * u * rp, swing = Math.sin(t * 1.8 + i) * .05 * rp;
      var ly = popped ? 0 : -hang - bob + (1 - rp) * (H - S.base + 80 * u);               /* cuánto está la letra por encima de su sitio */
      var fall = popped ? G.prog(t, pt, pt + .16) : 0, dy = popped ? -hang * (1 - fall * fall) : ly;
      var bx = S.cxs[i] + Math.sin(t * 1.5 + i * 2) * 3 * u * rp, by = S.top + dy - 34 * u;
      G.kShadow(c, S.cxs[i], S.floor + 5 * u, S.ws[i] * .85 * (popped ? 1 : .55 * rp), popped ? .9 : .5 * rp);
      if (!popped) {
        c.strokeStyle = '#9aa3b2'; c.lineWidth = .8 * u; c.beginPath(); c.moveTo(bx, by + R * 1.14); c.quadraticCurveTo(bx + Math.sin(t * 3 + i) * 4 * u, (by + R + S.top + dy) / 2, S.cxs[i], S.top + dy + 2 * u); c.stroke();
        balloon(c, bx, by, R, col, .05 * Math.sin(t * 5 + i));
      }
      var sq = popped ? .3 * G.damp(t, pt + .16, .35, 16, 2) : 0;
      G.letter(c, S, i, { dy: dy, rot: popped ? 0 : swing, fill: G.INK, sy: 1 - sq, sx: 1 + sq * .6 });
      if (popped) {                                         /* ¡pum!: trocitos de globo y estrella */
        var q = t - pt;
        G.sparks(c, P.bits.slice(i * 9, i * 9 + 9), bx, S.top - hang - 34 * u, q, u, [col, G.shade(col, .4)], 240);
        if (q < .14) { c.globalAlpha = 1 - q / .14; G.kStar(c, bx, S.top - hang - 34 * u, R * (1 + 4 * q), '#ffffff', i); c.strokeStyle = col; c.lineWidth = 2 * u; c.beginPath(); c.arc(bx, S.top - hang - 34 * u, R * (1 + 5 * q), 0, 7); c.stroke(); c.globalAlpha = 1; }
      }
    }
    G.kConf(c, P.conf, t, S);
    G.kFinish(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.1, .12); rv.output.connect(out); var o = rv.input, i, r = G.rng(9);
    /* soplidos: aire y goma que se estira, cada vez más agudo */
    PUFF.forEach(function (p, k) { G.noise(ac, o, t0 + p, .28, 'bandpass', 700 + k * 250, 1800 + k * 400, .14, .2, 1.2); G.tone(ac, o, t0 + p, .28, 'sine', 180 + k * 70, 300 + k * 110, .09, .2); G.squeak(ac, o, t0 + p + .2, 500 + k * 160, .035, .12); G.boing(ac, o, t0 + p + .26, 220 + k * 40, .08, .3); });
    /* los globos suben */
    for (i = 0; i < NL; i++) { G.slide(ac, o, t0 + R0 + i * RSTEP, RISE * .7, 380 + i * 40, 760 + i * 60, .022); if (i % 2) G.squeak(ac, o, t0 + R0 + i * RSTEP + .5, 1200 + i * 60, .02, .08); }
    [130.81, 196, 164.81, 196].forEach(function (f, k) { G.tone(ac, o, t0 + R0 + k * .28, .26, 'sine', f, f, .1, .01); });
    /* ¡pum! y la letra cae: xilófono */
    var SC = [523.25, 587.33, 659.25, 783.99, 880, 1046.5, 1174.66];
    for (i = 0; i < NL; i++) {
      var pt = t0 + POP0 + i * PSTEP;
      G.noise(ac, o, pt, .07, 'highpass', 1200, 4000, .45, .001); G.tone(ac, o, pt, .08, 'sine', 420, 110, .4, .001);
      G.xylo(ac, o, pt + .16, SC[i], .2); G.tone(ac, o, pt + .16, .08, 'sine', 170, 100, .16, .003);
      G.tone(ac, o, pt, PSTEP * .9, 'sine', i % 2 ? 196 : 130.81, i % 2 ? 196 : 130.81, .1, .008);
    }
    /* bandera: trompetilla, acorde, risita y sonajero */
    G.boing(ac, o, t0 + FLAG - .02, 240, .14, .45);
    G.horn(ac, o, t0 + FLAG + .08, 523.25, .1, .5);
    [523.25, 659.25, 783.99, 1046.5, 1318.5].forEach(function (f, k) { G.xylo(ac, o, t0 + FLAG + .12 + k * .055, f, .14); });
    [130.81, 196, 261.63].forEach(function (f) { G.tone(ac, o, t0 + FLAG + .12, 1.7, 'sine', f, f, .08, .03); });
    G.giggle(ac, o, t0 + FLAG + .5, 1300, .05, 5);
    G.rattle(ac, o, t0 + FLAG + .3, .7, .03);
    for (i = 0; i < 9; i++) G.tone(ac, o, t0 + FLAG + .5 + r() * 1.1, .2, 'sine', 1800 + r() * 2200, 1800 + r() * 2200, .02, .002);
  };
  G.anims[16] = A;
})();
