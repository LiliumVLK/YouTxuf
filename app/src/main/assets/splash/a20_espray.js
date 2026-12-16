/* 20 · (piezas comunes + animación) */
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

/* N3 · PLANTILLA Y ESPRAY — un muro de ladrillo de noche; ¡zas!, una plantilla de cartón contra la pared, agitar el
   bote y pintura roja; se arranca la plantilla y queda el recuadro, chorreando. Segunda plantilla, espray blanco y
   quedan las letras. La bandera se planta encima */
(function () {
  var A = { name: 'Plantilla y espray', dur: 5.7, three: false, midAt: .8, real: true, bgL: '#d6d0c7' };   /* real: en tema claro no se pasa a negativo; tiene su versión de día */
  var S, P;
  var ST = [{ in0: .2, s0: .75, s1: 1.6, out: 1.75, col: '#ff1010', can: '#e01515' }, { in0: 2.0, s0: 2.45, s1: 3.3, out: 3.45, col: '#f4f4f4', can: '#e9e9ee' }];
  var FLAG = 3.85, END0 = 5.1, END1 = 5.5;
  function mk(e, r) { var cv = document.createElement('canvas'); cv.width = Math.ceil(r[2] * e.dpr); cv.height = Math.ceil(r[3] * e.dpr); var c = cv.getContext('2d'); c.scale(e.dpr, e.dpr); c.translate(-r[0], -r[1]); cv._c = c; return cv; }
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var u = S.u, W = e.W, H = e.H, r = G.rng(21), k, c, DAY = !!G.DAY;
    /* tema claro: muro encalado a la luz del día, y las letras en negro */
    ST[1].col = DAY ? '#16161a' : '#f4f4f4'; ST[1].can = DAY ? '#2a2b31' : '#e9e9ee';
    /* el muro: se pinta una vez */
    var wall = document.createElement('canvas'); wall.width = e.c2.width; wall.height = e.c2.height; c = wall.getContext('2d'); c.scale(e.dpr, e.dpr);
    c.fillStyle = DAY ? '#b3aca1' : '#3a3438'; c.fillRect(0, 0, W, H);
    var bh = 15 * u, bw = 38 * u, row = 0;
    for (var y = S.cy % bh - bh; y < H; y += bh, row++) for (var x = -(row % 2) * bw / 2 - bw; x < W; x += bw) {
      var v = r(); c.fillStyle = DAY ? 'rgb(' + Math.round(222 + v * 18) + ',' + Math.round(217 + v * 18) + ',' + Math.round(208 + v * 18) + ')' : 'rgb(' + Math.round(96 + v * 34) + ',' + Math.round(52 + v * 20) + ',' + Math.round(44 + v * 16) + ')';
      c.fillRect(x + .9 * u, y + .9 * u, bw - 1.8 * u, bh - 1.8 * u);
      c.fillStyle = DAY ? 'rgba(255,255,255,.5)' : 'rgba(255,255,255,.05)'; c.fillRect(x + .9 * u, y + .9 * u, bw - 1.8 * u, 1.2 * u);
      c.fillStyle = DAY ? 'rgba(90,75,55,.12)' : 'rgba(0,0,0,.14)'; c.fillRect(x + .9 * u, y + bh - 2.4 * u, bw - 1.8 * u, 1.5 * u);
    }
    for (k = 0; k < 500; k++) { c.fillStyle = 'rgba(' + (DAY ? '110,95,75,' : '0,0,0,') + (r() * .08) + ')'; c.fillRect(r() * W, r() * H, (1 + r() * 3) * u, (1 + r() * 2) * u); }
    var ng = c.createRadialGradient(W / 2, S.cy - 10 * u, 30 * u, W / 2, S.cy, S.diag * .6); if (DAY) { ng.addColorStop(0, 'rgba(255,250,235,.35)'); ng.addColorStop(.6, 'rgba(255,250,235,0)'); ng.addColorStop(1, 'rgba(120,105,85,.16)'); } else { ng.addColorStop(0, 'rgba(255,220,170,.10)'); ng.addColorStop(.5, 'rgba(10,10,30,.35)'); ng.addColorStop(1, 'rgba(5,5,20,.8)'); }
    c.fillStyle = ng; c.fillRect(0, 0, W, H);                /* luz de farola en el centro, noche alrededor */
    G.vignette(c, W, H, DAY ? .12 : .5);
    /* las dos plantillas de cartón (con el hueco recortado) y las dos formas que dejan pasar la pintura */
    var regs = [[S.left - 16 * u, S.cy - 38 * u, 96 * u, 76 * u], [S.tx - 12 * u, S.top - 15 * u, S.tw + 24 * u, S.base - S.top + 34 * u]];
    var shape = function (cc, i) { if (i === 0) { cc.save(); G.boxTf(cc, S); cc.fillStyle = '#000'; cc.fill(G.path('BOX')); cc.restore(); } else for (var q = 0; q < 7; q++) G.letter(cc, S, q, { fill: '#000' }); };
    P = { wall: wall, regs: regs, sten: [], mask: [], tmp: [], cov: [], fin: [null, null], sp: G.sparksMake(40, 6, 40, 160) };
    for (k = 0; k < 2; k++) {
      var rg = regs[k], st = mk(e, rg); c = st._c;
      var cg = c.createLinearGradient(rg[0], rg[1], rg[0] + rg[2], rg[1] + rg[3]); cg.addColorStop(0, '#c49a62'); cg.addColorStop(1, '#a67c48');
      c.fillStyle = cg; c.beginPath(); c.roundRect(rg[0] + u, rg[1] + u, rg[2] - 2 * u, rg[3] - 2 * u, 2 * u); c.fill();
      c.strokeStyle = 'rgba(90,60,25,.25)'; c.lineWidth = .5 * u; for (var ly = rg[1] + 4 * u; ly < rg[1] + rg[3]; ly += 3.2 * u) { c.beginPath(); c.moveTo(rg[0] + 2 * u, ly); c.lineTo(rg[0] + rg[2] - 2 * u, ly); c.stroke(); }
      c.fillStyle = 'rgba(230,225,205,.85)'; [[2, 2, -.5], [rg[2] - 20 * u, 2, .45]].forEach(function (tp) { c.save(); c.translate(rg[0] + tp[0] + 9 * u, rg[1] + tp[1] + 2 * u); c.rotate(tp[2]); c.fillRect(-10 * u, -3 * u, 20 * u, 6 * u); c.restore(); });
      c.globalCompositeOperation = 'destination-out'; shape(c, k); c.globalCompositeOperation = 'source-over';
      var mk2 = mk(e, rg); shape(mk2._c, k);
      P.sten.push(st); P.mask.push(mk2); P.tmp.push(mk(e, rg));
      /* lo rociado se acumula en un lienzo pequeño (es una mancha blanda): estampar ahí cuesta 16 veces menos */
      var cvk = document.createElement('canvas'), cq = e.dpr * .25; cvk.width = Math.ceil(rg[2] * cq); cvk.height = Math.ceil(rg[3] * cq); cvk._c = cvk.getContext('2d'); cvk._c.scale(cq, cq); cvk._c.translate(-rg[0], -rg[1]); P.cov.push(cvk);
    }
    /* mancha blanda de espray, para estampar */
    var b = document.createElement('canvas'); b.width = b.height = 64; var bc = b.getContext('2d'), bg = bc.createRadialGradient(32, 32, 0, 32, 32, 32);
    bg.addColorStop(0, 'rgba(255,255,255,.5)'); bg.addColorStop(.5, 'rgba(255,255,255,.22)'); bg.addColorStop(1, 'rgba(255,255,255,0)'); bc.fillStyle = bg; bc.fillRect(0, 0, 64, 64); P.blob = b;
    P.drips = [[0, S.left + 14 * u, 26, 1.75], [0, S.left + 38 * u, 40, 1.95], [0, S.left + 52 * u, 17, 1.85], [1, S.cxs[0], 20, 3.5], [1, S.cxs[3], 30, 3.6], [1, S.cxs[5] - 3 * u, 15, 3.55]];
  };
  /* por dónde va el bote en cada momento: barridos en zigzag sobre el hueco */
  function nozzle(k, s) {
    var rg = P.regs[k], pass = 3, f = s * pass, tri = Math.abs((f % 2) - 1);
    return [rg[0] + rg[2] * (.08 + .84 * (1 - tri)), rg[1] + rg[3] * (.3 + .4 * s) + Math.sin(s * 40) * 2 * S.u];
  }
  function cover(k, pr) {                    /* lo rociado hasta ahora (una vez por fotograma), en pequeño */
    var t = P.cov[k], c = t._c, rg = P.regs[k], u = S.u, n = Math.floor(80 * pr), R = 26 * u;
    c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.clearRect(0, 0, t.width, t.height); c.restore();
    if (pr >= 1) { c.fillStyle = '#fff'; c.fillRect(rg[0], rg[1], rg[2], rg[3]); return; }
    for (var i = 0; i <= n; i++) { var p = nozzle(k, i / 80); c.drawImage(P.blob, p[0] - R, p[1] - R, R * 2, R * 2); }
  }
  function tint(k, col, maskCv, dst) {       /* lo rociado, del color de la pintura y recortado por una forma */
    var t = dst || P.tmp[k], c = t._c, rg = P.regs[k];
    c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.globalCompositeOperation = 'source-over'; c.clearRect(0, 0, t.width, t.height); c.restore();
    c.drawImage(P.cov[k], rg[0], rg[1], rg[2], rg[3]);
    c.globalCompositeOperation = 'source-in'; c.fillStyle = col; c.fillRect(rg[0], rg[1], rg[2], rg[3]);
    c.globalCompositeOperation = 'destination-in'; c.drawImage(maskCv, rg[0], rg[1], rg[2], rg[3]);
    c.globalCompositeOperation = 'source-over';
  }
  function can(c, x, y, u, col, a, shake) {
    c.save(); c.globalAlpha = a; c.translate(x + 15 * u, y + 30 * u + shake); c.rotate(-.32);
    var g = c.createLinearGradient(-9 * u, 0, 9 * u, 0); g.addColorStop(0, G.shade('#8a8f99', -.3)); g.addColorStop(.35, '#e8ebf0'); g.addColorStop(1, '#7c818c');
    c.fillStyle = g; c.beginPath(); c.roundRect(-9 * u, -20 * u, 18 * u, 46 * u, 3 * u); c.fill();
    c.fillStyle = col; c.fillRect(-9 * u, -8 * u, 18 * u, 22 * u);
    c.fillStyle = 'rgba(255,255,255,.25)'; c.fillRect(-5 * u, -20 * u, 3 * u, 46 * u);
    c.fillStyle = '#23252b'; c.beginPath(); c.roundRect(-5 * u, -27 * u, 10 * u, 8 * u, 2 * u); c.fill(); c.fillRect(-7.5 * u, -24.5 * u, 4 * u, 2.4 * u);
    c.restore();
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, k, i;
    var end = G.smooth(G.prog(t, END0, END1));
    var thud = 3 * u * (G.damp(t, ST[0].in0 + .14, .25, 40, 1.5) + G.damp(t, ST[1].in0 + .14, .25, 40, 1.5));
    c.save(); c.translate(0, thud);
    c.drawImage(P.wall, 0, 0, W, H);
    for (k = 0; k < 2; k++) {
      var s = ST[k], rg = P.regs[k];
      if (t < s.s0) continue;
      var pr = G.prog(t, s.s0, s.s1);
      /* pintura en el muro (solo donde la plantilla tiene hueco) */
      if (pr >= 1 && t > s.out + .45) {       /* ya está pintado y sin plantilla: se guarda hecho y solo se estampa */
        if (!P.fin[k]) { cover(k, 1); P.fin[k] = mk(e, rg); tint(k, s.col, P.mask[k], P.fin[k]); }
        c.drawImage(P.fin[k], rg[0], rg[1], rg[2], rg[3]);
      } else { cover(k, pr); tint(k, s.col, P.mask[k]); c.drawImage(P.tmp[k], rg[0], rg[1], rg[2], rg[3]); }
    }
    /* chorretones */
    c.lineCap = 'round';
    for (i = 0; i < P.drips.length; i++) {
      var d = P.drips[i], q = G.prog(t, d[3], d[3] + 1.6); if (q <= 0) continue;
      var y0 = d[0] ? S.base - 1 * u : S.floor - 2 * u, len = d[2] * u * G.eOut(q), col = ST[d[0]].col;
      c.strokeStyle = col; c.lineWidth = 2.1 * u; c.beginPath(); c.moveTo(d[1], y0); c.lineTo(d[1], y0 + len); c.stroke();
      c.fillStyle = col; c.beginPath(); c.arc(d[1], y0 + len + .6 * u, 1.7 * u, 0, 7); c.fill();
    }
    /* la bandera, plantada sobre el recuadro ya pintado */
    if (t >= FLAG) G.boxFlag(c, S, t, { box: false, flagT: FLAG });
    if (t >= FLAG + .1) G.sparks(c, P.sp, S.bx, S.cy, t - FLAG - .1, u, ['#ff1010', G.DAY ? '#16161a' : '#f4f4f4', '#ffd23f'], 200);
    /* plantillas: llegan de golpe, reciben la pintura que no pasa por el hueco y se arrancan */
    for (k = 0; k < 2; k++) {
      s = ST[k]; rg = P.regs[k];
      if (t < s.in0 || t > s.out + .45) continue;
      var pin = G.prog(t, s.in0, s.in0 + .14), po = G.eIn(G.prog(t, s.out, s.out + .45)), cx = rg[0] + rg[2] / 2, cy = rg[1] + rg[3] / 2;
      var sc = 1 + (1 - G.eOut(pin)) * .9, rot = (k ? .035 : -.03) + po * (k ? .9 : -.8);
      c.save(); c.globalAlpha = G.clamp(pin * 2) * (1 - G.clamp((po - .6) / .4));
      c.translate(cx + po * (k ? 120 : -110) * u, cy - po * 190 * u); c.rotate(rot); c.scale(sc, sc); c.translate(-cx, -cy);
      /* sombra de la plantilla: un rectángulo tenue desplazado (difuminarla en cada fotograma es carísimo en el móvil) */
      var so = (2.5 + 26 * (sc - 1) + 22 * po) * u, ga0 = c.globalAlpha; c.globalAlpha = ga0 * (G.DAY ? .16 : .3) / (1 + so / (14 * u)); c.fillStyle = '#000'; c.beginPath(); c.roundRect(rg[0] + u + so * .5, rg[1] + u + so, rg[2] - 2 * u, rg[3] - 2 * u, 3 * u); c.fill(); c.globalAlpha = ga0;
      c.drawImage(P.sten[k], rg[0], rg[1], rg[2], rg[3]);
      if (t >= s.s0) { tint(k, s.col, P.sten[k]); c.globalAlpha *= .8; c.drawImage(P.tmp[k], rg[0], rg[1], rg[2], rg[3]); }
      c.restore();
    }
    /* el bote: se agita, rocía en zigzag y se va */
    for (k = 0; k < 2; k++) {
      s = ST[k];
      if (t < s.s0 - .4 || t > s.s1 + .25) continue;
      var sp = G.prog(t, s.s0, s.s1), nz = nozzle(k, sp), a = G.clamp((t - s.s0 + .4) / .12) * (1 - G.clamp((t - s.s1) / .25));
      var shaking = t < s.s0 ? Math.sin(t * 60) * 5 * u : 0;
      if (t >= s.s0 && t <= s.s1) {
        var mg = c.createRadialGradient(nz[0], nz[1], 0, nz[0], nz[1], 30 * u); var mc = k === 0 ? '255,16,16' : G.DAY ? '22,22,26' : '244,244,244'; mg.addColorStop(0, 'rgba(' + mc + ',.45)'); mg.addColorStop(1, 'rgba(' + mc + ',0)');
        c.fillStyle = mg; c.beginPath(); c.arc(nz[0], nz[1], 30 * u, 0, 7); c.fill();
        c.fillStyle = s.col; c.globalAlpha = .35; c.beginPath(); c.moveTo(nz[0] + 9 * u, nz[1] + 6 * u); c.lineTo(nz[0] - 9 * u, nz[1] - 13 * u); c.lineTo(nz[0] - 15 * u, nz[1] + 8 * u); c.closePath(); c.fill(); c.globalAlpha = 1;
      }
      can(c, nz[0], nz[1], u, s.can, a, shaking);
    }
    c.restore();
    G.toApp(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.6, .25); rv.output.connect(out); var o = rv.input, i, k;
    /* base: bombo y caja, de calle */
    for (i = 0; i < 9; i++) { var bt = t0 + .2 + i * .55; G.tone(ac, out, bt, .3, 'sine', 110, 42, i % 2 ? .0001 : .5, .003); if (i % 2) { G.noise(ac, o, bt, .12, 'bandpass', 1900, 1300, .16, .002, 1); G.tone(ac, o, bt, .08, 'triangle', 190, 150, .12, .002); }
      G.noise(ac, out, bt + .275, .03, 'highpass', 7000, 7000, .05, .001); }
    [[.2, 55], [1.3, 55], [1.85, 65.41], [2.4, 49], [3.5, 55]].forEach(function (b) { G.tone(ac, out, t0 + b[0], .45, 'sawtooth', b[1], b[1], .05, .01); G.tone(ac, out, t0 + b[0], .45, 'sine', b[1], b[1], .2, .01); });
    for (k = 0; k < 2; k++) {
      var s = ST[k];
      /* plantilla contra la pared */
      G.noise(ac, o, t0 + s.in0 + .13, .09, 'lowpass', 900, 200, .5, .002); G.tone(ac, o, t0 + s.in0 + .13, .12, 'sine', 140, 70, .3, .002);
      /* la bolita del bote al agitarlo */
      for (i = 0; i < 7; i++) { G.tone(ac, o, t0 + s.s0 - .38 + i * .05, .03, 'square', 2300 + (i % 2) * 500, 1900, .035, .001); G.noise(ac, o, t0 + s.s0 - .38 + i * .05, .02, 'bandpass', 4200, 3600, .08, .001, 3); }
      /* el espray, en tres pasadas */
      for (i = 0; i < 3; i++) { var p0 = t0 + s.s0 + i * (s.s1 - s.s0) / 3, pl = (s.s1 - s.s0) / 3 - .04; G.noise(ac, out, p0, pl, 'highpass', 4800, 6200, .13, .03); G.noise(ac, out, p0, pl, 'bandpass', 2400, 3000, .05, .03, .8); }
      /* arrancar la plantilla */
      G.noise(ac, o, t0 + s.out, .32, 'bandpass', 900, 3600, .16, .03, 1.2);
    }
    /* bandera: golpe y firma */
    G.boom(ac, out, t0 + FLAG, .55, 100);
    [220, 277.18, 329.63, 440, 554.37].forEach(function (f, k) { G.tone(ac, o, t0 + FLAG + .02, 1.3, 'sawtooth', f, f, .025, .02, k % 2 ? 6 : -6); G.tone(ac, o, t0 + FLAG + .02, 1.3, 'triangle', f, f, .05, .02); });
    G.bell(ac, o, t0 + FLAG + .1, 1318.5, .06, 1.6);
  };
  G.anims[19] = A;
})();
