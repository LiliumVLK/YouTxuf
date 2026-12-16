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

/* N4 · TOSTADORA — una tostadora retro: baja la palanca, tic-tac, se pone al rojo y tiembla… ¡clac! Salta el recuadro
   dando una voltereta como una tostada y cae en su sitio; detrás, una a una, saltan las siete letras recién tostadas
   (doraditas y humeantes) y se van enfriando; la bandera sale con el último «ding» */
(function () {
  var A = { name: 'Tostadora', dur: 5.8, three: false, midAt: .82, bg: '#fff' };
  var S, P, NL = 7;
  var LEV = .25, POP0 = 1.7, BFLY = .8, L0 = 2.3, LSTEP = .14, LFLY = .62, FLAG = L0 + LSTEP * 6 + LFLY + .28, END0 = 5.2, END1 = 5.6;
  function mix(a, b, f) { return 'rgb(' + Math.round(a[0] + (b[0] - a[0]) * f) + ',' + Math.round(a[1] + (b[1] - a[1]) * f) + ',' + Math.round(a[2] + (b[2] - a[2]) * f) + ')'; }
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var r = G.rng(14), k;
    P = { ty: S.floor + 62 * S.u, tw: 132 * S.u, th: 66 * S.u, crumbs: [], steam: [] };
    for (k = 0; k < 8; k++) P.crumbs.push(G.sparksMake(9, 20 + k, 50, 190, true));
    for (k = 0; k < 16; k++) P.steam.push({ x: (r() - .5) * 90 * S.u, d: r() * 2.2, v: (22 + r() * 22) * S.u, r: (5 + r() * 7) * S.u, w: (r() - .5) * 26 * S.u });
  };
  function toaster(c, t, e, glow, lever) {
    var u = S.u, x = e.W / 2, y = P.ty, w = P.tw, h = P.th, COL = '#58c9b4';
    G.kShadow(c, x, y + h + 4 * u, w * .62, 1);
    /* patas */
    c.fillStyle = '#2b2e36'; c.beginPath(); c.roundRect(x - w * .4, y + h - 2 * u, 16 * u, 7 * u, 2 * u); c.roundRect(x + w * .4 - 16 * u, y + h - 2 * u, 16 * u, 7 * u, 2 * u); c.fill();
    /* cuerpo */
    var g = c.createLinearGradient(0, y, 0, y + h); g.addColorStop(0, G.shade(COL, .28)); g.addColorStop(.5, COL); g.addColorStop(1, G.shade(COL, -.22));
    c.fillStyle = g; c.beginPath(); c.roundRect(x - w / 2, y, w, h, [20 * u, 20 * u, 9 * u, 9 * u]); c.fill();
    /* tapa cromada con la ranura (al rojo cuando calienta) */
    var cg = c.createLinearGradient(0, y - 2 * u, 0, y + 12 * u); cg.addColorStop(0, '#f4f6fa'); cg.addColorStop(.6, '#c2c8d2'); cg.addColorStop(1, '#8e96a3');
    c.fillStyle = cg; c.beginPath(); c.roundRect(x - w / 2 + 6 * u, y - 2 * u, w - 12 * u, 13 * u, 6 * u); c.fill();
    c.fillStyle = '#1a1c21'; c.beginPath(); c.roundRect(x - w / 2 + 16 * u, y + .5 * u, w - 32 * u, 5.5 * u, 2.5 * u); c.fill();
    if (glow > 0) { c.fillStyle = 'rgba(255,' + Math.round(90 + 90 * glow) + ',20,' + (.95 * glow) + ')'; c.beginPath(); c.roundRect(x - w / 2 + 17 * u, y + 1.4 * u, w - 34 * u, 3.8 * u, 1.8 * u); c.fill(); }
    /* brillo, rueda y cara simpática */
    c.fillStyle = 'rgba(255,255,255,.3)'; c.beginPath(); c.roundRect(x - w / 2 + 9 * u, y + 16 * u, 7 * u, h - 30 * u, 3.5 * u); c.fill();
    c.fillStyle = '#f4f6fa'; c.beginPath(); c.arc(x + w / 2 - 22 * u, y + h - 18 * u, 8 * u, 0, 7); c.fill();
    c.strokeStyle = '#2b2e36'; c.lineWidth = 1.8 * u; c.lineCap = 'round'; c.beginPath(); c.moveTo(x + w / 2 - 22 * u, y + h - 18 * u); c.lineTo(x + w / 2 - 22 * u + Math.cos(-2.2 + glow * 3.4) * 5.5 * u, y + h - 18 * u + Math.sin(-2.2 + glow * 3.4) * 5.5 * u); c.stroke();
    var blink = (t % 2.3) > 2.18 ? .15 : 1, happy = t >= POP0;
    c.fillStyle = '#20232a'; c.beginPath(); c.ellipse(x - 17 * u, y + 30 * u, 3.4 * u, 3.4 * u * blink, 0, 0, 7); c.ellipse(x + 11 * u, y + 30 * u, 3.4 * u, 3.4 * u * blink, 0, 0, 7); c.fill();
    c.strokeStyle = '#20232a'; c.lineWidth = 2 * u; c.beginPath();
    if (happy) c.arc(x - 3 * u, y + 37 * u, 8 * u, .2, Math.PI - .2); else { c.moveTo(x - 8 * u, y + 43 * u); c.lineTo(x + 2 * u, y + 43 * u); }
    c.stroke();
    c.fillStyle = 'rgba(255,120,120,.4)'; c.beginPath(); c.arc(x - 27 * u, y + 38 * u, 4 * u, 0, 7); c.arc(x + 21 * u, y + 38 * u, 4 * u, 0, 7); c.fill();
    /* palanca */
    var ly = y + 14 * u + lever * 30 * u;
    c.fillStyle = '#1a1c21'; c.beginPath(); c.roundRect(x + w / 2 - 4 * u, y + 12 * u, 3.4 * u, 38 * u, 1.7 * u); c.fill();
    c.fillStyle = '#2b2e36'; c.beginPath(); c.roundRect(x + w / 2 - 6 * u, ly, 15 * u, 8 * u, 3 * u); c.fill();
    c.fillStyle = 'rgba(255,255,255,.25)'; c.fillRect(x + w / 2 - 3 * u, ly + 1.4 * u, 9 * u, 1.4 * u);
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, i, k;
    var end = G.smooth(G.prog(t, END0, END1));
    G.kBg(c, W, H, S);
    var heat = G.prog(t, LEV + .1, POP0) * (t < POP0 ? 1 : Math.max(0, 1 - (t - POP0) / 1.2));
    var lever = t < POP0 ? G.eOut(G.prog(t, LEV, LEV + .12)) : 1 - G.eOut(G.prog(t, POP0, POP0 + .08));
    var shake = t < POP0 ? Math.sin(t * 70) * 1.6 * u * G.prog(t, LEV + .3, POP0) * G.prog(t, LEV + .3, POP0) : 0;
    var hop = 0; hop += 12 * u * G.damp(t, POP0, .5, 13, 1.6); for (i = 0; i < NL; i++) hop += 3.5 * u * G.damp(t, L0 + i * LSTEP, .22, 12, 1.5);
    var slot = P.ty - hop;
    /* --- lo que salta: se pinta recortado por encima de la ranura, y la tostadora va delante --- */
    c.save(); c.beginPath(); c.rect(0, 0, W, slot + 3 * u); c.clip();
    /* sombras en el «suelo» del rótulo */
    var bq = G.prog(t, POP0, POP0 + BFLY);
    if (bq > 0) {
      var be = G.eIO(bq), bx = G.lerp(W / 2 - 22 * u, S.bx, be), by = G.lerp(slot + 30 * u, S.cy, be) - Math.sin(bq * Math.PI) * 95 * u;
      var cool = G.prog(t, POP0 + BFLY, POP0 + BFLY + .9), sq = .22 * G.damp(t, POP0 + BFLY, .5, 15, 2);
      if (bq >= 1) G.kShadow(c, S.bx, S.floor + 3 * u, 36 * u, 1);
      c.save(); c.translate(bx - S.bx, by - S.cy);
      c.translate(S.bx, S.cy); c.rotate((1 - be) * -Math.PI * 2); c.scale(.62 + .38 * G.eOut(bq), .62 + .38 * G.eOut(bq)); c.translate(-S.bx, -S.cy);
      G.boxFlag(c, S, t, { flagT: FLAG, sq: sq + .14 * G.damp(t, FLAG, .5, 14, 2), boxColor: mix([196, 104, 30], [255, 0, 0], G.smooth(cool)) });
      c.restore();
    }
    for (i = 0; i < NL; i++) {
      var lt = L0 + i * LSTEP, q = G.prog(t, lt, lt + LFLY);
      if (q <= 0) continue;
      var le = G.eIO(q), x0 = W / 2 + (i - 3) * 9 * u, lx = G.lerp(x0, S.cxs[i], le), ly = G.lerp(slot + 34 * u, S.base, le) - Math.sin(q * Math.PI) * (78 + (i % 3) * 12) * u;
      var lc = G.prog(t, lt + LFLY, lt + LFLY + 1), ls = .3 * G.damp(t, lt + LFLY, .45, 15, 2);
      var hopL = -7 * u * Math.sin(G.clamp((t - FLAG - .25 - i * .04) / .32) * Math.PI);
      if (q >= 1) G.kShadow(c, S.cxs[i], S.floor + 3 * u, S.ws[i] * .7, .9);
      G.letter(c, S, i, { dx: lx - S.cxs[i], dy: ly - S.base + hopL, rot: (1 - le) * (i % 2 ? 1 : -1) * Math.PI * 2, sy: 1 - ls, sx: 1 + ls * .5, fill: mix([190, 108, 36], [22, 22, 26], G.smooth(lc)) });
      G.sparks(c, P.crumbs[i + 1], x0, slot, t - lt, u, ['#c8792b', '#e2a55a', '#8a4f1d'], 420);
    }
    G.sparks(c, P.crumbs[0], W / 2 - 22 * u, slot, t - POP0, u, ['#c8792b', '#e2a55a', '#8a4f1d'], 420);
    c.restore();
    /* humo de recién tostado */
    for (k = 0; k < P.steam.length; k++) {
      var sm = P.steam[k], sq2 = t - POP0 - sm.d; if (sq2 <= 0 || sq2 > 1.6) continue;
      c.globalAlpha = .16 * Math.sin(sq2 / 1.6 * Math.PI); c.fillStyle = '#9aa3b2'; c.beginPath(); c.arc(W / 2 + sm.x + Math.sin(sq2 * 3 + k) * 6 * u + sm.w * sq2, slot - 4 * u - sm.v * sq2, sm.r * (.6 + sq2 * .7), 0, 7); c.fill();
    }
    c.globalAlpha = 1;
    /* resplandor de la ranura mientras calienta */
    if (heat > 0 && t < POP0 + .3) { var hg = c.createRadialGradient(W / 2, slot, 0, W / 2, slot, 70 * u); hg.addColorStop(0, 'rgba(255,130,30,' + (.3 * heat) + ')'); hg.addColorStop(1, 'rgba(255,130,30,0)'); c.save(); c.translate(0, slot); c.scale(1, .45); c.translate(0, -slot); c.fillStyle = hg; c.fillRect(W / 2 - 80 * u, slot - 80 * u, 160 * u, 80 * u); c.restore(); }
    c.save(); c.translate(shake, -hop); toaster(c, t, e, heat, lever); c.restore();
    G.kFinish(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.5, .2); rv.output.connect(out); var o = rv.input, i;
    /* palanca, resistencia calentándose y temporizador que se acelera */
    G.noise(ac, o, t0 + LEV, .05, 'bandpass', 1500, 600, .3, .002, 2); G.tone(ac, o, t0 + LEV + .1, .06, 'sine', 240, 120, .3, .002);
    G.tone(ac, out, t0 + LEV + .15, POP0 - LEV - .15, 'sawtooth', 50, 62, .035, .5); G.noise(ac, out, t0 + LEV + .15, POP0 - LEV - .15, 'bandpass', 300, 900, .03, 1, 1);
    var tk = t0 + LEV + .22, gap = .2, n = 0; while (tk < t0 + POP0 - .04) { G.tone(ac, o, tk, .025, 'square', n % 2 ? 2100 : 1700, 1500, .05, .001); tk += gap; gap = Math.max(.05, gap * .86); n++; }
    /* ¡clac! muelle, «ding» y la tostada dando la voltereta */
    G.noise(ac, o, t0 + POP0, .05, 'bandpass', 2200, 800, .4, .001, 2); G.boing(ac, o, t0 + POP0, 260, .3, .55); G.bell(ac, o, t0 + POP0 + .02, 1760, .16, 1.8);
    G.slide(ac, o, t0 + POP0 + .05, BFLY - .15, 420, 880, .05);
    G.tone(ac, o, t0 + POP0 + BFLY, .14, 'sine', 170, 80, .4, .003);
    /* las letras: «pop» al saltar, silbidito y nota al caer */
    var SC = [523.25, 587.33, 659.25, 783.99, 880, 1046.5, 1174.66];
    for (i = 0; i < NL; i++) { var lt = t0 + L0 + i * LSTEP; G.pop(ac, o, lt, .26, 300 + i * 45); G.slide(ac, o, lt + .04, LFLY - .12, 700 + i * 40, 1100 + i * 60, .018); G.xylo(ac, o, lt + LFLY, SC[i], .15); G.tone(ac, o, lt + LFLY, .08, 'sine', 150, 90, .13, .003); }
    /* bandera y «ding» final */
    G.pop(ac, o, t0 + FLAG, .24, 500); G.horn(ac, o, t0 + FLAG + .05, 523.25, .09, .35);
    G.bell(ac, o, t0 + FLAG + .3, 2093, .13, 2); [523.25, 659.25, 783.99].forEach(function (f) { G.tone(ac, o, t0 + FLAG + .3, 1, 'triangle', f, f, .05, .01); });
  };
  G.anims[20] = A;
})();
