/* 18 · (piezas comunes + animación) */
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

/* 9 · CONSTELACIÓN — cielo de noche: cientos de estrellas dispersas empiezan a girar y a juntarse hasta dibujar el
   rótulo en puntos de luz, unidos un momento por líneas de constelación; una estrella fugaz lo cruza y, a su paso,
   todo se vuelve sólido; brota la bandera. Sonido de celesta y campanillas */
(function () {
  var A = { name: 'Constelación', dur: 5.4, three: false, midAt: .8 };
  var S, P, NL = 7;
  var G0 = .3, GSPAN = .7, GFLY = 1.05, LINES = G0 + GSPAN + GFLY - .25, SHOOT0 = 2.4, SHOOT1 = 3.0, FLAG = 3.1, END0 = 4.8, END1 = 5.2;
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var u = S.u, cs = 3.3 * u, cv = G.lockCanvas(e, S, '#ffffff', { pole: false, flag: false, skull: false }), cx = cv.getContext('2d');
    var img = cx.getImageData(0, 0, cv.width, cv.height), d = img.data, dpr = e.dpr, r = G.rng(52), pts = [], grid = {}, k;
    var x0 = S.left - cs, y0 = S.cy - 26 * u, cols = Math.ceil((S.total + 2 * cs) / cs), rows = Math.ceil(52 * u / cs);
    for (var gx = 0; gx < cols; gx++) for (var gy = 0; gy < rows; gy++) {
      var px = Math.round((x0 + (gx + .5) * cs) * dpr), py = Math.round((y0 + (gy + .5) * cs) * dpr);
      if (px < 0 || py < 0 || px >= img.width || py >= img.height) continue;
      k = (py * img.width + px) * 4; if (d[k + 3] < 130) continue;
      var red = d[k] > 150 && d[k + 1] < 110, a = r() * 6.283, dist = (90 + r() * 170) * u;
      grid[gx + ',' + gy] = pts.length;
      pts.push({ tx: x0 + (gx + .5) * cs + (r() - .5) * cs * .3, ty: y0 + (gy + .5) * cs + (r() - .5) * cs * .3, sx: e.W / 2 + Math.cos(a) * dist * 1.1, sy: S.cy + Math.sin(a) * dist, red: red,
        t: G0 + (gx / cols) * GSPAN + r() * .18, s: (.55 + r() * .8) * u, ph: r() * 6, sw: (r() - .5) * 2.4, gx: gx, gy: gy });
    }
    var links = [];
    pts.forEach(function (p, i) { var rn = grid[(p.gx + 1) + ',' + p.gy], dn = grid[p.gx + ',' + (p.gy + 1)]; if (rn !== undefined && (p.gx + p.gy) % 2 === 0) links.push([i, rn]); if (dn !== undefined && (p.gx + p.gy) % 3 === 0) links.push([i, dn]); });
    P = { pts: pts, links: links, bg: [], sp: G.sparksMake(50, 7, 30, 120) };
    /* OPTIMIZACIÓN: el cielo y las dos nebulosas se pintan una vez (pequeños; son manchas suaves) y luego solo se estampan */
    var sky = document.createElement('canvas'); sky.width = 8; sky.height = 256;
    var sx2 = sky.getContext('2d'), sg = sx2.createLinearGradient(0, 0, 0, 256); sg.addColorStop(0, '#03041a'); sg.addColorStop(.6, '#0b0d33'); sg.addColorStop(1, '#05061a');
    sx2.fillStyle = sg; sx2.fillRect(0, 0, 8, 256); P.sky = sky;
    P.neb = ['120,60,220', '30,150,200'].map(function (col) {
      var n = document.createElement('canvas'); n.width = n.height = 128; var nx2 = n.getContext('2d'), ng = nx2.createRadialGradient(64, 64, 0, 64, 64, 64);
      ng.addColorStop(0, 'rgba(' + col + ',.16)'); ng.addColorStop(1, 'rgba(' + col + ',0)'); nx2.fillStyle = ng; nx2.fillRect(0, 0, 128, 128); return n;
    });
    for (k = 0; k < 150; k++) P.bg.push({ x: r() * e.W, y: r() * e.H, r: (.3 + r() * 1) * u * .8, ph: r() * 6, sp: .8 + r() * 3 });
  };
  function pos(p, t) {
    var q = G.eIO(G.prog(t, p.t, p.t + GFLY)), ang = (1 - q) * p.sw, dx = p.sx - p.tx, dy = p.sy - p.ty, cs = Math.cos(ang), sn = Math.sin(ang);
    var drift = t < p.t ? Math.sin(t * .7 + p.ph) * 4 * S.u : Math.sin(p.t * .7 + p.ph) * 4 * S.u * (1 - q);
    return [p.tx + (dx * cs - dy * sn) * (1 - q) + drift, p.ty + (dx * sn + dy * cs) * (1 - q), q];
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, k, i;
    var end = G.smooth(G.prog(t, END0, END1));
    c.drawImage(P.sky, 0, 0, W, H);
    /* nebulosas que se mueven despacio */
    [[.3, -40, '120,60,220'], [.72, 30, '30,150,200']].forEach(function (n, j) { var nx = W * n[0] + Math.sin(t * .3 + j) * 20 * u, ny = S.cy + n[1] * u; c.drawImage(P.neb[j], nx - 170 * u, ny - 170 * u, 340 * u, 340 * u); });
    for (k = 0; k < P.bg.length; k++) { var b = P.bg[k]; c.globalAlpha = .25 + .75 * Math.abs(Math.sin(t * b.sp + b.ph)); c.fillStyle = G.INV ? G.k('#e0a000') : '#fff'; c.beginPath(); c.arc(b.x, b.y, b.r, 0, 7); c.fill(); }
    c.globalAlpha = 1;
    var sh = G.prog(t, SHOOT0, SHOOT1), sx = S.left - 40 * u + (S.total + 80 * u) * sh, solid = t >= SHOOT0;
    /* líneas de constelación */
    var la = G.smooth(G.prog(t, LINES, LINES + .35)) * (1 - G.smooth(G.prog(t, SHOOT0 + .2, SHOOT1 + .2)));
    if (la > 0) { c.strokeStyle = 'rgba(170,200,255,' + (.5 * la) + ')'; c.lineWidth = .6 * u; c.beginPath(); for (k = 0; k < P.links.length; k++) { var a = P.pts[P.links[k][0]], b2 = P.pts[P.links[k][1]]; c.moveTo(a.tx, a.ty); c.lineTo(b2.tx, b2.ty); } c.stroke(); }
    /* el rótulo sólido, a la izquierda de la estrella fugaz */
    if (solid) {
      c.save(); if (sh < 1) { c.beginPath(); c.rect(0, 0, sx, H); c.clip(); }
      var gl = 1 - G.prog(t, SHOOT1, END0);
      G.boxFlag(c, S, t, { flagT: FLAG, glow: 12 + 26 * gl, sq: .14 * G.damp(t, FLAG, .5, 14, 2) });
      c.shadowColor = 'rgba(170,200,255,.9)'; c.shadowBlur = (6 + 14 * gl) * u;
      for (i = 0; i < NL; i++) G.letter(c, S, i, { fill: '#f6f8ff', dy: -8 * u * Math.sin(G.clamp((t - SHOOT0 - (S.cxs[i] - S.left) / (S.total + 80 * u) * (SHOOT1 - SHOOT0) - .05) / .3) * Math.PI) });
      c.restore();
    }
    /* las estrellas que forman el rótulo */
    for (k = 0; k < P.pts.length; k++) {
      var p = P.pts[k], ps = pos(p, t), tw = .55 + .45 * Math.sin(t * 6 + p.ph);
      if (solid && ps[0] < sx) { var fade = 1 - G.clamp((sx - ps[0]) / (30 * u)); if (fade <= 0) continue; c.globalAlpha = fade * tw; } else c.globalAlpha = tw;
      if (ps[2] > 0 && ps[2] < 1) { var p0 = pos(p, t - .03); c.strokeStyle = p.red ? 'rgba(255,90,90,.5)' : G.INV ? G.k('rgba(224,160,0,.5)') : 'rgba(190,210,255,.5)'; c.lineWidth = p.s; c.beginPath(); c.moveTo(p0[0], p0[1]); c.lineTo(ps[0], ps[1]); c.stroke(); }
      c.fillStyle = p.red && ps[2] > .6 ? '#ff5a5a' : G.INV ? G.k('#dd9a00') : '#eaf0ff'; c.beginPath(); c.arc(ps[0], ps[1], p.s * (1 + .5 * Math.sin(ps[2] * Math.PI)), 0, 7); c.fill();
    }
    c.globalAlpha = 1;
    /* estrella fugaz */
    if (sh > 0 && sh < 1) {
      var sy = S.cy + Math.sin(sh * Math.PI) * -6 * u, tg = c.createLinearGradient(sx - 110 * u, 0, sx, 0); tg.addColorStop(0, G.INV ? G.k('rgba(255,200,60,0)') : 'rgba(180,210,255,0)'); tg.addColorStop(1, G.INV ? G.k('rgba(255,214,90,.95)') : 'rgba(255,255,255,.95)');
      c.fillStyle = tg; c.beginPath(); c.moveTo(sx - 110 * u, sy); c.lineTo(sx, sy - 2.6 * u); c.lineTo(sx, sy + 2.6 * u); c.closePath(); c.fill();
      var hg = c.createRadialGradient(sx, sy, 0, sx, sy, 34 * u); hg.addColorStop(0, G.INV ? G.k('#fffbe6') : '#fff'); hg.addColorStop(.25, G.INV ? G.k('rgba(255,220,100,.8)') : 'rgba(200,225,255,.7)'); hg.addColorStop(1, G.INV ? G.k('rgba(255,220,100,0)') : 'rgba(200,225,255,0)');
      c.fillStyle = hg; c.beginPath(); c.arc(sx, sy, 34 * u, 0, 7); c.fill();
      c.strokeStyle = G.INV ? G.k('rgba(255,205,70,.9)') : 'rgba(255,255,255,.8)'; c.lineWidth = u; c.beginPath(); c.moveTo(sx, sy - 40 * u); c.lineTo(sx, sy + 40 * u); c.stroke();
      G.sparks(c, P.sp, sx, sy, (t * 3) % .5, u, G.INV ? [G.k('#ffd23f'), G.k('#e0a000')] : ['#fff', '#bcd0ff'], 60);
    }
    G.vignette(c, W, H, .45 * (1 - end));
    G.toApp(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 3.6, .5); rv.output.connect(out); var o = rv.input, i, r = G.rng(22);
    var cel = function (t, f, v) { G.tone(ac, o, t, 1.4, 'sine', f, f, v, .003); G.tone(ac, o, t, .5, 'sine', f * 4, f * 4, v * .25, .003); G.tone(ac, o, t, .15, 'triangle', f * 6.3, f * 6.3, v * .08, .002); };
    /* colchón que crece despacio y titileos sueltos */
    [110, 164.81, 220, 277.18, 329.63].forEach(function (f, k) { var g = G.tone(ac, o, t0, 5.4, k < 2 ? 'sine' : 'triangle', f, f, .0001, .01); g.gain.cancelScheduledValues(t0); g.gain.setValueAtTime(.0001, t0); g.gain.exponentialRampToValueAtTime(k < 2 ? .08 : .03, t0 + SHOOT0); g.gain.exponentialRampToValueAtTime(.0001, t0 + 5.4); });
    for (i = 0; i < 16; i++) cel(t0 + .05 + r() * 2.4, 1760 + r() * 2600, .012);
    /* las estrellas se juntan: soplido que se cierra y arpegio de celesta que sube */
    G.noise(ac, o, t0 + G0, GSPAN + GFLY, 'bandpass', 300, 3600, .08, (GSPAN + GFLY) * .8, 2);
    [329.63, 440, 554.37, 659.25, 880, 1108.73, 1318.5, 1760].forEach(function (f, k) { cel(t0 + G0 + GFLY * .6 + k * (GSPAN / 7), f, .07); });
    G.tone(ac, o, t0 + LINES, .9, 'sine', 220, 220, .08, .2);
    /* estrella fugaz: silbido que cae con brillo */
    G.tone(ac, o, t0 + SHOOT0, SHOOT1 - SHOOT0, 'sine', 2600, 700, .06, .05);
    G.noise(ac, o, t0 + SHOOT0, SHOOT1 - SHOOT0 + .3, 'highpass', 5000, 9000, .07, .1);
    for (i = 0; i < 10; i++) cel(t0 + SHOOT0 + i * (SHOOT1 - SHOOT0) / 10, 2093 + (i % 4) * 330, .025);
    /* todo sólido: golpe suave, acorde y campanas */
    G.tone(ac, o, t0 + SHOOT1, 1, 'sine', 110, 55, .35, .02);
    [440, 554.37, 659.25, 880, 1108.73].forEach(function (f, k) { G.bell(ac, o, t0 + SHOOT1 + .03 + k * .06, f, .07, 2.6); });
    G.noise(ac, o, t0 + FLAG + .1, .3, 'bandpass', 700, 3000, .06, .12, 1.5); cel(t0 + FLAG + .2, 1760, .06);
    for (i = 0; i < 10; i++) cel(t0 + SHOOT1 + .4 + r() * 1.4, 2200 + r() * 2600, .012);
  };
  G.anims[17] = A;
})();
