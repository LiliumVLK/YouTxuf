/* 6 · NEÓN PIRATA — la animación de la bandera dibujada con tubos de neón entre niebla; al encenderse cobra color */
(function () {
  var A = { name: 'Neón pirata', dur: 4.0, three: false };
  var T = { unf0: 1.05, unf1: 1.8, land: 2.25, calm: 3.45 };
  var FLICK = [[2.36, 2.41], [2.46, 2.49], [2.53, 2.6]];
  var IGN = 2.66;
  /* OPTIMIZACIÓN: todo lo que no cambia de forma (recuadro, mástil, nombre y calavera de neón, resplandor rojo) se
     pinta UNA vez en un lienzo aparte y luego solo se estampa. No queda ninguna sombra difuminada por fotograma. */
  var aux = null;
  var RX = 6, RY = 16, RW = 96, RH = 100, spr = {}, sprK = 0;
  function sprite(key, e, draw) {
    var K = Math.max(2, Math.min(9, G.unit(e.W, e.H) * e.dpr));
    if (K !== sprK) { spr = {}; sprK = K; }
    if (!spr[key]) {
      var cv = document.createElement('canvas'); cv.width = Math.ceil(RW * K); cv.height = Math.ceil(RH * K);
      var x = cv.getContext('2d'); x.scale(K, K); x.translate(-RX, -RY); draw(x); spr[key] = cv;
    }
    return spr[key];
  }
  function stamp(c, cv) { c.drawImage(cv, RX, RY, RW, RH); }
  function nameFont(c) { c.translate(54, 100.5); c.scale(.8, 1); c.font = '700 19px Roboto, "Helvetica Neue", Arial, sans-serif'; c.textAlign = 'center'; c.textBaseline = 'alphabetic'; c.lineJoin = 'round'; c.lineCap = 'round'; }
  function sBox(e) { return sprite('box', e, function (x) { G.tube(x, G.path('BOX'), 215, 1, '#c9fbff', '#00e5ff', 1.1, 1); }); }
  function sPole(e) { return sprite('pole', e, function (x) { G.tube(x, G.path('POLE'), 70, 1, '#ffe0fb', '#ff2bd6', .9, 1); }); }
  function sRed(e) { return sprite('red', e, function (x) {           /* resplandor rojo alrededor del recuadro encendido */
    x.lineJoin = 'round'; x.strokeStyle = '#ff0040';
    for (var k = 7; k >= 1; k--) { x.globalAlpha = .1 * (1 - k / 9); x.lineWidth = k * 2.6; x.stroke(G.path('BOX')); }
  }); }
  function sName(e) { return sprite('name', e, function (x) {
    nameFont(x); x.strokeStyle = '#ff2bd6';
    for (var k = 4; k >= 0; k--) { x.globalAlpha = [.55, .2, .12, .07, .04][k]; x.lineWidth = 1.5 + [0, 1.2, 2.6, 4.4, 6.5][k]; G.strokeClean(x, 'YouTxuf', 0, 0); }
    x.globalAlpha = .1; x.fillStyle = '#ff2bd6'; x.fillText('YouTxuf', 0, 0);      /* brillo tenue por dentro del tubo */
    x.globalAlpha = 1; x.strokeStyle = '#ffe0fb'; x.lineWidth = .7; G.strokeClean(x, 'YouTxuf', 0, 0);
  }); }
  function sNameDim(e) { return sprite('nameDim', e, function (x) { nameFont(x); x.globalAlpha = .15; x.strokeStyle = '#ffe0fb'; x.lineWidth = .7; G.strokeClean(x, 'YouTxuf', 0, 0); }); }
  function sSkull(e) { return sprite('skull', e, function (x) {       /* calavera de neón: la figura con su halo rosa */
    var R = G.FLAG_REGION, img = G.skullTex(), k;
    x.globalCompositeOperation = 'lighter';
    for (k = 0; k < 8; k++) { var a = k * Math.PI / 4; x.globalAlpha = .1; x.drawImage(img, R[0] + Math.cos(a) * .9, R[1] + Math.sin(a) * .9, R[2], R[3]); }
    x.globalCompositeOperation = 'source-atop'; x.globalAlpha = 1; x.fillStyle = '#ff2bd6'; x.fillRect(RX, RY, RW, RH);   /* el halo, rosa */
    x.globalCompositeOperation = 'lighter'; x.drawImage(img, R[0], R[1], R[2], R[3]);
  }); }
  A.setup = A.resize = function (e) {
    spr = {}; sprK = 0;
    if (!aux) aux = document.createElement('canvas');
    aux.width = e.c2.width; aux.height = e.c2.height;
    sBox(e); sPole(e); sRed(e); sName(e); sNameDim(e); sSkull(e);     /* se preparan antes de empezar, no a mitad de animación */
  };
  function lit(t) { for (var i = 0; i < FLICK.length; i++) if (t >= FLICK[i][0] && t < FLICK[i][1]) return false; return true; }
  A.render = function (t, e) {
    var c = e.ctx, W = e.W, H = e.H;
    var on = lit(t), ign = G.prog(t, IGN, IGN + .45), power = on ? 1 : .08;
    var neonOut = 1 - G.smooth(G.prog(t, IGN + .3, 3.4));
    var shake = t > IGN && t < IGN + .3 ? (1 - G.prog(t, IGN, IGN + .3)) * 5 : 0;
    c.save(); c.translate(Math.sin(t * 90) * shake, Math.cos(t * 70) * shake);
    G.toLogo(c, W, H);
    var s = G.clothAt(t, T);
    /* 1. recuadro: tubo cian que se dibuja; al encender, relleno rojo */
    if (ign > 0) {
      c.save(); c.globalAlpha = G.eOut(ign) * neonOut; if (neonOut > 0) stamp(c, sRed(e));
      c.globalAlpha = G.eOut(ign); c.fillStyle = '#f00'; c.fill(G.path('BOX')); c.restore();
    }
    var pBox = G.eIO(G.prog(t, .15, .95));
    c.save(); c.globalAlpha = neonOut;
    if (neonOut <= 0) { /* ya apagado: nada */ }
    else if ((on || t < FLICK[0][0]) && pBox >= 1) stamp(c, sBox(e));
    else if (on || t < FLICK[0][0]) G.tube(c, G.path('BOX'), 215, pBox, '#c9fbff', '#00e5ff', 1.1, 1);
    else { c.globalAlpha = .12 * neonOut; c.strokeStyle = '#59f'; c.lineWidth = 1.1; c.stroke(G.path('BOX')); }
    c.restore();
    /* 2. mástil que sube */
    var pp = G.eOut(G.prog(t, .75, 1.2));
    if (pp > 0) {
      var top = 76.5 - (76.5 - 42.3) * pp;
      c.save(); c.beginPath(); c.rect(44, top, 6, 77 - top); c.clip();
      if (ign > 0) { c.globalAlpha = G.eOut(ign); c.fillStyle = G.k('rgba(0,0,0,.15)'); c.fill(G.path('POLE_SH')); c.fillStyle = G.k('#fff'); c.fill(G.path('POLE')); c.globalAlpha = 1; }
      c.globalAlpha = neonOut;
      if (on && neonOut > 0) stamp(c, sPole(e));
      c.restore();
    }
    /* 3. bandera: contorno de neón ondeando; al encender, tela blanca con luces */
    if (t >= T.unf0) {
      var landed = t >= T.land;
      if (ign > 0) G.drawCloth(c, s, true, G.eOut(ign));
      c.save(); c.globalAlpha = neonOut * G.prog(t, T.unf0, T.unf0 + .15);
      if (neonOut <= 0) { /* nada */ }
      else if (on) G.tube(c, G.clothOutline(s), 60, 1, '#ffe0fb', '#ff2bd6', .9, 1);
      else { c.globalAlpha *= .15; c.strokeStyle = '#f6f'; c.lineWidth = .9; c.stroke(G.clothOutline(s)); }
      /* calavera de neón ya posada (hasta que se enciende todo) */
      if (landed && ign < 1) {
        var sk = G.cloth(s, G.SKX, G.SKY);
        c.save(); c.globalAlpha = (on ? 1 : .15) * (1 - ign); c.translate(sk[0] - G.SKX, sk[1] - G.SKY);
        c.globalCompositeOperation = 'lighter'; stamp(c, sSkull(e));
        c.restore();
      }
      c.restore();
    }
    /* 4. la calavera cae desde el espectador */
    if (t >= T.land - .62 && t < T.land) {
      var p = G.prog(t, T.land - .62, T.land), sk2 = G.cloth(s, G.SKX, G.SKY);
      /* sin filtros de desenfoque (carísimos): la calavera llega grande y transparente y se va haciendo nítida */
      var z = 1 - p * p, zc = 1 / (1 - .9 * z);
      c.save(); c.globalCompositeOperation = 'lighter'; c.translate(sk2[0], sk2[1] - z * 2.5); c.rotate(-16 * z * Math.PI / 180); c.scale(zc, zc); c.translate(-G.SKX, -G.SKY);
      c.globalAlpha = G.clamp(p / .14) * (1 - .45 * z); stamp(c, sSkull(e)); c.restore();
    }
    /* onda al posarse */
    if (t >= T.land && t < T.land + .45) {
      var q = G.prog(t, T.land, T.land + .45), sk3 = G.cloth(s, G.SKX, G.SKY);
      c.save(); c.strokeStyle = 'rgba(255,120,240,' + (1 - q) + ')'; c.lineWidth = 1.2 * (1 - q) + .2;
      c.beginPath(); c.arc(sk3[0], sk3[1], 2 + G.eOut(q) * 12, 0, 7); c.stroke();
      c.strokeStyle = 'rgba(255,43,214,' + (.3 * (1 - q)) + ')'; c.lineWidth = 3.4 * (1 - q) + 1; c.stroke(); c.restore();
    }
    /* 5. el nombre, debajo: se dibuja en tubo de neón y al encender queda en blanco */
    var pName = G.eIO(G.prog(t, 1.25, 2.2));
    if (pName > 0) {
      if (ign > 0) { c.save(); nameFont(c); c.globalAlpha = G.eOut(ign); c.fillStyle = '#f1f1f1'; c.fillText('YouTxuf', 0, 0); c.restore(); }
      if (neonOut > 0) {
        /* el tubo del nombre está ya pintado: se va descubriendo de izquierda a derecha */
        c.save(); c.globalAlpha = neonOut;
        if (pName < 1) { c.beginPath(); c.rect(RX, 84, 20 + 60 * pName, 26); c.clip(); }
        stamp(c, on ? sName(e) : sNameDim(e));
        c.restore();
      }
    }
    c.restore();
    /* destello al encender */
    if (t >= IGN && t < IGN + .6) {
      var q2 = G.prog(t, IGN, IGN + .6), R = G.lerp(20, Math.max(W, H) * .9, G.eOut(q2));
      var rg = c.createRadialGradient(W / 2, H / 2, R * .6, W / 2, H / 2, R);
      rg.addColorStop(0, 'rgba(255,255,255,0)'); rg.addColorStop(.85, 'rgba(255,120,240,' + (.3 * (1 - q2)) + ')'); rg.addColorStop(1, 'rgba(255,255,255,0)');
      c.fillStyle = rg; c.fillRect(0, 0, W, H);
      c.fillStyle = 'rgba(255,214,248,' + (Math.pow(1 - q2, 2) * .12) + ')'; c.fillRect(0, 0, W, H);
    }
    /* franjas de fallo RGB */
    var gl = t > IGN && t < IGN + .5 ? 1 - G.prog(t, IGN, IGN + .5) : 0;
    if (gl > 0) {
      var r = G.rng(Math.floor(t * 30) + 3), cv = aux, d = e.dpr, cp = false;
      for (var k = 0; k < 5; k++) {
        if (r() > gl * 1.2) continue;
        var y0 = r() * H, hh = 4 + r() * 22, dx = (r() - .5) * 36 * gl;
        /* una sola copia de la pantalla por fotograma (copiar el lienzo sobre sí mismo obliga a duplicarlo cada vez) */
        if (!cp) { cp = true; var ax = aux.getContext('2d'); ax.globalCompositeOperation = 'copy'; ax.drawImage(e.c2, 0, 0); }
        c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.globalAlpha = .9;
        c.drawImage(cv, 0, y0 * d, cv.width, hh * d, dx * d, y0 * d, cv.width, hh * d);
        c.globalCompositeOperation = 'screen'; c.globalAlpha = .18; c.fillStyle = r() > .5 ? '#00e5ff' : '#ff2bd6'; c.fillRect(dx * d, y0 * d, cv.width, hh * d);
        c.restore();
      }
    }
  };
  A.sound = function (ac, out, t0) {
    var rv = G.reverb(ac, 2.2, .35); rv.output.connect(out); var o = rv.input;
    G.neonPad(ac, o, t0, 4, IGN);
    G.neonArp(ac, o, t0 + .15, .095);
    G.neonArp(ac, o, t0 + 1.4, .11, [329.6, 440, 523.3, 659.3, 523.3, 440, 392]);
    /* bandera que se despliega */
    G.noise(ac, out, t0 + T.unf0, .7, 'bandpass', 400, 1800, .1, .15, 1.5);
    /* la calavera cae y se posa */
    G.noise(ac, o, t0 + T.land - .62, .62, 'bandpass', 300, 3000, .1, .55, 2);
    G.tone(ac, o, t0 + T.land, .25, 'sine', 180, 70, .35, .004);
    G.bell(ac, o, t0 + T.land + .01, 988, .05, 1);
    G.neonHum(ac, out, t0, 1, FLICK, IGN);
    G.neonIgnite(ac, o, out, t0 + IGN);
  };
  G.anims[5] = A;
})();
