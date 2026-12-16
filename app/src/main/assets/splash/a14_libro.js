/* 14 · (piezas comunes + animación) */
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

/* 5 · LIBRO DESPLEGABLE — un libro de cartulina se abre y de su pliegue se van levantando las piezas recortadas:
   un sol, olas de papel que se mueven como en un teatrillo, el recuadro rojo, cada letra en su pestaña y la bandera.
   Suena a papel y a caja de música */
(function () {
  var A = { name: 'Libro desplegable', dur: 5.5, three: false, midAt: .8, bg: '#efe4cd' };
  var S, P, NL = 7;
  var OPEN1 = .55, W0 = .55, BOX = 1.15, L0 = 1.45, LSTEP = .13, FLAG = L0 + LSTEP * 6 + .45, STAR = FLAG + .3, END0 = 4.9, END1 = 5.3;
  var INK = '#1b2a4e';
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var r = G.rng(15), k;
    P = { fold: S.floor + 12 * S.u, fib: [], stars: [] };
    for (k = 0; k < 90; k++) P.fib.push([r() * e.W, r() * e.H, (r() - .5) * 14 * S.u, (r() - .5) * 5 * S.u, r()]);
    for (k = 0; k < 9; k++) P.stars.push({ x: S.left + r() * S.total, y: S.cy - (44 + r() * 40) * S.u, s: (3.5 + r() * 4) * S.u, t: STAR + k * .06, c: k % 3 });
  };
  /* pieza que se levanta desde el pliegue: escala vertical con rebote y un pelín de balanceo */
  function up(c, t, t0, x, fn, sway) {
    var p = G.prog(t, t0, t0 + .42); if (p <= 0) return;
    var s = G.back(p, 2.4), sk = .18 * G.damp(t, t0 + .1, .7, 13, 2) + (sway || 0);
    c.save(); c.translate(x, P.fold); c.transform(1, 0, sk, Math.max(.001, s), 0, 0); c.translate(-x, -P.fold);
    fn(p); c.restore();
  }
  function scallop(c, y, h, amp, len, off, col, W) {         /* tira de olas de papel */
    c.fillStyle = 'rgba(40,30,10,.18)'; wave(2.2 * S.u); c.fillStyle = col; wave(0);
    function wave(dy) { c.beginPath(); c.moveTo(-len, P.fold + dy); for (var x = -len * 2 + off; x <= W + len * 2; x += len) { c.lineTo(x, y + dy); c.quadraticCurveTo(x + len / 2, y - amp + dy, x + len, y + dy); } c.lineTo(W + len, P.fold + dy); c.closePath(); c.fill(); }
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, i, k;
    var end = G.smooth(G.prog(t, END0, END1));
    /* mesa de papel crema con fibras */
    c.fillStyle = '#efe4cd'; c.fillRect(0, 0, W, H);
    c.strokeStyle = 'rgba(120,95,50,.12)'; c.lineWidth = .7 * u;
    for (k = 0; k < P.fib.length; k++) { var f = P.fib[k]; c.globalAlpha = .4 + f[4] * .6; c.beginPath(); c.moveTo(f[0], f[1]); c.lineTo(f[0] + f[2], f[1] + f[3]); c.stroke(); }
    c.globalAlpha = 1;
    /* el libro: la hoja de atrás se levanta, la de delante queda tumbada */
    var op = G.eOut(G.prog(t, .05, OPEN1)), bw = Math.min(W * .96, S.total + 60 * u), bx = W / 2 - bw / 2, bh = 128 * u;
    c.fillStyle = 'rgba(60,40,10,.22)'; c.beginPath(); c.roundRect(bx + 3 * u, P.fold - 2 * u, bw, 58 * u, 5 * u); c.fill();
    c.fillStyle = '#d9c9a6'; c.beginPath(); c.roundRect(bx, P.fold, bw, 52 * u, [0, 0, 5 * u, 5 * u]); c.fill();
    var pg = c.createLinearGradient(0, P.fold, 0, P.fold + 52 * u); pg.addColorStop(0, 'rgba(0,0,0,.16)'); pg.addColorStop(.3, 'rgba(0,0,0,0)'); c.fillStyle = pg; c.fillRect(bx, P.fold, bw, 52 * u);
    c.save(); c.translate(0, P.fold); c.scale(1, Math.max(.001, op)); c.translate(0, -P.fold);
    c.fillStyle = '#fbf5e6'; c.beginPath(); c.roundRect(bx, P.fold - bh, bw, bh, [5 * u, 5 * u, 0, 0]); c.fill();
    var sg = c.createLinearGradient(0, P.fold - bh, 0, P.fold); sg.addColorStop(0, '#bfe3f7'); sg.addColorStop(1, '#eaf6fd');
    c.fillStyle = sg; c.beginPath(); c.roundRect(bx + 5 * u, P.fold - bh + 5 * u, bw - 10 * u, bh - 5 * u, 3 * u); c.fill();
    c.restore();
    c.fillStyle = 'rgba(90,70,30,.35)'; c.fillRect(bx, P.fold - .6 * u, bw, 1.2 * u);
    if (op < 1) { c.fillStyle = '#b3261e'; c.save(); c.translate(0, P.fold); c.scale(1, 1 - op); c.translate(0, -P.fold); c.beginPath(); c.roundRect(bx, P.fold - bh, bw, bh, 5 * u); c.fill(); c.fillStyle = '#e9c46a'; c.fillRect(bx + 10 * u, P.fold - bh + 10 * u, bw - 20 * u, 2 * u); c.fillRect(bx + 10 * u, P.fold - 12 * u, bw - 20 * u, 2 * u); c.restore(); }

    c.save(); c.beginPath(); c.rect(0, 0, W, P.fold); c.clip();
    /* sol y nubes de cartulina */
    up(c, t, W0, W * .78, function () {
      var sx = W * .78, sy = S.cy - 72 * u, rot = t * .5;
      c.fillStyle = 'rgba(40,30,10,.16)'; c.beginPath(); c.arc(sx + 2 * u, sy + 2.4 * u, 15 * u, 0, 7); c.fill();
      c.fillStyle = '#f6b93b'; for (k = 0; k < 12; k++) { var a = rot + k * Math.PI / 6; c.beginPath(); c.moveTo(sx + Math.cos(a - .12) * 16 * u, sy + Math.sin(a - .12) * 16 * u); c.lineTo(sx + Math.cos(a) * 25 * u, sy + Math.sin(a) * 25 * u); c.lineTo(sx + Math.cos(a + .12) * 16 * u, sy + Math.sin(a + .12) * 16 * u); c.fill(); }
      c.fillStyle = '#ffd866'; c.beginPath(); c.arc(sx, sy, 15 * u, 0, 7); c.fill();
    });
    up(c, t, W0 + .12, W * .24, function () {
      var x = W * .24 + Math.sin(t * .8) * 6 * u, y = S.cy - 70 * u;
      [[2 * u, 2.4 * u, 'rgba(40,30,10,.14)'], [0, 0, '#ffffff']].forEach(function (o) { c.fillStyle = o[2]; c.beginPath(); c.arc(x - 12 * u + o[0], y + o[1], 9 * u, 0, 7); c.arc(x + o[0], y - 5 * u + o[1], 12 * u, 0, 7); c.arc(x + 13 * u + o[0], y + o[1], 8 * u, 0, 7); c.rect(x - 12 * u + o[0], y + o[1], 25 * u, 9 * u); c.fill(); });
    });
    /* olas del fondo (detrás del rótulo) */
    up(c, t, W0 + .2, W / 2, function () { scallop(c, S.floor - 24 * u, 0, 7 * u, 26 * u, Math.sin(t * 1.3) * 16 * u, '#5aa9e6', W); });
    /* recuadro en su pestaña */
    up(c, t, BOX, S.bx, function () {
      c.fillStyle = 'rgba(40,30,10,.22)'; c.save(); c.translate(2.4 * u, 2.8 * u); G.boxTf(c, S); c.fill(G.path('BOX')); c.restore();
      c.save(); G.boxTf(c, S); c.strokeStyle = '#fff'; c.lineWidth = 5; c.lineJoin = 'round'; c.stroke(G.path('BOX')); c.restore();
      G.boxFlag(c, S, t, { flagT: FLAG });
    });
    /* letras recortadas, con su borde blanco de pegatina */
    for (i = 0; i < NL; i++) (function (i) {
      up(c, t, L0 + i * LSTEP, S.cxs[i], function () {
        G.letter(c, S, i, { fill: null, stroke: 'rgba(40,30,10,.2)', lw: 5.5 * u / S.SX, dx: 2 * u, dy: 2.4 * u });
        G.letter(c, S, i, { fill: null, stroke: '#ffffff', lw: 5.5 * u / S.SX });
        G.letter(c, S, i, { fill: INK });
      }, Math.sin(t * 2 + i) * .012);
    })(i);
    /* olas de delante */
    up(c, t, W0 + .32, W / 2, function () { scallop(c, S.floor - 4 * u, 0, 6 * u, 22 * u, -Math.sin(t * 1.6 + 1) * 14 * u, '#3d8bd4', W); });
    up(c, t, W0 + .42, W / 2, function () { scallop(c, S.floor + 5 * u, 0, 5 * u, 18 * u, Math.sin(t * 2 + 2) * 12 * u, '#2a6fb5', W); });
    c.restore();
    /* estrellas de cartulina que saltan */
    for (k = 0; k < P.stars.length; k++) { var st = P.stars[k], sp = G.prog(t, st.t, st.t + .35); if (sp <= 0) continue; var ss = G.back(sp, 3) * (1 + .1 * Math.sin(t * 5 + k)); G.kStar(c, st.x + 1.5 * u, st.y + 1.8 * u, st.s * ss, 'rgba(40,30,10,.18)', k + Math.sin(t * 2 + k) * .2); G.kStar(c, st.x, st.y, st.s * ss, ['#f6b93b', '#e63946', '#ffffff'][st.c], k + Math.sin(t * 2 + k) * .2); }
    G.toApp(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.6, .2); rv.output.connect(out); var o = rv.input, i;
    var fwip = function (t, v, f) { G.noise(ac, o, t, .09, 'bandpass', f || 3200, (f || 3200) * 1.8, v, .012, 1.4); G.tone(ac, o, t + .05, .07, 'sine', 180, 120, v * .9, .003); };
    var box = function (t, f, v) { G.tone(ac, o, t, 1.6, 'sine', f, f, v, .002); G.tone(ac, o, t, .5, 'sine', f * 3.01, f * 3.01, v * .3, .002); G.tone(ac, o, t, .2, 'sine', f * 5.4, f * 5.4, v * .12, .002); };
    /* el libro se abre: tapa de cartón y hoja */
    G.noise(ac, o, t0 + .05, OPEN1, 'bandpass', 500, 2600, .12, OPEN1 * .6, 1.2);
    G.tone(ac, o, t0 + OPEN1 - .05, .2, 'sine', 140, 70, .3, .004);
    [W0, W0 + .12, W0 + .2, W0 + .32, W0 + .42].forEach(function (w, k) { fwip(t0 + w, .1, 2400 + k * 300); });
    fwip(t0 + BOX, .16, 2000); G.tone(ac, o, t0 + BOX + .08, .14, 'sine', 160, 80, .3, .003);
    /* caja de música: una nota por letra y, debajo, su acompañamiento */
    var M = [783.99, 659.25, 783.99, 1046.5, 880, 783.99, 1174.66];
    for (i = 0; i < NL; i++) { fwip(t0 + L0 + i * LSTEP, .09, 3000 + i * 150); box(t0 + L0 + i * LSTEP + .08, M[i], .09); }
    [261.63, 329.63, 392, 329.63].forEach(function (f, k) { box(t0 + L0 + k * LSTEP * 2, f, .05); });
    fwip(t0 + FLAG, .1, 3600);
    [1046.5, 1318.5, 1567.98, 2093].forEach(function (f, k) { box(t0 + FLAG + .12 + k * .08, f, .07); });
    [261.63, 392, 523.25].forEach(function (f) { box(t0 + FLAG + .12, f, .06); });
    for (i = 0; i < 9; i++) { fwip(t0 + STAR + i * .06, .04, 4200); box(t0 + STAR + i * .06 + .04, 2093 + (i % 3) * 262, .02); }
    G.noise(ac, o, t0 + END0, .5, 'bandpass', 2400, 500, .08, .3, 1.2);
  };
  G.anims[13] = A;
})();
