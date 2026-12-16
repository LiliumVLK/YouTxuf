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

/* N5 · VAHO — una ventana de noche, con las luces de la ciudad desenfocadas detrás. Alguien echa el aliento y el
   cristal se empaña; un dedo dibuja el recuadro, la bandera y escribe «YouTxuf» en el vaho (chirría), y de las letras
   resbalan gotas. Al final el vaho se va y el rótulo queda encendido al otro lado del cristal */
(function () {
  var A = { name: 'Vaho', dur: 5.8, three: false, midAt: .8, real: true, bgL: '#8fb6dc' };   /* real: en tema claro no se pasa a negativo; tiene su versión de día */
  var S, P, NL = 7;
  var BR0 = .1, BR1 = .95, B0 = 1.0, B1 = 1.55, F0 = 1.6, F1 = 2.0, L0 = 2.05, LSTEP = .19, LD = .25, CLEAR0 = 3.75, CLEAR1 = 4.45, END0 = 5.2, END1 = 5.6;
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var u = S.u, W = e.W, H = e.H, r = G.rng(44), k, c, DAY = !!G.DAY;
    /* la ciudad desenfocada: se pinta una vez, pequeña (al estirarla queda aún más suave) */
    var sc = document.createElement('canvas'); sc.width = Math.ceil(W / 2); sc.height = Math.ceil(H / 2); c = sc.getContext('2d'); c.scale(.5, .5);
    var g = c.createLinearGradient(0, 0, 0, H); if (DAY) { g.addColorStop(0, '#3d7cc2'); g.addColorStop(.5, '#7db0e2'); g.addColorStop(.62, '#4f8a56'); g.addColorStop(1, '#33683f'); } else { g.addColorStop(0, '#050817'); g.addColorStop(.6, '#0f1736'); g.addColorStop(1, '#1b1430'); }
    c.fillStyle = g; c.fillRect(0, 0, W, H);
    var BK = DAY ? ['70,140,80', '95,165,95', '255,230,150', '255,255,255', '215,120,90', '60,120,70', '255,255,255'] : ['255,177,74', '255,90,90', '90,209,255', '255,224,138', '154,123,255', '109,255,176', '255,140,60'];
    for (k = 0; k < 30; k++) {
      var bx = r() * W, by = S.cy + (r() - .45) * H * .9, br = (9 + r() * 26) * u, col = BK[Math.floor(r() * BK.length)], al = DAY ? .16 + r() * .22 : .08 + r() * .16;
      c.fillStyle = 'rgba(' + col + ',' + al + ')'; c.beginPath(); c.arc(bx, by, br, 0, 7); c.fill();
      c.strokeStyle = 'rgba(' + col + ',' + (al * .9) + ')'; c.lineWidth = 1.2 * u; c.beginPath(); c.arc(bx, by, br - .6 * u, 0, 7); c.stroke();
    }
    /* la capa de vaho va a media resolución (es una mancha suave) */
    var fog = document.createElement('canvas'), fs = e.dpr * .5; fog.width = Math.ceil(W * fs); fog.height = Math.ceil(H * fs);
    /* gotitas de condensación, para estampar sobre el vaho */
    var dr = document.createElement('canvas'); dr.width = dr.height = 256; var dc = dr.getContext('2d');
    for (k = 0; k < 420; k++) { dc.fillStyle = 'rgba(255,255,255,' + (.05 + r() * .12) + ')'; dc.beginPath(); dc.arc(r() * 256, r() * 256, .4 + r() * 1.3, 0, 7); dc.fill(); }
    /* el reflejo del cristal no cambia: va ya pintado en el fondo */
    var rf = c.createLinearGradient(0, 0, W, H); rf.addColorStop(0, 'rgba(255,255,255,.07)'); rf.addColorStop(.35, 'rgba(255,255,255,0)'); rf.addColorStop(.6, 'rgba(255,255,255,0)'); rf.addColorStop(.7, 'rgba(255,255,255,.04)'); rf.addColorStop(.8, 'rgba(255,255,255,0)');
    c.fillStyle = rf; c.fillRect(0, 0, W, H);
    G.vignette(c, W, H, DAY ? .14 : .55);                      /* y el oscurecido de los bordes, también */
    P = { sc: sc, fog: fog, fs: fs, dr: dr, drips: [], full: null };
    var DX = [[S.left + 20 * u, S.floor, B1 + .2, 34], [S.left + 49 * u, S.floor, B1 + .5, 22], [S.cxs[0], S.base - 16 * u, L0 + .5, 46], [S.cxs[2] + 3 * u, S.base, L0 + LSTEP * 2 + .5, 28], [S.cxs[3], S.base, L0 + LSTEP * 3 + .45, 52], [S.cxs[5] - 4 * u, S.base, L0 + LSTEP * 5 + .5, 24], [S.cxs[6] - 2 * u, S.base, L0 + LSTEP * 6 + .5, 38]];
    DX.forEach(function (d) { P.drips.push({ x: d[0], y: d[1], t: d[2], len: d[3] * u }); });
  };
  /* por dónde va la yema del dedo al «rellenar» la letra i (zigzag de arriba abajo) */
  function finger(i, s) { return [S.cxs[i] + S.ws[i] * .36 * Math.sin(s * Math.PI * 3.2), S.top - 3 * u_() + (S.base - S.top + 8 * u_()) * s]; }
  function u_() { return S.u; }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, i, k;
    var end = G.smooth(G.prog(t, END0, END1)), clear = G.smooth(G.prog(t, CLEAR0, CLEAR1));
    c.drawImage(P.sc, 0, 0, W, H);
    /* el rótulo encendido, al otro lado del cristal (aparece al irse el vaho) */
    if (clear > 0) {
      c.save(); c.globalAlpha = clear;
      G.boxFlag(c, S, t, { flagT: CLEAR0 + .35, glow: 26 * clear, sq: .1 * G.damp(t, CLEAR0 + .35, .5, 14, 2) });
      c.shadowColor = G.DAY ? 'rgba(255,255,255,.95)' : 'rgba(190,215,255,.85)'; c.shadowBlur = 12 * u;
      for (i = 0; i < NL; i++) G.letter(c, S, i, { fill: G.DAY ? '#0f0f0f' : '#f4f7ff' });
      c.restore();
    }
    /* ---- capa de vaho ---- */
    if (clear < 1) {
      var f = P.fog.getContext('2d'), fs = P.fs;
      f.setTransform(1, 0, 0, 1, 0, 0); f.globalCompositeOperation = 'source-over'; f.globalAlpha = 1; f.clearRect(0, 0, P.fog.width, P.fog.height);
      f.setTransform(fs, 0, 0, fs, 0, 0);
      var bp = G.eOut(G.prog(t, BR0, BR1)), R = G.lerp(24 * u, S.diag * .62, bp), fa = (G.DAY ? .9 : .8) * G.clamp(bp * 3), FC = G.DAY ? '244,247,251,' : '206,216,232,';
      var fogBase = function (x) {
        var fg = x.createRadialGradient(W / 2, S.cy, 0, W / 2, S.cy, R); fg.addColorStop(0, 'rgba(' + FC + fa + ')'); fg.addColorStop(.72, 'rgba(' + FC + (fa * .92) + ')'); fg.addColorStop(1, 'rgba(' + FC + '0)');
        x.fillStyle = fg; x.fillRect(0, 0, W, H);
        x.globalCompositeOperation = 'source-atop'; x.fillStyle = x.createPattern(P.dr, 'repeat'); x.fillRect(0, 0, W, H);
      };
      if (bp < 1) fogBase(f);
      else {                                   /* el cristal ya empañado del todo no cambia: se guarda y se copia */
        if (!P.full) { P.full = document.createElement('canvas'); P.full.width = P.fog.width; P.full.height = P.fog.height; var fx = P.full.getContext('2d'); fx.setTransform(fs, 0, 0, fs, 0, 0); fogBase(fx); }
        f.drawImage(P.full, 0, 0, W, H);
      }
      /* lo que el dedo ha ido quitando */
      f.globalCompositeOperation = 'destination-out'; f.lineCap = 'round'; f.lineJoin = 'round'; f.strokeStyle = '#000'; f.fillStyle = '#000';
      var pb = G.eIO(G.prog(t, B0, B1));
      if (pb > 0) { f.save(); G.boxTf(f, S); f.lineWidth = 4.6; f.setLineDash([212 * pb, 400]); f.stroke(G.path('BOX')); f.restore(); }
      var pf = G.prog(t, F0, F1);
      if (pf > 0) {
        f.save(); G.boxTf(f, S); f.lineWidth = 3.2;
        var p1 = G.clamp(pf / .35), p2 = G.clamp((pf - .35) / .65);
        f.beginPath(); f.moveTo(46.8, 74); f.lineTo(46.8, 74 - 30.5 * p1); f.stroke();
        if (p2 > 0) { f.setLineDash([52 * p2, 200]); f.beginPath(); f.moveTo(47.8, 44.7); f.lineTo(64.2, 54.15); f.lineTo(47.8, 63.6); f.stroke(); }
        f.restore();
      }
      for (i = 0; i < NL; i++) {
        var lt = L0 + i * LSTEP, q = G.prog(t, lt, lt + LD);
        if (q <= 0) continue;
        f.save();
        if (q < 1) { f.beginPath(); for (k = 0; k <= 26 * q; k++) { var fp = finger(i, k / 26); f.moveTo(fp[0] + 7 * u, fp[1]); f.arc(fp[0], fp[1], 7 * u, 0, 6.2832); } f.clip(); }
        G.letter(f, S, i, { fill: '#000' });
        f.restore();
      }
      /* gotas que resbalan dejando su rastro limpio */
      f.lineWidth = 1.7 * u;
      for (k = 0; k < P.drips.length; k++) {
        var d = P.drips[k], dq = G.prog(t, d.t, d.t + 1.5); if (dq <= 0) continue;
        var dl = d.len * (dq < .5 ? 2 * dq * dq : 1 - Math.pow(-2 * dq + 2, 2) / 2);
        f.beginPath(); f.moveTo(d.x, d.y - 2 * u); f.quadraticCurveTo(d.x + Math.sin(k) * 1.5 * u, d.y + dl * .5, d.x + Math.sin(k * 2.3) * 1.2 * u, d.y + dl); f.stroke();
      }
      c.save(); c.globalAlpha = 1 - clear; c.drawImage(P.fog, 0, 0, W, H); c.restore();
      /* la gota al final de cada rastro, y la yema del dedo sobre el cristal */
      for (k = 0; k < P.drips.length; k++) {
        d = P.drips[k]; dq = G.prog(t, d.t, d.t + 1.5); if (dq <= 0) continue;
        dl = d.len * (dq < .5 ? 2 * dq * dq : 1 - Math.pow(-2 * dq + 2, 2) / 2);
        var gx = d.x + Math.sin(k * 2.3) * 1.2 * u, gy = d.y + dl;
        c.globalAlpha = (1 - clear) * .8; c.fillStyle = 'rgba(225,235,250,.55)'; c.beginPath(); c.ellipse(gx, gy, 1.5 * u, 2.1 * u, 0, 0, 7); c.fill();
        c.fillStyle = 'rgba(255,255,255,.9)'; c.beginPath(); c.arc(gx - .4 * u, gy - .6 * u, .5 * u, 0, 7); c.fill(); c.globalAlpha = 1;
      }
      var tip = null;
      if (t >= B0 && t < B1) { var a = -Math.PI * .5 + pb * 6.2832; tip = [S.bx + Math.cos(a) * 30 * u, S.cy + Math.sin(a) * 20 * u]; }
      else if (t >= F0 && t < F1) tip = [S.left + (24.8 + 14 * G.clamp((pf - .35) / .35)) * u, S.cy + (20 - 30.5 * G.clamp(pf / .35)) * u];
      else for (i = 0; i < NL; i++) { lt = L0 + i * LSTEP; if (t >= lt && t < lt + LD) tip = finger(i, (t - lt) / LD); }
      if (tip) { var tg = c.createRadialGradient(tip[0], tip[1], 0, tip[0], tip[1], 9 * u); tg.addColorStop(0, 'rgba(255,225,205,.5)'); tg.addColorStop(.6, 'rgba(255,225,205,.22)'); tg.addColorStop(1, 'rgba(255,225,205,0)'); c.fillStyle = tg; c.beginPath(); c.arc(tip[0], tip[1], 9 * u, 0, 7); c.fill(); }
    }
    G.toApp(c, e, S, end);
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 2.8, .35); rv.output.connect(out); var o = rv.input, i, r = G.rng(19);
    /* lluvia fuera y ciudad lejana */
    G.noise(ac, out, t0, 5.6, 'highpass', 3500, 3500, .03, .6); G.noise(ac, out, t0, 5.6, 'lowpass', 220, 180, .08, .8);
    for (i = 0; i < 40; i++) G.noise(ac, out, t0 + r() * 5.2, .012, 'bandpass', 2500 + r() * 3000, 2000, .03 + r() * .03, .001, 4);
    /* el aliento: «haaa» */
    G.noise(ac, o, t0 + BR0, BR1 - BR0, 'bandpass', 1100, 520, .22, .3, 1.1); G.noise(ac, o, t0 + BR0, BR1 - BR0, 'lowpass', 500, 300, .1, .3);
    /* el dedo chirriando en el cristal */
    var sq = function (t, dur, f0, f1, v) { G.tone(ac, o, t, dur, 'sawtooth', f0, f1, v * .25, dur * .3); G.noise(ac, o, t, dur, 'bandpass', f0 * 2, f1 * 2, v, dur * .3, 9); };
    sq(t0 + B0, .28, 620, 880, .08); sq(t0 + B0 + .28, .26, 900, 640, .08); sq(t0 + F0, .14, 700, 1000, .07); sq(t0 + F0 + .16, .22, 1050, 760, .07);
    for (i = 0; i < NL; i++) sq(t0 + L0 + i * LSTEP, LD - .04, 640 + (i * 97) % 300, 900 + (i * 61) % 260, .075);
    /* gotas */
    [B1 + .9, L0 + .9, L0 + 1.3, L0 + 1.75, L0 + 2.05].forEach(function (d, k) { G.pop(ac, o, t0 + d, .07, 900 + k * 170); });
    /* el vaho se va y el rótulo se enciende: acorde suave y campanita */
    [220, 277.18, 329.63, 440, 659.25].forEach(function (f, k) { G.tone(ac, o, t0 + CLEAR0, 1.8, 'sine', f, f, .06, .5); G.tone(ac, o, t0 + CLEAR0, 1.8, 'triangle', f * 2, f * 2, .014, .6, k % 2 ? 5 : -5); });
    G.noise(ac, o, t0 + CLEAR0, .7, 'bandpass', 600, 2400, .04, .4, 1);
    G.pop(ac, o, t0 + CLEAR0 + .35, .16, 520); G.bell(ac, o, t0 + CLEAR0 + .45, 1318.5, .07, 2); G.bell(ac, o, t0 + CLEAR0 + .62, 1760, .05, 2);
  };
  G.anims[21] = A;
})();
