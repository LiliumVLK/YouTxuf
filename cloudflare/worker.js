/* Portero de los enlaces de canciones de YouTxuf (Cloudflare Worker).
 *
 * Las apps le proponen «esta canción (artista, título) es este vídeo de YouTube». El portero NO se fía: pregunta él mismo
 * a YouTube de quién es el vídeo y cómo se titula, y solo acepta si el artista y el título coinciden. Lo aceptado se guarda
 * en la base de datos D1 y, una vez al día, se deja como archivo nuevo en links/incoming/ del repositorio de GitHub
 * (allí una acción lo junta en links/songs.txt, que es lo que leen las apps).
 *
 * Hace falta en el Worker:
 *   - una base de datos D1 enlazada con el nombre DB
 *   - el secreto GITHUB_TOKEN (clave de GitHub con permiso de escritura de contenido SOLO en el repositorio)
 *   - la variable REPO, p. ej. LiliumVLK/YouTxuf
 *   - un disparador Cron diario (p. ej. 15 3 * * *)
 */
const MAX_BATCH = 20, MAX_PER_DAY = 400;
const OTHER = ['cover', 'karaoke', 'instrumental', 'live', 'en vivo', 'directo', 'remix', 'tribute', 'tributo', 'nightcore', 'sped up', 'slowed', '8d',
  'reaction', 'reaccion', 'lesson', 'tutorial', 'acoustic', 'acustico', 'piano version', 'made famous', 'originally performed', 'in the style of', 'backing track', 'mashup'];

export const norm = (s) => (s || '').normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
const has = (hay, needle) => !!needle && (' ' + hay + ' ').includes(' ' + needle + ' ');
export const artists = (credit) => {
  const full = norm(credit);
  if (!full || ['various artists', 'varios artistas', 'various', 'unknown', 'unknown artist'].includes(full)) return [];
  const out = [];
  for (const part of (credit || '').split(/\s+(?:feat\.?|ft\.?|featuring|duet with|with|vs\.?|con|presents|pres\.?|and|y|x)\s+|\s*[&,;/+]\s*/i)) {
    const n = norm(part);
    if (n.length >= 2 && !out.includes(n)) out.push(n);
  }
  return out.length ? out : [full];
};
const baseTitle = (title) => {
  const b = (title || '').replace(/\([^)]*\)|\[[^\]]*\]/g, ' ').replace(/\s+-\s+(remaster(ed)?|single version|album version|radio edit|mono|stereo|\d{4} remaster).*$/i, ' ');
  return norm(b) || norm(title);
};
/** Los nombres que firman un vídeo: los del canal y los que van en el título separados por guion, barra o paréntesis. */
const credited = (vName, vAuthor) => {
  const up = (vAuthor || '').replace(/\s*-\s*topic\s*$/i, '').replace(/\s*vevo\s*$/i, '');
  const out = new Set(artists(up));
  const whole = norm(up), glued = whole.replace(/ /g, '');
  if (whole) out.add(whole);
  out.add('~' + glued);
  for (const suf of ['official', 'oficial', 'music', 'musica', 'tv', 'band', 'channel', 'videos']) if (glued.endsWith(suf) && glued.length > suf.length + 1) out.add('~' + glued.slice(0, -suf.length));
  for (const part of (vName || '').split(/\s+[-–—|:•~]\s+|[()\[\]]|\s+by\s+/i)) for (const a of artists(part)) out.add(a);
  return out;
};
/** ¿Ese vídeo (su título y su canal) es esa canción de ese artista? El artista tiene que firmar el vídeo: que su nombre
 *  aparezca dentro de otro («Rock All Stars») no vale. Tampoco valen covers, directos, karaokes… si el título no lo dice. */
export const matches = (artist, title, vName, vAuthor) => {
  const name = norm(vName);
  const nt = norm(title), bt = baseTitle(title), as = artists(artist);
  if (!nt || !as.length) return false;      // sin artista concreto no se puede comprobar: no se acepta
  let tOk = has(name, nt) || has(name, bt);
  if (!tOk && bt) tOk = bt.split(' ').every((w) => has(name, w));
  if (!tOk) return false;
  const cr = credited(vName, vAuthor);
  if (!as.some((a) => cr.has(a) || cr.has('~' + a.replace(/ /g, '')))) return false;
  const want = nt + ' ' + norm(artist);
  return !OTHER.some((w) => has(name, w) && !has(want, w));
};

const json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { 'Content-Type': 'application/json' } });
let ready = false;
const init = async (env) => {
  if (ready) return;
  await env.DB.batch([
    env.DB.prepare('CREATE TABLE IF NOT EXISTS link (k TEXT PRIMARY KEY, vid TEXT NOT NULL, day TEXT, pub INTEGER DEFAULT 0)'),
    env.DB.prepare('CREATE TABLE IF NOT EXISTS lim (who TEXT, day TEXT, n INTEGER, PRIMARY KEY (who, day))'),
  ]);
  ready = true;
};
const sha = async (s) => {
  const b = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(s));
  return [...new Uint8Array(b)].slice(0, 8).map((x) => x.toString(16).padStart(2, '0')).join('');
};
const oembed = async (vid) => {
  const r = await fetch('https://www.youtube.com/oembed?format=json&url=' + encodeURIComponent('https://www.youtube.com/watch?v=' + vid));
  if (r.status !== 200) return null;
  try { return await r.json(); } catch (e) { return null; }
};

