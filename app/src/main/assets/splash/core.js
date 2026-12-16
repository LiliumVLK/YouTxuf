/* Garbi · animaciones de entrada — base común */
(function () {
  var G = window.G = {};
  G.BOX = "M85.99,54.00L85.99,54.84L85.98,55.68L85.97,56.52L85.96,57.36L85.94,58.21L85.91,59.06L85.86,59.91L85.80,60.76L85.74,61.63L85.67,62.49L85.58,63.36L85.50,64.24L85.41,65.13L85.30,66.03L85.17,66.92L85.03,67.83L84.83,68.72L84.59,69.59L84.26,70.43L83.86,71.24L83.37,71.99L82.80,72.69L82.15,73.33L81.43,73.91L80.62,74.40L79.73,74.80L78.77,75.12L77.77,75.35L76.74,75.53L75.72,75.67L74.70,75.77L73.72,75.86L72.78,75.94L71.85,76.00L70.95,76.05L70.09,76.11L69.26,76.16L68.44,76.20L67.64,76.22L66.87,76.25L66.11,76.26L65.38,76.30L64.66,76.32L63.97,76.35L63.28,76.37L62.61,76.39L61.94,76.38L61.29,76.39L60.64,76.40L60.02,76.42L59.39,76.44L58.78,76.47L58.17,76.47L57.57,76.49L56.96,76.49L56.37,76.49L55.77,76.49L55.18,76.49L54.59,76.49L54.00,76.50L53.41,76.49L52.82,76.49L52.23,76.49L51.63,76.49L51.04,76.49L50.43,76.49L49.83,76.49L49.22,76.47L48.61,76.44L47.98,76.42L47.36,76.40L46.72,76.38L46.06,76.38L45.39,76.39L44.72,76.37L44.03,76.35L43.34,76.32L42.62,76.31L41.89,76.27L41.13,76.26L40.35,76.23L39.55,76.21L38.74,76.16L37.91,76.11L37.05,76.05L36.15,76.00L35.22,75.94L34.27,75.87L33.29,75.78L32.27,75.68L31.25,75.54L30.23,75.36L29.22,75.12L28.24,74.82L27.35,74.42L26.52,73.95L25.78,73.38L25.14,72.74L24.58,72.02L24.10,71.26L23.71,70.45L23.40,69.60L23.14,68.73L22.94,67.84L22.79,66.94L22.66,66.04L22.55,65.15L22.46,64.26L22.37,63.38L22.29,62.50L22.23,61.63L22.17,60.77L22.11,59.92L22.08,59.06L22.05,58.21L22.01,57.36L21.99,56.52L21.98,55.68L21.97,54.84L21.97,54.00L21.97,53.16L21.97,52.32L21.98,51.48L22.00,50.63L22.04,49.79L22.07,48.94L22.11,48.08L22.16,47.22L22.22,46.36L22.28,45.49L22.36,44.62L22.45,43.74L22.55,42.85L22.66,41.96L22.79,41.06L22.94,40.16L23.14,39.27L23.38,38.39L23.69,37.54L24.08,36.73L24.56,35.96L25.13,35.26L25.77,34.61L26.51,34.05L27.32,33.56L28.22,33.16L29.18,32.85L30.18,32.60L31.21,32.42L32.24,32.29L33.25,32.18L34.23,32.09L35.20,32.03L36.12,31.96L37.02,31.91L37.89,31.86L38.72,31.81L39.54,31.77L40.33,31.74L41.11,31.70L41.86,31.69L42.60,31.67L43.32,31.65L44.02,31.62L44.71,31.60L45.38,31.57L46.04,31.55L46.69,31.54L47.34,31.54L47.97,31.52L48.59,31.52L49.21,31.51L49.83,31.51L50.43,31.51L51.04,31.51L51.63,31.51L52.23,31.51L52.82,31.51L53.41,31.51L54.00,31.50L54.59,31.51L55.18,31.51L55.77,31.51L56.37,31.51L56.96,31.51L57.57,31.51L58.17,31.51L58.79,31.51L59.40,31.53L60.03,31.54L60.66,31.55L61.30,31.55L61.95,31.57L62.62,31.58L63.29,31.61L63.98,31.63L64.67,31.66L65.40,31.67L66.14,31.69L66.89,31.70L67.67,31.74L68.46,31.77L69.28,31.81L70.11,31.86L70.98,31.91L71.88,31.96L72.80,32.03L73.75,32.11L74.74,32.20L75.74,32.31L76.75,32.45L77.78,32.63L78.79,32.87L79.76,33.18L80.65,33.58L81.48,34.05L82.22,34.62L82.87,35.26L83.43,35.97L83.90,36.74L84.29,37.55L84.60,38.40L84.83,39.28L85.03,40.17L85.19,41.07L85.31,41.97L85.42,42.86L85.52,43.75L85.60,44.63L85.68,45.50L85.75,46.37L85.81,47.23L85.85,48.09L85.90,48.94L85.93,49.79L85.95,50.64L85.97,51.48L86.00,52.32L85.99,53.16Z";
  G.POLE_SH = "M47.6,44.6V76.5H48.5V44.6A0.45,0.45 0,0 0,47.6 44.6Z";
  G.POLE = "M46,43.2V76.5H47.6V43.2A0.8,0.8 0,0 0,46 43.2Z";
  G.SKULL = "M52.7,44.2C55.1,44.2 56.6,45.9 56.6,48C56.6,49.4 56,50.3 55.2,50.9V52.3C55.2,52.8 54.8,53.1 54.4,53.1H51C50.6,53.1 50.2,52.8 50.2,52.3V50.9C49.4,50.3 48.8,49.4 48.8,48C48.8,45.9 50.3,44.2 52.7,44.2Z";
  /* TEMA CLARO: las animaciones oscuras se pasan a negativo de luminosidad al final (index.html). Lo que tiene su
     color propio «de verdad» (la bandera blanca del logo, una luz, metal al rojo, madera…) se pinta con G.k(color):
     devuelve el color ya «pre-invertido», de modo que tras el negativo sale exactamente el color pedido. */
  G.INV = false;
  G.k = function (col) {
    if (!G.INV) return col;
    var r, g, b, a = 1, m;
    if (col.charAt(0) === '#') {
      var h = col.slice(1); if (h.length === 3) h = h[0] + h[0] + h[1] + h[1] + h[2] + h[2];
      r = parseInt(h.slice(0, 2), 16); g = parseInt(h.slice(2, 4), 16); b = parseInt(h.slice(4, 6), 16);
    } else if ((m = /rgba?\(([^)]+)\)/.exec(col))) {
      var q = m[1].split(','); r = +q[0]; g = +q[1]; b = +q[2]; if (q.length > 3) a = +q[3];
    } else return col;
    var d = 255 - Math.max(r, g, b) - Math.min(r, g, b);
    return 'rgba(' + Math.round(r + d) + ',' + Math.round(g + d) + ',' + Math.round(b + d) + ',' + a + ')';
  };
  /* TEXTO EN CONTORNO LIMPIO: strokeText dibuja también los trazos interiores de la letra (donde se solapan las piezas
     del glifo) y queda «esqueletizada». Aquí se traza en un lienzo aparte y se borra todo lo que cae dentro de la
     letra, así solo queda el contorno exterior. Usa la fuente, grosor, color, guiones y transparencia del contexto. */
  var scCv = null;
  G.strokeClean = function (c, text, x, y) {
    var m = c.getTransform ? c.getTransform() : null, mt = c.measureText(text);
    if (!m || mt.actualBoundingBoxAscent === undefined) { c.strokeText(text, x, y); return; }
    var lw = c.lineWidth, pad = lw * 1.5 + 2;
    var x0 = x - mt.actualBoundingBoxLeft - pad, x1 = x + mt.actualBoundingBoxRight + pad, y0 = y - mt.actualBoundingBoxAscent - pad, y1 = y + mt.actualBoundingBoxDescent + pad;
    var xs = [x0, x1, x0, x1], ys = [y0, y0, y1, y1], ax = 1e9, ay = 1e9, bx = -1e9, by = -1e9, i;
    for (i = 0; i < 4; i++) { var px = m.a * xs[i] + m.c * ys[i] + m.e, py = m.b * xs[i] + m.d * ys[i] + m.f; ax = Math.min(ax, px); bx = Math.max(bx, px); ay = Math.min(ay, py); by = Math.max(by, py); }
    ax = Math.floor(ax); ay = Math.floor(ay); var w = Math.ceil(bx) - ax + 1, h = Math.ceil(by) - ay + 1;
    if (!(w > 0 && h > 0) || w > 8192 || h > 8192) return;
    if (!scCv) scCv = document.createElement('canvas');
    if (scCv.width < w || scCv.height < h) { scCv.width = Math.max(scCv.width, w); scCv.height = Math.max(scCv.height, h); }
    var t = scCv.getContext('2d');
    t.setTransform(1, 0, 0, 1, 0, 0); t.globalCompositeOperation = 'source-over'; t.globalAlpha = 1; t.clearRect(0, 0, w, h);
    t.setTransform(m.a, m.b, m.c, m.d, m.e - ax, m.f - ay);
    t.font = c.font; t.textAlign = c.textAlign; t.textBaseline = c.textBaseline; t.lineJoin = 'round'; t.strokeStyle = c.strokeStyle; t.lineWidth = lw * 1.6;
    t.setLineDash(c.getLineDash()); t.lineDashOffset = c.lineDashOffset;
    t.strokeText(text, x, y);
    t.setLineDash([]); t.globalCompositeOperation = 'destination-out'; t.fillStyle = '#000'; t.fillText(text, x, y);
    c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.drawImage(scCv, 0, 0, w, h, ax, ay, w, h); c.restore();
  };
  var P = {};
  G.path = function (k) { return P[k] || (P[k] = new Path2D(G[k])); };

  /* ---------- curvas ---------- */
  G.clamp = function (v, a, b) { a = a === undefined ? 0 : a; b = b === undefined ? 1 : b; return v < a ? a : v > b ? b : v; };
  G.prog = function (t, a, b) { return G.clamp((t - a) / (b - a)); };
  G.lerp = function (a, b, f) { return a + (b - a) * f; };
  G.eOut = function (p) { return 1 - Math.pow(1 - p, 3); };
  G.eIn = function (p) { return p * p * p; };
  G.eIO = function (p) { return p < .5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2; };
  G.back = function (p, s) { s = s || 1.7; var q = p - 1; return q * q * ((s + 1) * q + s) + 1; };
  G.smooth = function (p) { return p * p * (3 - 2 * p); };
  G.elastic = function (p) { return p === 0 || p === 1 ? p : Math.pow(2, -10 * p) * Math.sin((p * 10 - .75) * 2.0944) + 1; };
  G.rng = function (seed) { var s = seed >>> 0 || 1; return function () { s ^= s << 13; s >>>= 0; s ^= s >>> 17; s ^= s << 5; s >>>= 0; return s / 4294967296; }; };

  /* ---------- el logo (unidades del icono, centro 54,54) ---------- */
  G.drawSkull = function (c) {
    c.save();
    c.translate(0.5, 3.5); c.translate(52.7, 50.7); c.scale(.62, .62); c.translate(-52.7, -50.7);
    c.strokeStyle = '#f00'; c.lineWidth = 1.45; c.lineCap = 'round';
    c.beginPath(); c.moveTo(49.1, 51.9); c.lineTo(56.3, 55.9); c.moveTo(49.1, 55.9); c.lineTo(56.3, 51.9); c.stroke();
    c.translate(0, -0.2); c.translate(52.7, 49); c.scale(.84, .84); c.translate(-52.7, -49);
    var p = G.path('SKULL'); c.fillStyle = '#f00'; c.fill(p); c.strokeStyle = G.k('#fff'); c.lineWidth = .8; c.stroke(p);
    c.fillStyle = G.k('#fff'); c.beginPath(); c.arc(51.4, 48.3, 1, 0, 7); c.arc(54, 48.3, 1, 0, 7); c.fill();
    c.restore();
  };
  G.flagPath = function () { var p = new Path2D(); p.moveTo(47.8, 44.7); p.lineTo(64.2, 54.15); p.lineTo(47.8, 63.6); p.closePath(); return p; };
  /* dibuja el logo; o = {box, pole, flag, skull, boxColor} */
  G.drawLogo = function (c, o) {
    o = o || {};
    if (o.box !== false) { c.fillStyle = o.boxColor || '#f00'; c.fill(G.path('BOX')); }
    if (o.pole !== false) { c.fillStyle = G.k('rgba(0,0,0,.15)'); c.fill(G.path('POLE_SH')); c.fillStyle = o.white || G.k('#fff'); c.fill(G.path('POLE')); }
    if (o.flag !== false) { c.fillStyle = o.white || G.k('#fff'); c.fill(G.flagPath()); }
    if (o.skull !== false) G.drawSkull(c);
  };
  /* lienzo con el logo (o partes) a un tamaño dado, para texturas */
  G.logoCanvas = function (px, o, region) {
    region = region || [20, 29, 68, 50];      /* x, y, ancho, alto en unidades */
    var cv = document.createElement('canvas');
    cv.width = Math.round(px); cv.height = Math.round(px * region[3] / region[2]);
    var c = cv.getContext('2d'), s = cv.width / region[2];
    c.scale(s, s); c.translate(-region[0], -region[1]);
    G.drawLogo(c, o);
    return cv;
  };
  /* tamaño del logo en pantalla: px por unidad */
  G.unit = function (W, H) { return Math.min(W * 0.47 / 64, H * 0.3 / 45); };
  /* transforma el contexto para dibujar en unidades del icono, centrado */
  G.toLogo = function (c, W, H, scale, dx, dy) {
    var k = G.unit(W, H) * (scale || 1);
    c.translate(W / 2 + (dx || 0), H / 2 + (dy || 0)); c.scale(k, k); c.translate(-54, -54);
    return k;
  };

  /* ---------- sonido (Web Audio; vale igual en directo y para grabar) ---------- */
  G.noiseBuf = function (ac, secs) {
    var n = Math.floor(ac.sampleRate * (secs || 2)), b = ac.createBuffer(1, n, ac.sampleRate), d = b.getChannelData(0), r = G.rng(99);
    for (var i = 0; i < n; i++) d[i] = r() * 2 - 1;
    return b;
  };
  G.env = function (g, t, a, peak, hold, rel) {
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(Math.max(peak, 0.0002), t + Math.max(a, 0.002));
    g.gain.setValueAtTime(Math.max(peak, 0.0002), t + a + (hold || 0));
    g.gain.exponentialRampToValueAtTime(0.0001, t + a + (hold || 0) + rel);
  };
  /* ruido filtrado con envolvente: tipo 'lowpass'/'bandpass'/'highpass', f0 → f1 */
  G.noise = function (ac, out, t, dur, type, f0, f1, vol, a, q) {
    var s = ac.createBufferSource(); s.buffer = G._nb || (G._nb = G.noiseBuf(ac, 3)); s.loop = true;
    var f = ac.createBiquadFilter(); f.type = type || 'lowpass'; f.Q.value = q || 1;
    f.frequency.setValueAtTime(f0, t); f.frequency.exponentialRampToValueAtTime(Math.max(f1, 20), t + dur);
    var g = ac.createGain(); G.env(g.gain ? g : g, t, a === undefined ? dur * .3 : a, vol, 0, dur - (a === undefined ? dur * .3 : a));
    s.connect(f); f.connect(g); g.connect(out);
    s.start(t, (t * 7.3) % 2); s.stop(t + dur + .05);
    return g;
  };
  /* tono: forma, frecuencia f0 → f1 */
  G.tone = function (ac, out, t, dur, type, f0, f1, vol, a, detune) {
    var o = ac.createOscillator(); o.type = type || 'sine';
    o.frequency.setValueAtTime(f0, t); if (f1 && f1 !== f0) o.frequency.exponentialRampToValueAtTime(f1, t + dur);
    if (detune) o.detune.value = detune;
    var g = ac.createGain(); G.env(g, t, a === undefined ? .01 : a, vol, 0, Math.max(.02, dur - (a === undefined ? .01 : a)));
    o.connect(g); g.connect(out); o.start(t); o.stop(t + dur + .05);
    return g;
  };
  /* campana / brillo: parciales inarmónicos */
  G.bell = function (ac, out, t, f, vol, dur) {
    [1, 2.76, 5.4, 8.93].forEach(function (m, i) { G.tone(ac, out, t, (dur || 1.6) / (1 + i * .6), 'sine', f * m, f * m, vol / (1 + i * 1.4), .003); });
  };
  /* golpe grave */
  G.boom = function (ac, out, t, vol, f) {
    G.tone(ac, out, t, .9, 'sine', f || 95, 32, vol, .004);
    G.noise(ac, out, t, .5, 'lowpass', 900, 60, vol * .5, .003);
  };
  /* reverberación sencilla (convolución con ruido que decae) */
  G.reverb = function (ac, secs, wet) {
    var n = Math.floor(ac.sampleRate * secs), b = ac.createBuffer(2, n, ac.sampleRate), r = G.rng(7);
    for (var ch = 0; ch < 2; ch++) { var d = b.getChannelData(ch); for (var i = 0; i < n; i++) d[i] = (r() * 2 - 1) * Math.pow(1 - i / n, 3); }
    var cv = ac.createConvolver(); cv.buffer = b;
    var inp = ac.createGain(), dry = ac.createGain(), wg = ac.createGain(), out = ac.createGain();
    dry.gain.value = 1; wg.gain.value = wet || .3;
    inp.connect(dry); dry.connect(out); inp.connect(cv); cv.connect(wg); wg.connect(out);
    return { input: inp, output: out };
  };
  /* bus maestro con compresor */
  G.master = function (ac, dest, vol) {
    var comp = ac.createDynamicsCompressor(); comp.threshold.value = -14; comp.ratio.value = 4; comp.attack.value = .003; comp.release.value = .2;
    var g = ac.createGain(); g.gain.value = vol || .9;
    comp.connect(g); g.connect(dest);
    return comp;
  };

  G.anims = [];
})();

