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

/* JUGUETE 1 · BLOQUES — el arcade de bloques, pero de juguete: sobre blanco infinito caen cubitos blandos de colores
   que rebotan y se apilan formando el rótulo; al completarse explotan como pompas, de izquierda a derecha, y debajo
   queda el rótulo liso. Brota la bandera con una trompetilla y cae confeti */
(function () {
  var A = { name: 'Bloques de juguete', dur: 5.8, three: false, midAt: .86, bg: '#fff' };
  var S, P, NL = 7;
  var F0 = .22, FSPAN = 1.6, FALL = .42, DONE = F0 + FSPAN + FALL + .1, POP0 = DONE + .42, POP1 = POP0 + .62, FLAG = POP1 + .02, END0 = 5.2, END1 = 5.6;
  var CL = { unf0: FLAG + .12, unf1: FLAG + .62, land: FLAG + .98, calm: FLAG + 1.75 };   /* tela de la bandera, como en la animación de la app */
  A.setup = A.resize = function (e) {
    S = G.lock(e);
    var cs = Math.max(3, 4.6 * S.u), cv = G.lockCanvas(e, S, '#ffffff', { pole: false, flag: false, skull: false }), cx = cv.getContext('2d');
    var x0 = S.left - cs * .5, y1 = S.floor, rows = Math.ceil(50 * S.u / cs), y0 = y1 - rows * cs, cols = Math.ceil((S.total + cs) / cs), cells = [], r = G.rng(12);
    var img = cx.getImageData(0, 0, cv.width, cv.height), d = img.data, dpr = e.dpr;
    for (var cx2 = 0; cx2 < cols; cx2++) {
      var n = 0;
      for (var ry = rows - 1; ry >= 0; ry--) {
        var px = Math.round((x0 + (cx2 + .5) * cs) * dpr), py = Math.round((y0 + (ry + .5) * cs) * dpr);
        if (px < 0 || py < 0 || px >= img.width || py >= img.height) continue;
        var k = (py * img.width + px) * 4;
        if (d[k + 3] < 120) continue;
        var red = d[k] > 150 && d[k + 1] < 110, xc = x0 + (cx2 + .5) * cs, li = 0;
        if (!red) for (var q = 0; q < NL; q++) if (xc >= S.tx + S.xs[q] - 1) li = q;
        cells.push({ red: red, x: x0 + cx2 * cs, y: y0 + ry * cs, col: red ? '#ff1414' : G.KC[li], t: F0 + (cx2 / cols) * FSPAN + n * .03 + r() * .06, wob: (r() - .5) * 26 * S.u, pt: red ? POP0 : POP0 + .1 + (cx2 / cols) * (POP1 - POP0 - .1) + r() * .04 });
        n++;
      }
    }
    /* trama de tela sobre la bandera (se pinta una sola vez en la textura que usa la tela) */
    [true, false].forEach(function (sk) {
      var tx = G.flagTex(sk, 360);
      if (tx._weave) return; tx._weave = 1;
      var tc = tx.getContext('2d'); tc.save(); tc.setTransform(1, 0, 0, 1, 0, 0); tc.globalCompositeOperation = 'source-atop';
      tc.strokeStyle = 'rgba(255,40,40,.2)'; tc.lineWidth = 1;
      for (var q2 = -tx.height; q2 < tx.width + tx.height; q2 += 9) { tc.beginPath(); tc.moveTo(q2, 0); tc.lineTo(q2 + tx.height * .6, tx.height); tc.stroke(); tc.beginPath(); tc.moveTo(q2, tx.height); tc.lineTo(q2 + tx.height * .6, 0); tc.stroke(); }
      for (q2 = 0; q2 < tx.height; q2 += 9) { tc.beginPath(); tc.moveTo(0, q2); tc.lineTo(tx.width, q2); tc.stroke(); }
      tc.restore();
      if (sk) { tc.save(); var kx = tx.width / G.FLAG_REGION[2]; tc.setTransform(kx, 0, 0, kx, -G.FLAG_REGION[0] * kx, -G.FLAG_REGION[1] * kx); G.drawSkull(tc); tc.restore(); }
    });
    cells.sort(function (a, b) { return a.t - b.t; });
    /* OPTIMIZACIÓN: cada color de cubito se pinta una sola vez (sello) y luego solo se estampa */
    var spr = {}, sp = Math.ceil(cs * e.dpr) + 2;
    cells.forEach(function (ce) {
      if (spr[ce.col]) return;
      var sc = document.createElement('canvas'); sc.width = sc.height = sp; var sx = sc.getContext('2d'); sx.scale(sp / cs, sp / cs); block(sx, 0, 0, cs, ce.col, 1, 1); spr[ce.col] = sc;
    });
    /* los cubitos ya posados se guardan en una capa: no se vuelven a pintar uno a uno en cada fotograma */
    var layer = document.createElement('canvas'); layer.width = e.c2.width; layer.height = e.c2.height;
    /* el fondo (blanco + sombra del suelo) también se pinta una sola vez */
    var bg = document.createElement('canvas'); bg.width = Math.ceil(e.W / 2); bg.height = Math.ceil(e.H / 2);
    var bgc = bg.getContext('2d'); bgc.scale(.5, .5); G.kBg(bgc, e.W, e.H, S);
    var ck = S.u * e.dpr, ccv = document.createElement('canvas'); ccv.width = Math.ceil(30 * ck); ccv.height = Math.ceil(34 * ck);
    P = { spr: spr, layer: layer, lc: layer.getContext('2d'), baked: 0, lastT: -1, bg: bg, dpr: e.dpr, clothCv: ccv, clothK: ck, cs: cs, cells: cells, cols: cols, conf: G.kConfMake(70, S, e.W, 5, FLAG + .05, 1.0), stars: [] };
    for (var i = 0; i < 12; i++) P.stars.push({ a: r() * 6.283, v: (60 + r() * 90) * S.u, s: (3 + r() * 4) * S.u, c: i % 7 });
  };
  function block(c, x, y, s, col, sx, sy) {               /* cubito blando: cara, brillo arriba y borde más oscuro abajo */
    c.save(); c.translate(x + s / 2, y + s); c.scale(sx, sy); c.translate(-s / 2, -s);
    var rr = s * .26, g = s * .06;
    c.fillStyle = G.shade(col, -.2); c.beginPath(); c.roundRect(g, g + s * .08, s - 2 * g, s - 2 * g, rr); c.fill();
    c.fillStyle = col; c.beginPath(); c.roundRect(g, g, s - 2 * g, s - 2 * g - s * .06, rr); c.fill();
    c.fillStyle = 'rgba(255,255,255,.45)'; c.beginPath(); c.roundRect(g + s * .14, g + s * .12, s * .34, s * .16, s * .08); c.fill();
    c.restore();
  }
  /* el logo liso: recuadro nítido, mástil con su sombra, bandera de tela que se despliega ondeando y calavera que cae */
  function logo(c, t, anim) {
    var u = S.u, snap = anim ? 1 + .16 * G.damp(t, POP0, .5, 13, 2) : 1;
    c.save();
    c.translate(S.bx, S.floor); c.scale(snap, 2 - snap); c.translate(-S.bx, -S.floor);
    G.boxTf(c, S);
    /* recuadro con un punto de volumen: luz suave arriba y borde algo más oscuro abajo */
    c.fillStyle = '#f00'; c.fill(G.path('BOX'));
    c.save(); c.clip(G.path('BOX'));
    var g = c.createLinearGradient(0, 31.5, 0, 76.5); g.addColorStop(0, 'rgba(255,255,255,.13)'); g.addColorStop(.35, 'rgba(255,255,255,0)'); g.addColorStop(.75, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,.16)');
    c.fillStyle = g; c.fillRect(20, 30, 70, 50);
    if (anim) { var fl = 1 - G.prog(t, POP0, POP0 + .22); if (fl > 0) { c.fillStyle = 'rgba(255,255,255,' + (fl * .8) + ')'; c.fillRect(20, 30, 70, 50); } }
    c.restore();
    /* mástil */
    var pp = G.eOut(G.prog(t, FLAG, FLAG + .26));
    if (pp > 0) { var tp = 76.5 - (76.5 - 42.3) * pp; c.save(); c.beginPath(); c.rect(44, tp, 6, 77 - tp); c.clip(); c.fillStyle = 'rgba(0,0,0,.15)'; c.fill(G.path('POLE_SH')); c.fillStyle = '#fff'; c.fill(G.path('POLE')); c.restore(); }
    /* bandera de tela y calavera */
    if (t >= CL.unf0) {
      var cl = G.clothAt(t, CL);
      /* OPTIMIZACIÓN: la tela se pinta en un lienzo pequeño aparte, a tiras verticales (24 estampados en vez de 280
         triángulos recortados), solo una vez por fotograma y ninguna cuando ya está quieta */
      var cv = P.clothCv, k = P.clothK, still = t >= CL.calm;
      if (P.clothT !== t && !(still && P.clothStill)) {
        var cc = cv.getContext('2d'), img = G.flagTex(t >= CL.land, 360), R = G.FLAG_REGION, NS = 24, al = G.prog(t, CL.unf0, CL.unf0 + .14), i2;
        cc.setTransform(1, 0, 0, 1, 0, 0); cc.clearRect(0, 0, cv.width, cv.height); cc.setTransform(k, 0, 0, k, -42 * k, -38 * k);
        cc.globalAlpha = al; cc.globalCompositeOperation = 'source-over';
        var prev = [G.cloth(cl, R[0], R[1]), G.cloth(cl, R[0], R[1] + R[3])], sh = [];
        for (i2 = 1; i2 <= NS; i2++) {
          var bx = R[0] + R[2] * i2 / NS, a2 = G.cloth(cl, bx, R[1]), b2 = G.cloth(cl, bx, R[1] + R[3]);
          var x0 = prev[0][0], x1 = a2[0], yt = (prev[0][1] + a2[1]) / 2, yb = (prev[1][1] + b2[1]) / 2;
          cc.drawImage(img, (i2 - 1) * img.width / NS, 0, img.width / NS, img.height, x0 - .03, yt, x1 - x0 + .06, yb - yt);
          sh.push([x0, x1, yt, yb, G.clamp(1 - cl.amp * (.1 + .2 * (prev[0][2] + a2[2]) / 2) - (1 - cl.unf) * .15, .55, 1)]);
          prev = [a2, b2];
        }
        cc.globalAlpha = 1; cc.globalCompositeOperation = 'source-atop';               /* pliegues: sombra solo sobre la tela */
        for (i2 = 0; i2 < NS; i2++) if (sh[i2][4] < .985) { cc.fillStyle = 'rgba(0,0,0,' + (1 - sh[i2][4]) + ')'; cc.fillRect(sh[i2][0] - .03, sh[i2][2] - 1, sh[i2][1] - sh[i2][0] + .06, sh[i2][3] - sh[i2][2] + 2); }
        cc.globalCompositeOperation = 'source-over';
        P.clothT = t; P.clothStill = still;
      }
      c.drawImage(cv, 42, 38, 30, 34);
      /* la calavera cae desde delante: grande y transparente al principio, con su sombra (sin filtros de desenfoque, que son caros) */
      if (t >= CL.land - .5 && t < CL.land) {
        var dp = G.prog(t, CL.land - .5, CL.land), z = 1 - dp * dp, sk = G.cloth(cl, G.SKX, G.SKY), si = G.skullTex(), RR = G.FLAG_REGION;
        c.save(); c.globalAlpha = .28 * dp; c.fillStyle = '#000'; c.beginPath(); c.ellipse(sk[0] + z * 2.6, sk[1] + z * 3.4, 2.6 * (1 + z * 1.4), 2.4 * (1 + z * 1.4), 0, 0, 7); c.fill(); c.restore();
        c.save(); c.translate(sk[0], sk[1] - z * 2.5); c.rotate(-16 * z * Math.PI / 180); c.scale(1 / (1 - .9 * z), 1 / (1 - .9 * z)); c.translate(-G.SKX, -G.SKY);
        c.globalAlpha = G.clamp(dp / .14) * (1 - .35 * z); c.drawImage(si, RR[0], RR[1], RR[2], RR[3]); c.restore();
      }
    }
    c.restore();
  }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H, u = S.u, cs = P.cs, k, i;
    var end = G.smooth(G.prog(t, END0, END1));
    c.drawImage(P.bg, 0, 0, W, H);
    /* cuántos han caído ya: están ordenados por hora de salida, así que basta avanzar un contador */
    if (t < P.lastT) { P.baked = 0; P.lc.setTransform(1, 0, 0, 1, 0, 0); P.lc.clearRect(0, 0, P.layer.width, P.layer.height); P.nLand = 0; }
    P.lastT = t;
    var nl = P.nLand || 0; while (nl < P.cells.length && t >= P.cells[nl].t + FALL) nl++; P.nLand = nl;
    var built = nl / P.cells.length, useLayer = t < POP0 - .16;
    if (useLayer) while (P.baked < P.cells.length && t >= P.cells[P.baked].t + FALL + .32) {
      var bc = P.cells[P.baked++]; P.lc.setTransform(P.dpr, 0, 0, P.dpr, 0, 0); P.lc.drawImage(P.spr[bc.col], bc.x, bc.y, cs, cs);
    }
    /* salto de alegría de todo el montón al completarse, y botecito final */
    var hopT = G.prog(t, DONE, DONE + .36), hop = hopT > 0 && hopT < 1 ? 16 * u * Math.sin(hopT * Math.PI) : 0;
    var land = .1 * G.damp(t, DONE + .36, .35, 14, 2), breathe = 1 + .03 * G.damp(t, CL.land, .5, 12, 2);
    G.kShadow(c, W / 2, S.floor + 5 * u, (S.total * .62) * (.3 + .7 * built) * (1 - hop / (60 * u)), .9 * Math.min(1, built * 3));

    c.save();
    c.translate(W / 2, S.floor - hop); c.scale((1 + land * .5) * breathe, (1 - land) * breathe); c.translate(-W / 2, -S.floor);
    /* el recuadro: los cubitos rojos se aprietan y de golpe son una pieza lisa y nítida, que rebota */
    if (t >= POP0) logo(c, t, 1);
    /* las letras lisas van quedando al descubierto donde ya han explotado sus cubitos */
    var popx = t >= POP0 + .1 ? S.tx - cs + (S.tw + 2 * cs) * G.prog(t, POP0 + .1, POP1) : -1;
    if (popx > 0) {
      c.save(); c.beginPath(); c.rect(0, 0, popx, H); c.clip();
      for (i = 0; i < NL; i++) { var lj = 9 * u * Math.sin(G.clamp((t - (POP1 + .1 + i * .05)) / .3) * Math.PI); G.letter(c, S, i, { fill: G.INK, dy: -lj }); }
      c.restore();
    }
    /* cubitos */
    if (useLayer && P.baked) c.drawImage(P.layer, 0, 0, W, H);
    for (k = useLayer ? P.baked : 0; k < P.cells.length; k++) {
      var ce = P.cells[k];
      if (t < ce.t) break;                                    /* los siguientes aún no han salido */
      var pq = t - ce.pt;
      if (pq >= (ce.red ? 0 : .16)) continue;                 /* ya explotó (los rojos se funden de golpe) */
      var p = G.prog(t, ce.t, ce.t + FALL), y = ce.y - (ce.y + cs * 3) * (1 - p * p), x = ce.x + ce.wob * (1 - p) * Math.sin(p * 5);
      var sq = .34 * G.damp(t, ce.t + FALL, .3, 16, 2), sx = 1 + sq * .6, sy = 1 - sq;
      if (p < 1) { sy = 1 + .25 * p; sx = 1 - .1 * p; }
      if (ce.red && t > POP0 - .16) { var sn = 1 + .2 * G.eIn(G.prog(t, POP0 - .16, POP0)); sx *= sn; sy *= sn; }
      if (pq > 0) { var pk = 1 + 1.1 * pq / .16; c.globalAlpha = 1 - pq / .16; sx *= pk; sy *= pk; y -= cs * (pk - 1) * .5; }
      if (sx === 1 && sy === 1) c.drawImage(P.spr[ce.col], x, y, cs, cs);
      else { var bw = cs * sx, bh = cs * sy; c.drawImage(P.spr[ce.col], x + cs / 2 - bw / 2, y + cs - bh, bw, bh); }
      c.globalAlpha = 1;
      if (pq > 0) { c.strokeStyle = ce.col; c.globalAlpha = (1 - pq / .16) * .8; c.lineWidth = .7 * u; c.beginPath(); c.arc(ce.x + cs / 2, ce.y + cs / 2, cs * (.6 + 1.2 * pq / .16), 0, 7); c.stroke(); c.globalAlpha = 1; }
    }
    c.restore();

    /* «¡TXUF!» con estrellas */
    var bq = G.prog(t, DONE + .02, POP0 + .25);
    if (bq > 0 && bq < 1) {
      var bs = G.back(G.clamp(bq * 3.2), 3) * (1 - G.eIn(G.clamp((bq - .78) / .22)));
      c.save(); c.translate(W / 2, S.cy - 52 * u - hop * .6); c.rotate(-.06 + .05 * Math.sin(t * 14)); c.scale(bs, bs);
      c.font = G.FONT(22 * u); c.textAlign = 'center'; c.textBaseline = 'middle';
      var wd = '¡TXUF!', xw = -c.measureText(wd).width / 2;
      c.textAlign = 'left';
      for (i = 0; i < wd.length; i++) { c.fillStyle = G.KC[(i + 1) % 7]; c.fillText(wd[i], xw, Math.sin(t * 16 + i) * 1.5 * u); xw += c.measureText(wd[i]).width; }
      c.restore();
      for (i = 0; i < P.stars.length; i++) { var st = P.stars[i], sq2 = G.clamp(bq * 1.6); G.kStar(c, W / 2 + Math.cos(st.a) * st.v * G.eOut(sq2), S.cy - 52 * u + Math.sin(st.a) * st.v * .5 * G.eOut(sq2), st.s * (1 - sq2) * 1.6, G.KC[st.c], t * 6 + i); }
    }
    G.kConf(c, P.conf, t, S);
    if (end > 0) {
      c.fillStyle = (G.LIGHT ? 'rgba(242,242,242,' : 'rgba(15,15,15,') + end + ')'; c.fillRect(0, 0, W, H);
      c.save(); c.globalAlpha = end; logo(c, t, 0); for (i = 0; i < NL; i++) G.letter(c, S, i, { fill: G.LIGHT ? '#0f0f0f' : '#f1f1f1' }); c.restore();
    }
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 1.2, .14); rv.output.connect(out); var o = rv.input, i, r = G.rng(12);
    /* melodía de xilófono mientras caen los cubitos (la del arcade, pero de juguete) */
    var M = [523.25, 659.25, 783.99, 659.25, 698.46, 880, 1046.5, 880, 783.99, 987.77, 1174.66, 987.77, 1046.5, 1318.5, 1568, 2093];
    var B = [130.81, 196, 174.61, 261.63, 196, 293.66, 261.63, 392];
    var step = (DONE - F0) / 16;
    for (i = 0; i < 16; i++) {
      G.xylo(ac, o, t0 + F0 + i * step, M[i], .16);
      if (i % 2 === 0) { G.tone(ac, o, t0 + F0 + i * step, step * 1.6, 'sine', B[i / 2], B[i / 2], .12, .01); G.pop(ac, o, t0 + F0 + i * step, .05, 160); }
      else G.noise(ac, o, t0 + F0 + i * step, .03, 'highpass', 6000, 6000, .03, .002);
    }
    /* cubitos que aterrizan: toquecitos blandos */
    for (i = 0; i < 40; i++) G.pop(ac, o, t0 + F0 + FALL + i * (FSPAN / 40) + r() * .02, .035, 240 + r() * 260);
    G.squeak(ac, o, t0 + .08, 900, .05, .14);
    /* completado: salto con «boing», risita de juguete y «¡bien!» */
    G.boing(ac, o, t0 + DONE, 330, .22, .4);
    G.slide(ac, o, t0 + DONE, .18, 500, 1000, .07);
    G.tone(ac, o, t0 + DONE + .36, .16, 'sine', 170, 80, .3, .003);
    G.giggle(ac, o, t0 + DONE + .1, 1250, .06, 5);
    [783.99, 1046.5, 1318.5].forEach(function (f, k) { G.xylo(ac, o, t0 + DONE + .04 + k * .07, f, .12); });
    /* explotan como pompas, de izquierda a derecha, cada vez más agudo */
    G.tone(ac, o, t0 + POP0, .2, 'sine', 240, 90, .4, .003); G.pop(ac, o, t0 + POP0, .22, 260); G.boing(ac, o, t0 + POP0 + .02, 260, .14, .4);   /* el recuadro se funde en una pieza */
    for (i = 0; i < 30; i++) G.pop(ac, o, t0 + POP0 + .1 + i * ((POP1 - POP0 - .1) / 30) + r() * .012, .1, 380 + i * 24 + r() * 60);
    G.slide(ac, o, t0 + POP0, POP1 - POP0, 380, 1500, .05);
    /* bandera: trompetilla de fiesta, platillo de juguete y acorde */
    G.noise(ac, o, t0 + CL.unf0, CL.unf1 - CL.unf0 + .2, 'bandpass', 500, 2200, .1, .2, 1.4);      /* la tela se despliega */
    G.slide(ac, o, t0 + CL.land - .5, .5, 1500, 420, .06);                                          /* la calavera cae */
    G.tone(ac, o, t0 + CL.land, .22, 'sine', 190, 70, .35, .003); G.pop(ac, o, t0 + CL.land, .14, 300);
    G.xylo(ac, o, t0 + CL.land + .01, 1568, .12); G.xylo(ac, o, t0 + CL.land + .09, 2093, .1);
    G.horn(ac, o, t0 + FLAG + .06, 523.25, .11, .5);
    G.noise(ac, o, t0 + FLAG + .06, .5, 'highpass', 7000, 5000, .06, .004);
    G.tone(ac, o, t0 + FLAG + .02, .22, 'sine', 180, 70, .3, .003);
    [523.25, 659.25, 783.99, 1046.5].forEach(function (f, k) { G.xylo(ac, o, t0 + FLAG + .12 + k * .06, f, .13); });
    [130.81, 196, 261.63].forEach(function (f) { G.tone(ac, o, t0 + FLAG + .1, 1.6, 'sine', f, f, .08, .03); });
    for (i = 0; i < NL; i++) G.xylo(ac, o, t0 + POP1 + .1 + i * .05, [1046.5, 1174.66, 1318.5, 1568, 1760, 2093, 2349.3][i], .07);
    /* confeti: sonajero y campanitas */
    G.rattle(ac, o, t0 + FLAG + .3, .7, .035);
    for (i = 0; i < 10; i++) G.tone(ac, o, t0 + FLAG + .4 + r() * 1.1, .2, 'sine', 1800 + r() * 2200, 1800 + r() * 2200, .02, .002);
  };
  G.anims[8] = A;
})();