const propose = async (req, env) => {
  await init(env);
  let body;
  try { body = await req.json(); } catch (e) { return json({ error: 'json' }, 400); }
  if (!Array.isArray(body) || !body.length || body.length > MAX_BATCH) return json({ error: 'batch' }, 400);
  const day = new Date().toISOString().slice(0, 10);
  const who = await sha((req.headers.get('CF-Connecting-IP') || '') + '|' + day);      // no se guarda la IP, solo una huella que cambia cada día
  const lim = await env.DB.prepare('SELECT n FROM lim WHERE who=? AND day=?').bind(who, day).first();
  if (lim && lim.n >= MAX_PER_DAY) return json({ error: 'limit' }, 429);
  const out = [];
  for (const it of body) {
    const a = typeof it.a === 'string' ? it.a.slice(0, 200) : '', t = typeof it.t === 'string' ? it.t.slice(0, 200) : '', v = typeof it.v === 'string' ? it.v : '';
    const na = norm(a), nt = norm(t);
    if (!na || !nt || !/^[A-Za-z0-9_-]{11}$/.test(v)) { out.push('bad'); continue; }
    const k = na + '|' + nt;
    const old = await env.DB.prepare('SELECT vid FROM link WHERE k=?').bind(k).first();
    if (old) { out.push('known'); continue; }      // lo ya aceptado no se cambia
    const o = await oembed(v);
    if (!o) { out.push('later'); continue; }       // YouTube no contesta ahora: que lo proponga otro día
    if (!matches(a, t, o.title, o.author_name)) { out.push('no'); continue; }
    await env.DB.prepare('INSERT OR IGNORE INTO link (k, vid, day, pub) VALUES (?, ?, ?, 0)').bind(k, v, day).run();
    out.push('ok');
  }
  await env.DB.prepare('INSERT INTO lim (who, day, n) VALUES (?, ?, ?) ON CONFLICT (who, day) DO UPDATE SET n = n + excluded.n').bind(who, day, body.length).run();
  return json(out);
};

const b64 = (text) => {
  const bytes = new TextEncoder().encode(text);
  let s = '';
  for (let i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
  return btoa(s);
};
/** Una vez al día: lo aceptado y aún no publicado se deja como archivo nuevo en el repositorio. */
const publish = async (env) => {
  await init(env);
  const rs = await env.DB.prepare('SELECT rowid AS id, k, vid FROM link WHERE pub=0 ORDER BY rowid LIMIT 20000').all();
  const rows = rs.results || [];
  if (!rows.length) return 'nada nuevo';
  const text = rows.map((r) => r.k + '\t' + r.vid).join('\n') + '\n';
  const name = new Date().toISOString().replace(/[:.]/g, '-') + '.txt';
  const r = await fetch('https://api.github.com/repos/' + env.REPO + '/contents/links/incoming/' + name, {
    method: 'PUT',
    headers: { Authorization: 'Bearer ' + env.GITHUB_TOKEN, 'User-Agent': 'youtxuf-links', Accept: 'application/vnd.github+json', 'Content-Type': 'application/json' },
    body: JSON.stringify({ message: 'Enlaces nuevos: ' + rows.length, content: b64(text), branch: env.BRANCH || 'main' }),
  });
  if (r.status !== 201 && r.status !== 200) return 'GitHub ' + r.status + ' ' + (await r.text()).slice(0, 200);
  await env.DB.prepare('UPDATE link SET pub=1 WHERE pub=0 AND rowid<=?').bind(rows[rows.length - 1].id).run();
  await env.DB.prepare('DELETE FROM lim WHERE day<?').bind(new Date(Date.now() - 3 * 864e5).toISOString().slice(0, 10)).run();
  return 'publicados ' + rows.length;
};

export default {
  async fetch(req, env) {
    const u = new URL(req.url);
    try {
      if (req.method === 'POST' && u.pathname === '/p') return await propose(req, env);
      if (req.method === 'GET' && u.pathname === '/') {
        await init(env);
        const c = await env.DB.prepare('SELECT COUNT(*) AS n, SUM(pub=0) AS p FROM link').first();
        return json({ ok: true, enlaces: c.n || 0, sin_publicar: c.p || 0 });
      }
      /* para probar la publicación a mano: /publicar?clave=<los 8 primeros caracteres de GITHUB_TOKEN> */
      if (req.method === 'GET' && u.pathname === '/publicar' && env.GITHUB_TOKEN && u.searchParams.get('clave') === env.GITHUB_TOKEN.slice(0, 8)) return json({ resultado: await publish(env) });
      return json({ error: 'no' }, 404);
    } catch (e) { return json({ error: String(e).slice(0, 200) }, 500); }
  },
  async scheduled(ev, env, ctx) { ctx.waitUntil(publish(env)); },
};