/* ---------- piezas compartidas: tela que ondea, calavera que cae, música neón ---------- */
(function () {
  var G = window.G;
  var FX0 = 47.0, FY0 = 43.6, FW = 18.2, FH = 21.2, PX = 47.8, PY0 = 44.7, FLW = 16.4, FLH = 18.9, FCY = 54.15;
  G.SKX = 53.2; G.SKY = 53.9;
  G.FLAG_REGION = [FX0, FY0, FW, FH];
  /* tela: s = {t(ms), unf, amp, impact}; devuelve [x, y, luz] para un punto de la bandera plana */
  G.cloth = function (s, bx, by) {
    var d = Math.max(0, (bx - PX) / FLW), v = (by - PY0) / FLH, unf = s.unf, unfH = G.clamp(unf * 1.4), t = s.t;
    var x = PX + (bx - PX) * unf, cr = 1 - unf;
    x += cr * 1.1 * d * Math.sin(d * Math.PI * 5 + t * .014);
    var ph = d * 2 * Math.PI * 1.1 + v * 1.25 - t * .0105, sn = Math.sin(ph), cs = Math.cos(ph);
    var y = by + s.amp * Math.pow(d, 1.15) * 1.9 * sn + s.amp * .4 * d * Math.sin(ph * 1.9 + v * 2.3);
    x -= s.amp * .6 * d * (1 - cs) * .5;
    y = FCY + (y - FCY) * (.55 + .45 * unfH);
    if (s.impact > 0) { var w = Math.min(1, d * 3), f = 1 - .05 * s.impact * w; x = G.SKX + (x - G.SKX) * f; y = G.SKY + (y - G.SKY) * f; }
    return [x, y, cs * Math.pow(d, .6) + cr * .6 * Math.cos(d * Math.PI * 5 + t * .014)];
  };
  /* textura de la bandera (con o sin calavera) */
  var texCache = {};
  G.flagTex = function (skull, px) {
    var k = (skull ? 's' : 'p') + px;
    if (!texCache[k]) texCache[k] = G.logoCanvas(px, { box: false, pole: false, skull: !!skull }, [FX0, FY0, FW, FH]);
    return texCache[k];
  };
  function tri(c, img, s0, s1, s2, d0, d1, d2) {
    c.save(); c.beginPath(); c.moveTo(d0[0], d0[1]); c.lineTo(d1[0], d1[1]); c.lineTo(d2[0], d2[1]); c.closePath(); c.clip();
    var x0 = s0[0], y0 = s0[1], x1 = s1[0], y1 = s1[1], x2 = s2[0], y2 = s2[1];
    var den = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
    var a = ((d1[0] - d0[0]) * (y2 - y0) - (d2[0] - d0[0]) * (y1 - y0)) / den, b = ((d2[0] - d0[0]) * (x1 - x0) - (d1[0] - d0[0]) * (x2 - x0)) / den;
    var cc = ((d1[1] - d0[1]) * (y2 - y0) - (d2[1] - d0[1]) * (y1 - y0)) / den, dd = ((d2[1] - d0[1]) * (x1 - x0) - (d1[1] - d0[1]) * (x2 - x0)) / den;
    c.transform(a, cc, b, dd, d0[0] - a * x0 - b * y0, d0[1] - cc * x0 - dd * y0);
    c.drawImage(img, 0, 0); c.restore();
  }
  /* dibuja la tela deformada (en coordenadas del logo) con luces y sombras.
     OPTIMIZADA: se pinta en un lienzo pequeño aparte, a tiras verticales (24 estampados en vez de 280 triángulos
     recortados), y solo se rehace cuando la tela ha cambiado */
  var clCv = null, clKey = '';
  G.drawCloth = function (c, s, skull, alpha) {
    var m = c.getTransform ? c.getTransform() : { a: 6 }, k = Math.max(2, Math.min(12, Math.ceil(Math.abs(m.a))));
    var CX = 42, CY = 36, CW = 30, CH = 38;
    if (!clCv || clCv.width !== CW * k) { clCv = document.createElement('canvas'); clCv.width = CW * k; clCv.height = CH * k; clKey = ''; }
    var key = (skull ? 1 : 0) + '|' + s.t.toFixed(1) + '|' + s.unf.toFixed(4) + '|' + s.amp.toFixed(4) + '|' + s.impact.toFixed(4);
    if (key !== clKey) {
      clKey = key;
      var cc = clCv.getContext('2d'), img = G.flagTex(skull, 360), NS = 24, i, sh = [];
      cc.setTransform(1, 0, 0, 1, 0, 0); cc.globalCompositeOperation = 'source-over'; cc.globalAlpha = 1; cc.clearRect(0, 0, clCv.width, clCv.height);
      cc.setTransform(k, 0, 0, k, -CX * k, -CY * k);
      var pa = G.cloth(s, FX0, FY0), pb = G.cloth(s, FX0, FY0 + FH);
      for (i = 1; i <= NS; i++) {
        var bx = FX0 + FW * i / NS, a = G.cloth(s, bx, FY0), b = G.cloth(s, bx, FY0 + FH);
        var x0 = pa[0], x1 = a[0], yt = (pa[1] + a[1]) / 2, yb = (pb[1] + b[1]) / 2;
        cc.drawImage(img, (i - 1) * img.width / NS, 0, img.width / NS, img.height, x0 - .03, yt, x1 - x0 + .06, yb - yt);
        sh.push([x0, x1, yt, yb, G.clamp(1 - s.amp * (.1 + .2 * (pa[2] + a[2]) / 2) - (1 - s.unf) * .15, .55, 1)]);
        pa = a; pb = b;
      }
      cc.globalCompositeOperation = 'source-atop';               /* pliegues: sombra solo sobre la tela */
      for (i = 0; i < NS; i++) if (sh[i][4] < .985) { cc.fillStyle = G.k('rgba(0,0,0,' + (1 - sh[i][4]) + ')'); cc.fillRect(sh[i][0] - .03, sh[i][2] - 1, sh[i][1] - sh[i][0] + .06, sh[i][3] - sh[i][2] + 2); }
      cc.globalCompositeOperation = 'source-over';
    }
    var ga = c.globalAlpha; c.globalAlpha = ga * (alpha === undefined ? 1 : alpha);
    c.drawImage(clCv, CX, CY, CW, CH);
    c.globalAlpha = ga;
  };
  /* contorno de la bandera deformada (para neón) */
  G.clothOutline = function (s) {
    var p = new Path2D(), pts = [], i, n = 24;
    for (i = 0; i <= n; i++) pts.push(G.cloth(s, PX + FLW * i / n, PY0 + (54.15 - PY0) * i / n));
    for (i = 1; i <= n; i++) pts.push(G.cloth(s, 64.2 - FLW * i / n, 54.15 + (63.6 - 54.15) * i / n));
    for (i = 1; i < n; i++) pts.push(G.cloth(s, PX, 63.6 - FLH * i / n));
    pts.forEach(function (q, k) { if (k) p.lineTo(q[0], q[1]); else p.moveTo(q[0], q[1]); });
    p.closePath(); return p;
  };
  /* estado estándar de la tela según el tiempo (como la animación clásica, con tiempos propios) */
  G.clothAt = function (t, T) {   /* T = {unf0, unf1, land, calm} en segundos */
    var ms = t * 1000, pu = G.prog(t, T.unf0, T.unf1), unf;
    unf = t < T.unf0 ? 0 : Math.max(.02, Math.min(1.08, G.back(pu, 1.1))); if (pu >= 1) unf = 1;
    var amp;
    if (t < T.unf0) amp = 0;
    else if (t < T.unf1) amp = 1.05 * G.smooth(G.prog(t, T.unf0, T.unf0 + .18));
    else if (t < T.land) amp = 1.05 - .5 * G.smooth(G.prog(t, T.unf1, T.land));
    else amp = (.55 + .7 * Math.exp(-(t - T.land) / .24)) * (1 - G.smooth(G.prog(t, T.land, T.calm)));
    var impact = t >= T.land ? Math.exp(-(t - T.land) / .11) * (1 - G.prog(t, T.land, T.land + .5)) : 0;
    return { t: ms, unf: unf, amp: amp, impact: impact };
  };
  /* calavera suelta (para la caída) */
  var skC = null;
  G.skullTex = function () { return skC || (skC = G.logoCanvas(360, { box: false, pole: false, flag: false }, [FX0, FY0, FW, FH])); };
  /* calavera cayendo desde el espectador: p 0..1; dibuja sombra y calavera sobre la tela en (sx, sy) */
  G.drawDrop = function (c, p, sx, sy, tint) {
    var z = 1 - p * p, sc = 1 / (1 - .9 * z), img = G.skullTex();
    /* sombra difusa */
    c.save(); var sa = .45 * G.clamp(p * 1.8) * (1 - .45 * z);
    var ss = 1 + z * .9, ox = z * 2.6, oy = z * 3.4;
    c.globalAlpha = sa; c.filter = 'blur(' + (z * 3).toFixed(1) + 'px) brightness(0)';
    c.translate(sx + ox, sy + oy); c.scale(ss, ss); c.translate(-G.SKX, -G.SKY);
    c.globalCompositeOperation = 'source-atop';
    c.drawImage(img, FX0, FY0, FW, FH);
    c.restore();
    c.save(); c.translate(sx, sy - z * 2.5); c.rotate(-16 * z * Math.PI / 180); c.scale(sc, sc); c.translate(-G.SKX, -G.SKY);
    c.globalAlpha = G.clamp(p / .14);
    if (z > .3) c.filter = 'blur(' + ((z - .3) * 4).toFixed(1) + 'px)';
    if (tint) { c.shadowColor = tint; c.shadowBlur = 25; }
    c.drawImage(img, FX0, FY0, FW, FH);
    c.restore();
  };
  /* ---- música neón (la que te gustó) ---- */
  G.neonPad = function (ac, o, t0, len, peakAt) {
    [55, 82.5, 110].forEach(function (f, i) {
      var osc = ac.createOscillator(); osc.type = 'sawtooth'; osc.frequency.value = f; osc.detune.value = i * 7 - 7;
      var lp = ac.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.setValueAtTime(200, t0); lp.frequency.linearRampToValueAtTime(900, t0 + peakAt); lp.frequency.exponentialRampToValueAtTime(300, t0 + len);
      var g = ac.createGain(); g.gain.setValueAtTime(.0001, t0); g.gain.exponentialRampToValueAtTime(.05, t0 + .6); g.gain.setValueAtTime(.05, t0 + peakAt); g.gain.exponentialRampToValueAtTime(.0001, t0 + len);
      osc.connect(lp); lp.connect(g); g.connect(o); osc.start(t0); osc.stop(t0 + len + .1);
    });
  };
  G.neonArp = function (ac, o, t0, step, notes) {
    notes = notes || [220, 261.6, 329.6, 440, 523.3, 440, 329.6, 261.6, 220, 261.6, 329.6, 440, 659.3];
    notes.forEach(function (f, i) {
      var t = t0 + i * step;
      G.tone(ac, o, t, .16, 'square', f, f, .035, .004);
      G.tone(ac, o, t, .2, 'sawtooth', f * 2, f * 2, .015, .004, 5);
    });
  };
  G.neonIgnite = function (ac, o, out, t) {
    G.noise(ac, o, t - .35, .38, 'bandpass', 300, 6000, .12, .34, 3);
    G.boom(ac, o, t, .55, 110);
    [440, 554.4, 659.3, 880].forEach(function (f, i) { G.tone(ac, o, t + i * .012, 1.6, 'sawtooth', f, f, .03, .01, i * 4); G.tone(ac, o, t, 1.8, 'sine', f / 2, f / 2, .05, .01); });
    G.bell(ac, o, t + .08, 1318, .05, 1.4);
    for (var i = 0; i < 7; i++) G.tone(ac, out, t + .05 + i * .07, .03, 'square', 1800 + i * 330, 600, .03, .002);
  };
  G.neonHum = function (ac, out, t0, from, offs, to) {
    var hum = ac.createOscillator(); hum.type = 'square'; hum.frequency.value = 100;
    var hl = ac.createBiquadFilter(); hl.type = 'bandpass'; hl.frequency.value = 300; hl.Q.value = 2;
    var hg = ac.createGain(); hg.gain.setValueAtTime(0, t0); hg.gain.setValueAtTime(.025, t0 + from);
    (offs || []).forEach(function (f) { hg.gain.setValueAtTime(0, t0 + f[0]); hg.gain.setValueAtTime(.04, t0 + f[1]); G.noise(ac, out, t0 + f[0], .05, 'highpass', 3000, 2000, .08, .002); });
    hg.gain.setValueAtTime(.045, t0 + to); hg.gain.exponentialRampToValueAtTime(.0001, t0 + to + .8);
    hum.connect(hl); hl.connect(hg); hg.connect(out); hum.start(t0); hum.stop(t0 + to + 1);
  };
  /* tubo de neón: trazo con resplandor */
  G.tube = function (c, path, len, p, col, glow, lw, power) {
    if (p <= 0) return;
    c.save();
    if (p < 1) c.setLineDash([len * p, len * 2]);
    c.lineCap = 'round'; c.lineJoin = 'round';
    var ga = c.globalAlpha, pw = Math.max(.2, power), k;
    /* resplandor: seis trazos cada vez más anchos y más tenues (antes era una sombra difuminada, que en el móvil cuesta muchísimo) */
    c.strokeStyle = glow;
    for (k = 5; k >= 0; k--) { c.globalAlpha = ga * pw * G.GLOW_A[k]; c.lineWidth = lw * 2.4 + G.GLOW_W[k]; c.stroke(path); }
    c.globalAlpha = ga; c.strokeStyle = col; c.lineWidth = lw; c.stroke(path);
    c.restore();
  };
  G.GLOW_W = [0, 1.1, 2.4, 4, 6, 8.5];
  G.GLOW_A = [.5, .2, .13, .085, .05, .028];
})();
