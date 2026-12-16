/* 10 · (piezas comunes + animación) */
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

/* 1 · CATALEJO — todo negro salvo el círculo de un catalejo que barre el mar de noche buscando algo; pasa de largo
   la luna, encuentra el recuadro rojo en el horizonte, enfoca (la imagen doble se junta) y el círculo se abre hasta
   llenar la pantalla; las letras salen del agua y se iza la bandera */
(function () {
  var A = { name: 'Catalejo', dur: 5.3, three: false, midAt: .8 };
  var S, P, NL = 7;
  var IN = .35, PAN0 = .4, PAN1 = 1.75, FOC1 = 2.25, OPEN1 = 2.95, L0 = 2.75, LSTEP = .1, FLAG = 3.2, END0 = 4.7, END1 = 5.1;
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var r = G.rng(8), k;
    P = { stars: [], hz: S.floor + 3 * S.u, R: 62 * S.u, spl: G.sparksMake(40, 3, 30, 90, true) };
    for (k = 0; k < 110; k++) P.stars.push({ x: r() * e.W, y: r() * (S.floor - 20 * S.u), r: (.3 + r() * 1) * S.u * .8, ph: r() * 6, sp: 1 + r() * 3 });
    P.moon = { x: e.W * .3, y: S.cy - 78 * S.u };
  };
  function lens(t) {                                        /* centro del catalejo: entra por arriba a la derecha, pasa por la luna y baja al recuadro */
    var u = S.u, p = G.eIO(G.prog(t, PAN0, PAN1)), q = 1 - p;
    var x0 = S.W * .8, y0 = S.cy - 96 * u, mx = P.moon.x - 30 * u, my = P.moon.y - 34 * u;
    var x = q * q * x0 + 2 * q * p * mx + p * p * S.bx, y = q * q * y0 + 2 * q * p * my + p * p * S.cy, wob = 1 - G.prog(t, PAN1, FOC1);
    return [x + Math.sin(t * 3.1) * 2.4 * u * wob, y + Math.sin(t * 5) * 2.6 * u * wob];
  }
  function world(c, t, e, dx, lit) {
    var W = e.W, H = e.H, u = S.u, k;
    var g = c.createLinearGradient(0, 0, 0, P.hz); g.addColorStop(0, '#04071a'); g.addColorStop(1, '#16255a');
    c.fillStyle = g; c.fillRect(0, 0, W, P.hz);
    for (k = 0; !G.INV && k < P.stars.length; k++) { var s = P.stars[k]; c.globalAlpha = .3 + .7 * Math.abs(Math.sin(t * s.sp + s.ph)); c.fillStyle = '#fff'; c.beginPath(); c.arc(s.x, s.y, s.r, 0, 7); c.fill(); }
    c.globalAlpha = 1;
    var mg = c.createRadialGradient(P.moon.x, P.moon.y, 0, P.moon.x, P.moon.y, 46 * u); mg.addColorStop(0, G.k(G.INV ? 'rgba(255,214,80,.75)' : 'rgba(255,244,214,.5)')); mg.addColorStop(1, G.k(G.INV ? 'rgba(255,214,80,0)' : 'rgba(255,244,214,0)'));
    c.fillStyle = mg; c.beginPath(); c.arc(P.moon.x, P.moon.y, 46 * u, 0, 7); c.fill();
    c.fillStyle = G.k(G.INV ? '#ffd03a' : '#fff3d6'); c.beginPath(); c.arc(P.moon.x, P.moon.y, 13 * u, 0, 7); c.fill();
    c.fillStyle = G.INV ? 'rgba(0,0,0,0)' : 'rgba(190,170,130,.5)'; c.beginPath(); c.arc(P.moon.x - 4 * u, P.moon.y - 3 * u, 2.6 * u, 0, 7); c.arc(P.moon.x + 4 * u, P.moon.y + 4 * u, 1.8 * u, 0, 7); c.fill();
    /* mar */
    var sg = c.createLinearGradient(0, P.hz, 0, H); sg.addColorStop(0, '#0d1b46'); sg.addColorStop(1, '#03050f');
    c.fillStyle = sg; c.fillRect(0, P.hz, W, H - P.hz);
    for (k = 0; k < 9; k++) {
      c.strokeStyle = 'rgba(150,180,255,' + (.28 - k * .026) + ')'; c.lineWidth = (1 + k * .12) * u; c.beginPath();
      for (var x = -10; x <= W + 10; x += 8) { var y = P.hz + (3 + k * k * 1.6) * u + Math.sin(x * (.03 - k * .002) + t * (1.8 - k * .15) + k * 1.7) * (1.2 + k * .3) * u; x === -10 ? c.moveTo(x, y) : c.lineTo(x, y); }
      c.stroke();
    }
    /* el recuadro en el horizonte, con su estela de luz en el agua */
    c.save(); c.translate(dx, 0);
    c.globalAlpha = lit;
    var rg = c.createLinearGradient(0, P.hz, 0, P.hz + 60 * u); rg.addColorStop(0, 'rgba(255,40,40,.55)'); rg.addColorStop(1, 'rgba(255,40,40,0)');
    c.fillStyle = rg; c.beginPath(); c.moveTo(S.left + 4 * u, P.hz); c.lineTo(S.left + 60 * u, P.hz); c.lineTo(S.left + 52 * u + Math.sin(t * 3) * 3 * u, P.hz + 60 * u); c.lineTo(S.left + 12 * u + Math.sin(t * 3 + 1) * 3 * u, P.hz + 60 * u); c.closePath(); c.fill();
    G.boxFlag(c, S, t, { flagT: FLAG, glow: 18 + 14 * G.prog(t, PAN1, FOC1) });
    c.restore();
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, i;
    c.fillStyle = '#000'; c.fillRect(0, 0, W, H);
    var lp = lens(t), open = G.eIO(G.prog(t, FOC1, OPEN1)), R = P.R * G.back(G.prog(t, 0, IN), 1.6) * (1 + .1 * G.damp(t, PAN1 + .4, .4, 10, 2)) + S.diag * 1.05 * open;
    var foc = 1 - G.eOut(G.prog(t, PAN1 + .05, FOC1 - .08)), blurX = 9 * u * foc * (t >= PAN1 ? 1 : 1);
    var cx = G.lerp(lp[0], W / 2, open), cy = G.lerp(lp[1], H / 2, open);
    c.save(); c.beginPath(); c.arc(cx, cy, R, 0, 7); c.clip();
    var zoom = 1 + .1 * (1 - open) * G.prog(t, PAN1, FOC1);
    c.translate(S.bx, S.cy); c.scale(zoom, zoom); c.translate(-S.bx, -S.cy);
    world(c, t, e, -blurX, 1);
    if (blurX > .3) { c.globalAlpha = .5; world(c, t, e, blurX, 1); c.globalAlpha = 1; }                 /* imagen doble hasta que enfoca */
    /* letras: salen del agua, chorreando */
    for (i = 0; i < NL; i++) {
      var lt = L0 + i * LSTEP;
      if (t < lt) continue;
      var p = G.prog(t, lt, lt + .5), up = G.back(p, 2);
      c.save(); c.beginPath(); c.rect(0, 0, W, P.hz + 1.5 * u); c.clip();
      c.shadowColor = 'rgba(190,210,255,.6)'; c.shadowBlur = 8 * u;
      G.letter(c, S, i, { dy: (1 - up) * 46 * u + Math.sin(t * 2.6 + i) * .8 * u * (1 - G.prog(t, END0 - .4, END0)), fill: '#f4f6ff' });
      c.restore();
      G.sparks(c, P.spl.slice(i * 5, i * 5 + 5), S.cxs[i], P.hz, t - lt - .05, u, ['#bcd0ff', '#fff'], 300);
      var rq = G.prog(t, lt, lt + .6);
      if (rq < 1) { c.strokeStyle = 'rgba(200,220,255,' + (1 - rq) + ')'; c.lineWidth = u; c.beginPath(); c.ellipse(S.cxs[i], P.hz + 2 * u, (6 + 22 * rq) * u, (1.5 + 4 * rq) * u, 0, 0, 7); c.stroke(); }
    }
    c.restore();
    /* el catalejo: aro de latón, brillo del cristal y retícula */
    if (open < 1) {
      var la = 1 - open;
      c.save(); c.globalAlpha = la;
      var vg = c.createRadialGradient(cx, cy, R * .62, cx, cy, R); vg.addColorStop(0, G.k('rgba(0,0,0,0)')); vg.addColorStop(1, G.k(G.INV ? 'rgba(0,0,0,.3)' : 'rgba(0,0,0,.75)'));
      c.fillStyle = vg; c.beginPath(); c.arc(cx, cy, R, 0, 7); c.fill();
      c.strokeStyle = '#c9a24a'; c.lineWidth = 4.5 * u; c.beginPath(); c.arc(cx, cy, R + 1.5 * u, 0, 7); c.stroke();
      c.strokeStyle = '#6e5420'; c.lineWidth = 1.4 * u; c.beginPath(); c.arc(cx, cy, R + 4.6 * u, 0, 7); c.stroke();
      c.strokeStyle = G.k('rgba(255,255,255,.35)'); c.lineWidth = 2 * u; c.lineCap = 'round'; c.beginPath(); c.arc(cx, cy, R * .86, -2.5, -1.7); c.stroke();
      c.strokeStyle = 'rgba(255,255,255,.3)'; c.lineWidth = .8 * u;
      for (i = 0; i < 4; i++) { var a = i * Math.PI / 2; c.beginPath(); c.moveTo(cx + Math.cos(a) * R * .8, cy + Math.sin(a) * R * .8); c.lineTo(cx + Math.cos(a) * R * .96, cy + Math.sin(a) * R * .96); c.stroke(); }
      c.restore();
    }
    G.toApp(c, e, S, G.smooth(G.prog(t, END0, END1)));
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 2.6, .32); rv.output.connect(out); var o = rv.input, i, r = G.rng(5);
    G.noise(ac, out, t0, 5, 'lowpass', 280, 480, .07, 1);                                   /* el mar */
    for (i = 0; i < 4; i++) G.noise(ac, out, t0 + .3 + i * 1.1, 1, 'lowpass', 500, 180, .05, .5);
    G.pop(ac, o, t0 + .05, .12, 500); G.pop(ac, o, t0 + .16, .1, 650); G.pop(ac, o, t0 + .27, .1, 820);     /* el catalejo se despliega */
    for (i = 0; i < 4; i++) G.tone(ac, o, t0 + .5 + i * .32, .14, 'sawtooth', 64 + i * 3, 58, .02, .05);   /* madera que cruje */
    G.tone(ac, o, t0 + PAN0, PAN1 - PAN0, 'sine', 220, 330, .03, .6);
    G.bell(ac, o, t0 + PAN0 + (PAN1 - PAN0) * .42, 1318.5, .03, 1.4);                         /* la luna */
    /* enfoque: dos notas desafinadas que se van juntando hasta ser una */
    [[392, 349], [392, 440]].forEach(function (f) { var g = G.tone(ac, o, t0 + PAN1, FOC1 - PAN1 + .25, 'sine', f[1], f[0], .09, .08); });
    G.pop(ac, o, t0 + FOC1 - .06, .2, 900); G.bell(ac, o, t0 + FOC1 - .05, 784, .08, 1.6);
    /* el círculo se abre */
    G.noise(ac, o, t0 + FOC1, OPEN1 - FOC1 + .2, 'bandpass', 300, 4200, .13, (OPEN1 - FOC1) * .7, 1.3);
    G.tone(ac, o, t0 + FOC1 + .1, 1, 'sine', 98, 49, .4, .03);
    [196, 246.94, 293.66, 392, 587.33].forEach(function (f, k) { G.tone(ac, o, t0 + FOC1 + .15, 2.6, k < 2 ? 'sine' : 'triangle', f, f, .07, .2); });
    /* letras que salen del agua */
    [392, 440, 493.88, 587.33, 659.25, 783.99, 880].forEach(function (f, k) { var lt = t0 + L0 + k * LSTEP; G.tone(ac, o, lt, .12, 'sine', f * .5, f * 1.1, .12, .004); G.pluck(ac, o, lt + .08, f, .1, 1.2, 'sine'); G.noise(ac, o, lt, .2, 'bandpass', 2400, 800, .06, .01, 1.2); });
    G.noise(ac, o, t0 + FLAG + .1, .3, 'bandpass', 700, 3000, .07, .12, 1.5);
    G.bell(ac, o, t0 + FLAG + .2, 1174.66, .08, 2); G.bell(ac, o, t0 + FLAG + .28, 1567.98, .06, 2);
  };
  G.anims[9] = A;
})();
