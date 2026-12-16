/* 9 · BLOQUES DE JUGUETE — (piezas comunes + animación) */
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

/* 2 · TELE ANTIGUA — una tele de tubo se enciende (la raya blanca que se abre), nieve, cambio de canal con barras de
   colores, y entra una cinta de vídeo mal ajustada: el rótulo tiembla a tiras, con los colores desdoblados, mientras
   las letras se van escribiendo en pantalla; el «tracking» se corrige, todo se asienta y brota la bandera */
(function () {
  var A = { name: 'Tele antigua', dur: 5.4, three: false, midAt: .8 };
  var S, P, NL = 7;
  var ON = .2, SNOW1 = .85, BARS1 = 1.2, TAPE = 1.32, TY0 = 1.6, TYS = .13, FIX0 = 2.6, FIX1 = 3.15, FLAG = 3.25, CRT0 = 3.7, END0 = 4.8, END1 = 5.2;
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var r = G.rng(40), k;
    P = { snow: [], fr: document.createElement('canvas'), tr: document.createElement('canvas'), tc: document.createElement('canvas') };
    for (k = 0; k < 4; k++) {                               /* cuatro fotogramas de nieve, pequeños, que se estiran */
      var n = document.createElement('canvas'); n.width = 96; n.height = 160; var nc = n.getContext('2d'), im = nc.createImageData(96, 160);
      for (var j = 0; j < im.data.length; j += 4) { var v = r() < .5 ? r() * 90 : 120 + r() * 135; im.data[j] = im.data[j + 1] = im.data[j + 2] = v; im.data[j + 3] = 255; }
      nc.putImageData(im, 0, 0); P.snow.push(n);
    }
    /* los lienzos auxiliares solo cubren la franja del rótulo (no toda la pantalla): mucho menos trabajo por fotograma */
    P.y0 = Math.floor(S.cy - 62 * S.u); P.bh = Math.ceil(124 * S.u);
    [P.fr, P.tr, P.tc].forEach(function (cv) { cv.width = e.c2.width; cv.height = Math.ceil(P.bh * e.dpr); });
    /* OPTIMIZACIÓN: las líneas del tubo y los bordes oscuros se pintan una vez (eran casi 300 rayas por fotograma) */
    var ov = document.createElement('canvas'); ov.width = e.c2.width; ov.height = e.c2.height;
    var x = ov.getContext('2d'); x.scale(e.dpr, e.dpr);
    x.fillStyle = 'rgba(0,0,0,.3)'; for (var yy = 0; yy < e.H; yy += 3) x.fillRect(0, yy, e.W, 1);
    var vg = x.createRadialGradient(e.W / 2, e.H / 2, Math.min(e.W, e.H) * .3, e.W / 2, e.H / 2, Math.max(e.W, e.H) * .78); vg.addColorStop(0, 'rgba(0,0,0,0)'); vg.addColorStop(1, 'rgba(0,0,0,.75)');
    x.fillStyle = vg; x.fillRect(0, 0, e.W, e.H);
    P.veil = ov;
  };
  function osd(c, s, x, y, px, col, al) { c.font = '700 ' + px + 'px "Courier New", monospace'; c.textAlign = al || 'left'; c.textBaseline = 'middle'; 
    /* brillo del texto sin sombra difuminada: un trazo ancho y tenue por debajo */
    var ga = c.globalAlpha; c.strokeStyle = col; c.lineJoin = 'round'; c.globalAlpha = ga * .22; c.lineWidth = px * .34; c.strokeText(s, x, y); c.globalAlpha = ga * .3; c.lineWidth = px * .16; c.strokeText(s, x, y);
    c.globalAlpha = ga; c.fillStyle = col; c.fillText(s, x, y); }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, d = e.dpr, k, i;
    var end = G.smooth(G.prog(t, END0, END1)), crt = 1 - G.smooth(G.prog(t, CRT0, END0));
    c.fillStyle = '#050506'; c.fillRect(0, 0, W, H);
    if (t < ON) return;
    /* encendido: raya blanca que se abre */
    var op = G.prog(t, ON, ON + .22), oh = H * G.eOut(op), ow = W * G.clamp(op * 6);
    c.save(); c.beginPath(); c.rect(W / 2 - ow / 2, H / 2 - Math.max(1.2 * u, oh / 2), ow, Math.max(2.4 * u, oh)); c.clip();
    c.fillStyle = '#0c0c10'; c.fillRect(0, 0, W, H);
    var jit = Math.floor(t * 24);
    if (t < SNOW1 || (t >= BARS1 && t < TAPE)) {            /* nieve */
      c.imageSmoothingEnabled = false; c.globalAlpha = .9; c.drawImage(P.snow[jit % 4], 0, 0, W, H); c.globalAlpha = 1; c.imageSmoothingEnabled = true;
    } else if (t < BARS1) {                                 /* barras de colores */
      var cols = ['#c8c8c8', '#c8c800', '#00c8c8', '#00c800', '#c800c8', '#c80000', '#0000c8'].map(G.k), roll = ((t - SNOW1) * 2.2 % 1) * H;
      for (k = 0; k < 7; k++) { c.fillStyle = cols[k]; c.fillRect(k * W / 7, roll - H, W / 7 + 1, H * 2); }
      c.fillStyle = G.k('#050506'); c.fillRect(0, roll - 6 * u, W, 12 * u);
      osd(c, 'CH 03', W - 16 * u, S.cy - 96 * u, 13 * u, '#5dff7a', 'right');
    } else {
      /* la cinta: primero se compone el fotograma limpio en un lienzo aparte… */
      var f = P.fr.getContext('2d'); f.setTransform(1, 0, 0, 1, 0, 0); f.clearRect(0, 0, P.fr.width, P.fr.height); f.setTransform(d, 0, 0, d, 0, -P.y0 * d);
      var grow = G.back(G.prog(t, TAPE, TAPE + .3), 1.8);
      G.boxFlag(f, S, t, { grow: grow, flagT: FLAG, sq: .14 * G.damp(t, FIX1, .5, 14, 2) });
      var nL = Math.max(0, Math.min(NL, Math.floor((t - TY0) / TYS) + 1));
      if (t >= TY0) for (i = 0; i < nL; i++) G.letter(f, S, i, { fill: '#f4f4f4', sy: 1 + .25 * G.damp(t, TY0 + i * TYS, .2, 12, 2) });
      if (t >= TY0 - .3 && t < FIX0 && Math.floor(t * 6) % 2 === 0) { f.fillStyle = '#f4f4f4'; var cxr = nL < NL ? S.cxs[Math.max(0, nL)] - S.ws[Math.max(0, nL)] / 2 + (t < TY0 ? 0 : S.ws[nL] * .0) : S.tx + S.tw + 2 * u; if (t < TY0) cxr = S.tx; f.fillRect(cxr, S.top + 2 * u, 3.2 * u, S.base - S.top - 2 * u); }
      /* …y luego se pinta a tiras, descolocadas según lo mal que vaya el «tracking» */
      var bad = (1 - G.eIO(G.prog(t, FIX0, FIX1))) * (.45 + .55 * Math.abs(Math.sin(t * 2.3))) + .9 * G.damp(t, FLAG + .02, .22, 30, 1.2) * .5;
      var rr = G.rng(jit * 7 + 3), sh = 5 * u, band = ((t * .55) % 1) * (H + 80 * u) - 40 * u, ab = (2.2 + 9 * bad) * u * crt;
      var parts = [[P.tr, '#ff2030', -ab], [P.tc, '#20f0ff', ab]];
      parts.forEach(function (pt) {                       /* copias roja y cian, para el desdoblamiento de color */
        var x = pt[0].getContext('2d'); x.setTransform(1, 0, 0, 1, 0, 0); x.globalCompositeOperation = 'source-over'; x.clearRect(0, 0, pt[0].width, pt[0].height);
        x.drawImage(P.fr, 0, 0); x.globalCompositeOperation = 'source-in'; x.fillStyle = pt[1]; x.fillRect(0, 0, pt[0].width, pt[0].height);
      });
      if (bad < .002 && t >= FIX1) {                      /* imagen ya estable: la franja entera de una vez, no a tiras */
        c.globalCompositeOperation = 'lighter'; c.globalAlpha = .7 * .25 * crt;
        c.drawImage(P.tr, -ab, P.y0, W, P.bh); c.drawImage(P.tc, ab, P.y0, W, P.bh);
        c.globalCompositeOperation = 'source-over'; c.globalAlpha = 1;
        c.drawImage(P.fr, 0, P.y0, W, P.bh);
      } else for (var y = P.y0; y < P.y0 + P.bh - sh; y += sh) {
        var near = Math.abs(y - band) < 16 * u ? 1 : 0, off = ((rr() - .5) * 46 * u * bad * (rr() < .35 + bad * .4 ? 1 : .15)) + near * (rr() - .5) * 60 * u * (bad + (t < FIX1 ? .15 : 0)) + Math.sin(y * .05 + t * 30) * 5 * u * bad;
        var sy = Math.round((y - P.y0) * d), shh = Math.ceil(sh * d);
        c.globalCompositeOperation = 'lighter'; c.globalAlpha = .7 * Math.min(1, bad * 2 + .25) * crt;
        c.drawImage(P.tr, 0, sy, P.fr.width, shh, off - ab, y, W, sh); c.drawImage(P.tc, 0, sy, P.fr.width, shh, off + ab, y, W, sh);
        c.globalCompositeOperation = 'source-over'; c.globalAlpha = 1;
        c.drawImage(P.fr, 0, sy, P.fr.width, shh, off, y, W, sh);
      }
      /* banda de ruido que sube y sobreimpresiones del vídeo */
      if (bad > .03) { c.imageSmoothingEnabled = false; c.globalAlpha = .55 * Math.min(1, bad * 2); c.drawImage(P.snow[jit % 4], 0, 0, 96, 14, 0, band - 9 * u, W, 18 * u); c.globalAlpha = 1; c.imageSmoothingEnabled = true; }
      if (crt > 0) {
        c.globalAlpha = crt;
        var sec = Math.floor((t - TAPE) * 10) / 10;
        osd(c, 'SP  0:00:0' + Math.floor(sec) + '.' + Math.round((sec % 1) * 10), 16 * u, S.cy - 96 * u, 12 * u, '#f4f4f4');
        if (t < FIX1 + .5) { osd(c, 'TRACKING', 16 * u, S.cy + 92 * u, 11 * u, '#5dff7a'); var tp = G.eIO(G.prog(t, FIX0 - .5, FIX1)); c.fillStyle = '#5dff7a'; for (k = 0; k < 14; k++) if (k < 3 + tp * 11) c.fillRect(100 * u + k * 6.4 * u, S.cy + 87 * u, 4.4 * u, 10 * u); }
        if (t >= FIX1 && t < FIX1 + .9 && Math.floor((t - FIX1) * 8) % 2 === 0) osd(c, 'AUTO  OK', W - 16 * u, S.cy + 92 * u, 11 * u, '#5dff7a', 'right');
        c.globalAlpha = 1;
      }
    }
    c.restore();
    /* el tubo: líneas, brillo curvo y viñeta */
    if (crt > 0) {
      c.fillStyle = 'rgba(255,255,255,' + (.035 * crt * (.5 + .5 * Math.sin(t * 100))) + ')'; c.fillRect(0, 0, W, H);
      c.globalAlpha = crt; c.drawImage(P.veil, 0, 0, W, H); c.globalAlpha = 1;
    }
    if (op < 1) { c.fillStyle = 'rgba(255,255,255,' + (1 - op) + ')'; c.fillRect(W / 2 - ow / 2, H / 2 - Math.max(1.2 * u, oh / 2), ow, Math.max(2.4 * u, oh)); }
    G.toApp(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.6, .18); rv.output.connect(out); var o = rv.input, i;
    var lp = ac.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 4800; lp.connect(o);
    /* encendido: «clac», golpe grave del tubo y pitido agudo de fondo */
    G.pop(ac, o, t0 + ON - .04, .3, 220); G.tone(ac, o, t0 + ON, .5, 'sine', 70, 38, .5, .004);
    G.tone(ac, out, t0 + ON, 4.4, 'sine', 9400, 9400, .006, .3);
    G.tone(ac, o, t0 + ON, .5, 'sawtooth', 60, 120, .05, .3);
    /* nieve y cambio de canal */
    G.noise(ac, out, t0 + ON + .05, SNOW1 - ON - .05, 'highpass', 1500, 1500, .11, .03);
    G.pop(ac, o, t0 + SNOW1, .28, 180); G.tone(ac, lp, t0 + SNOW1 + .02, BARS1 - SNOW1 - .04, 'sine', 1000, 1000, .07, .01);
    G.pop(ac, o, t0 + BARS1, .28, 180); G.noise(ac, out, t0 + BARS1, TAPE - BARS1, 'highpass', 1500, 1500, .11, .01);
    /* entra la cinta: motor, y un tono que baila mientras no ajusta */
    G.pop(ac, o, t0 + TAPE, .3, 140); G.tone(ac, o, t0 + TAPE, .25, 'sine', 120, 60, .35, .004);
    G.tone(ac, lp, t0 + TAPE, FIX1 - TAPE + .3, 'sawtooth', 48, 52, .035, .2);
    var os = ac.createOscillator(), lf = ac.createOscillator(), lg = ac.createGain(), g = ac.createGain();
    os.type = 'triangle'; os.frequency.setValueAtTime(330, t0 + TAPE); os.frequency.linearRampToValueAtTime(392, t0 + FIX1);
    lf.frequency.setValueAtTime(11, t0 + TAPE); lf.frequency.linearRampToValueAtTime(3, t0 + FIX1); lg.gain.setValueAtTime(46, t0 + TAPE); lg.gain.linearRampToValueAtTime(0, t0 + FIX1);
    lf.connect(lg); lg.connect(os.frequency); G.env(g, t0 + TAPE, .1, .05, FIX1 - TAPE, .5); os.connect(g); g.connect(o); os.start(t0 + TAPE); lf.start(t0 + TAPE); os.stop(t0 + FIX1 + .8); lf.stop(t0 + FIX1 + .8);
    for (i = 0; i < 9; i++) G.noise(ac, out, t0 + TAPE + .1 + i * .15, .05, 'bandpass', 2600, 900, .07, .004, 2);
    /* letras que se escriben: pitidos de sobreimpresión */
    for (i = 0; i < NL; i++) { G.tone(ac, lp, t0 + TY0 + i * TYS, .05, 'square', 1320, 1320, .05, .002); G.tone(ac, lp, t0 + TY0 + i * TYS, .08, 'square', [392, 440, 494, 587, 659, 784, 880][i], [392, 440, 494, 587, 659, 784, 880][i], .04, .002); }
    /* se ajusta: barrido que se cierra y acorde de sintetizador de los ochenta */
    G.noise(ac, o, t0 + FIX0, FIX1 - FIX0, 'bandpass', 5000, 600, .1, (FIX1 - FIX0) * .5, 3);
    G.tone(ac, o, t0 + FIX1, .5, 'sine', 150, 60, .45, .004);
    [130.81, 196, 261.63, 329.63, 392, 523.25].forEach(function (f, k) { G.tone(ac, lp, t0 + FIX1, 2, 'sawtooth', f, f, .028, .03, k % 2 ? 9 : -9); G.tone(ac, o, t0 + FIX1, 2, 'sine', f, f, .05, .03); });
    [523.25, 659.25, 783.99, 1046.5, 783.99, 1046.5, 1318.5].forEach(function (f, k) { G.tone(ac, lp, t0 + FIX1 + .12 + k * .085, .16, 'square', f, f, .035, .003); });
    G.noise(ac, o, t0 + FLAG + .08, .3, 'bandpass', 700, 3000, .07, .12, 1.5); G.bell(ac, o, t0 + FLAG + .2, 1568, .06, 1.6);
  };
  G.anims[10] = A;
})();
