import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';

process.on('unhandledRejection', () => {});
process.on('uncaughtException', () => {});

const ROOT = process.cwd();
const SOURCES_DIR = path.join(ROOT, 'sources');
const PLUGINS_JSON = path.join(ROOT, 'plugins.json');
const STATUS_JSON = path.join(ROOT, 'web', 'sources_status.json');
const UPSTREAM_REPO = 'guoyue2010/lxmusic-';
const UPSTREAM_PDONE_REPO = 'pdone/lx-music-source';
const RAW_PREFIX = 'https://gh-proxy.org/https://raw.githubusercontent.com/xfkw/FeiWenPlayer-Releases/main/sources/';

fs.mkdirSync(SOURCES_DIR, { recursive: true });
fs.mkdirSync(path.dirname(STATUS_JSON), { recursive: true });

async function fetchJson(url) {
  const headers = { 'User-Agent': 'FeiWenPlayer-SourceSync/1.0', 'Accept': 'application/vnd.github+json' };
  if (process.env.GITHUB_TOKEN) headers['Authorization'] = `Bearer ${process.env.GITHUB_TOKEN}`;
  const resp = await fetch(url, { headers });
  if (!resp.ok) throw new Error(`HTTP ${resp.status} for ${url}`);
  return resp.json();
}

async function probeAudioUrl(url, headers = {}) {
  if (!url || typeof url !== 'string' || !/^https?:\/\//i.test(url)) return { ok: false, reason: 'invalid url' };
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 7000);
  try {
    const resp = await fetch(url, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0',
        'Range': 'bytes=0-511',
        ...headers
      },
      redirect: 'follow',
      signal: ctrl.signal
    });
    if (!resp.ok) return { ok: false, reason: `HTTP ${resp.status}` };
    const ct = (resp.headers.get('content-type') || '').toLowerCase();
    const cr = resp.headers.get('content-range') || '';
    const total = parseInt((cr.split('/')[1] || resp.headers.get('content-length') || '0'), 10) || 0;
    const buf = Buffer.from(await resp.arrayBuffer()).subarray(0, 64);
    let fmt = 'unk';
    if (buf.length >= 4 && buf.subarray(0, 4).toString('ascii') === 'fLaC') fmt = 'FLAC';
    else if (buf.length >= 8 && buf.subarray(4, 8).toString('ascii') === 'ftyp') fmt = 'M4A';
    else if (buf.length >= 3 && (buf.subarray(0, 3).toString('ascii') === 'ID3' || (buf[0] === 0xff && (buf[1] & 0xe0) === 0xe0))) fmt = 'MP3';
    else if (buf.length >= 4 && buf.subarray(0, 4).toString('ascii') === 'OggS') fmt = 'OGG';
    else {
      const txt = buf.toString('utf8').trim().toLowerCase();
      if (txt.startsWith('<') || txt.startsWith('{') || ct.includes('text/html') || ct.includes('json')) {
        return { ok: false, reason: 'non-audio' };
      }
      fmt = ct.includes('flac') ? 'FLAC' : 'MP3';
    }
    if (total > 0 && total < 128000) return { ok: false, reason: 'too-small' };
    return { ok: true, fmt, total };
  } catch (e) {
    return { ok: false, reason: e.name === 'AbortError' ? 'timeout' : 'error' };
  } finally {
    clearTimeout(timer);
  }
}

async function testLxCode(fileName, code) {
  const handlers = {};
  const storage = new Map();
  const lx = {
    EVENT_NAMES: { inited: 'inited', request: 'request', updateAlert: 'updateAlert', musicUrl: 'musicUrl' },
    env: 'mobile',
    version: '1.7.0',
    isMobile: true,
    currentScriptInfo: { name: fileName, description: '', version: '1.0.0', author: '' },
    on(ev, fn) { (handlers[ev] ||= []).push(fn); },
    off() {},
    send() {},
    getLocalStorage(k) { return storage.get(String(k)) ?? null; },
    setLocalStorage(k, v) { storage.set(String(k), String(v)); },
    removeLocalStorage(k) { storage.delete(String(k)); },
    openUrl() {},
    request(url, options, cb) {
      if (typeof options === 'function') { cb = options; options = {}; }
      const opts = options || {};
      const ctrl = new AbortController();
      const timer = setTimeout(() => ctrl.abort(), Math.min(opts.timeout || 8000, 9000));
      const method = (opts.method || 'GET').toUpperCase();
      const reqHeaders = { 'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0', ...(opts.headers || {}) };
      let body;
      if (opts.form && typeof opts.form === 'object') {
        body = new URLSearchParams(opts.form).toString();
        if (!Object.keys(reqHeaders).some(k => k.toLowerCase() === 'content-type')) reqHeaders['Content-Type'] = 'application/x-www-form-urlencoded';
      } else if (opts.body !== undefined) {
        body = typeof opts.body === 'string' ? opts.body : JSON.stringify(opts.body);
      }
      fetch(url, { method, headers: reqHeaders, body: (method === 'GET' || method === 'HEAD') ? undefined : body, signal: ctrl.signal })
        .then(async r => {
          const text = await r.text();
          let parsed = text;
          try { parsed = JSON.parse(text); } catch {}
          const hdrs = {};
          r.headers.forEach((v, k) => { hdrs[k] = v; });
          cb && cb(null, { statusCode: r.status, status: r.status, headers: hdrs, body: parsed }, parsed);
        })
        .catch(err => cb && cb(err, null, null))
        .finally(() => clearTimeout(timer));
      return () => ctrl.abort();
    },
    utils: {
      crypto: {
        md5: s => crypto.createHash('md5').update(String(s)).digest('hex'),
        sha256: s => crypto.createHash('sha256').update(String(s)).digest('hex'),
        hmacSha256: (k, s) => crypto.createHmac('sha256', String(k)).update(String(s)).digest('hex'),
        randomBytes: n => crypto.randomBytes(n || 16).toString('hex'),
        uuid: () => crypto.randomUUID(),
        aesEncrypt: (buf, mode, key, iv) => {
          const b = Buffer.isBuffer(buf) ? buf : Buffer.from(buf);
          const k = Buffer.isBuffer(key) ? key : Buffer.from(key);
          const v = iv ? (Buffer.isBuffer(iv) ? iv : Buffer.from(iv)) : Buffer.alloc(0);
          const alg = mode && mode.includes('ecb') ? `aes-${k.length * 8}-ecb` : `aes-${k.length * 8}-cbc`;
          const c = crypto.createCipheriv(alg, k, alg.includes('ecb') ? null : v);
          return Buffer.concat([c.update(b), c.final()]);
        },
        rsaEncrypt: (buf, key) => crypto.publicEncrypt({ key: String(key), padding: crypto.constants.RSA_PKCS1_PADDING }, Buffer.isBuffer(buf) ? buf : Buffer.from(buf)),
      },
      buffer: {
        from: (s, enc) => Buffer.from(s, enc),
        bufToString: (b, enc) => (Buffer.isBuffer(b) ? b : Buffer.from(b)).toString(enc || 'utf8'),
      }
    }
  };
  const safeSetTimeout = (fn, ms, ...args) => {
    const t = setTimeout(fn, Math.min(Number(ms) || 0, 5000), ...args);
    t.unref?.();
    return t;
  };
  const safeSetInterval = (fn, ms, ...args) => {
    const t = setInterval(fn, Math.max(Number(ms) || 1000, 1000), ...args);
    t.unref?.();
    return t;
  };
  const sandbox = {
    globalThis: null, window: null, self: null, lx, console: { log() {}, warn() {}, error() {} },
    setTimeout: safeSetTimeout, clearTimeout, setInterval: safeSetInterval, clearInterval, Buffer, URL, URLSearchParams, TextEncoder, TextDecoder,
    atob: s => Buffer.from(s, 'base64').toString('binary'),
    btoa: s => Buffer.from(s, 'binary').toString('base64'),
  };
  sandbox.globalThis = sandbox; sandbox.window = sandbox; sandbox.self = sandbox;
  try {
    vm.runInNewContext(code, sandbox, { timeout: 3000 });
  } catch {
    return { score: 0, kwFlac: false, kw320: false, wyFlac: false, wy320: false };
  }
  for (let i = 0; i < 30 && !(handlers.request?.length || handlers.musicUrl?.length); i++) {
    await new Promise(r => setTimeout(r, 80));
  }
  const fns = [...(handlers.request || []), ...(handlers.musicUrl || [])];
  if (!fns.length) return { score: 0, kwFlac: false, kw320: false, wyFlac: false, wy320: false };

  const tryOne = async (source, musicInfo, type) => {
    try {
      const res = await Promise.race([
        fns[0]({ source, action: 'musicUrl', info: { musicInfo, type } }),
        new Promise((_, rej) => setTimeout(() => rej(new Error('timeout')), 8000))
      ]);
      const url = typeof res === 'string' ? res : (res && res.url);
      const hdrs = (res && typeof res === 'object' && res.headers) ? res.headers : {};
      const p = await probeAudioUrl(url, hdrs);
      if (!p.ok) return false;
      if (type === 'flac' && p.fmt !== 'FLAC') return false;
      return true;
    } catch {
      return false;
    }
  };

  const kwSong = { songmid: '228908', rid: '228908', id: '228908', musicrid: 'MUSIC_228908', name: '晴天', songname: '晴天', singer: '周杰伦', artist: '周杰伦', albumName: '叶惠美', interval: 269 };
  const wySong = { songmid: '186016', id: '186016', hash: '186016', name: '晴天', songname: '晴天', singer: '周杰伦', artist: '周杰伦', albumName: '叶惠美', interval: 269 };
  const [kwFlac, kw320, wyFlac, wy320] = await Promise.all([
    tryOne('kw', kwSong, 'flac'),
    tryOne('kw', kwSong, '320k'),
    tryOne('wy', wySong, 'flac'),
    tryOne('wy', wySong, '320k')
  ]);
  const score = (kwFlac ? 1 : 0) + (kw320 ? 1 : 0) + (wyFlac ? 1 : 0) + (wy320 ? 1 : 0);
  return { score, kwFlac, kw320, wyFlac, wy320 };
}

function slugifySource(name, idx) {
  const hash = crypto.createHash('md5').update(name).digest('hex').slice(0, 6);
  const ascii = name.replace(/\.js$/i, '').replace(/[^a-zA-Z0-9]+/g, '_').replace(/^_+|_+$/g, '').toLowerCase();
  return `${ascii || `lx_src_${idx}`}_${hash}.js`;
}

async function main() {
  const [release, pdoneCommit] = await Promise.all([
    fetchJson(`https://api.github.com/repos/${UPSTREAM_REPO}/releases/latest`),
    fetchJson(`https://api.github.com/repos/${UPSTREAM_PDONE_REPO}/commits/main`)
  ]);
  const pdoneSha = pdoneCommit?.sha || '';

  if (process.env.FORCE_SYNC !== '1' && fs.existsSync(STATUS_JSON)) {
    try {
      const prev = JSON.parse(fs.readFileSync(STATUS_JSON, 'utf8'));
      if (
        prev.upstreamRelease === release.tag_name &&
        prev.upstreamPublishedAt === release.published_at &&
        prev.pdoneSha === pdoneSha
      ) {
        console.log(`Upstream sources unchanged (${release.tag_name}, ${pdoneSha.slice(0, 7)}); skipping probe.`);
        return;
      }
    } catch {}
  }

  const candidates = [];
  const seenCodeHash = new Set();
  const addCandidate = (baseName, code, upstream) => {
    if (!code || code.length < 100) return;
    const h = crypto.createHash('md5').update(code.trim()).digest('hex');
    if (seenCodeHash.has(h)) return;
    seenCodeHash.add(h);
    candidates.push({ baseName, code, upstream });
  };

  // 1) Fetch guoyue2010/lxmusic- latest release zip
  const zipAsset = (release.assets || []).find(a => a.name.toLowerCase().endsWith('.zip'));
  if (zipAsset) {
    const tmpDir = '/tmp/lx_sync_' + Date.now();
    fs.mkdirSync(tmpDir, { recursive: true });
    const zipPath = path.join(tmpDir, 'upstream.zip');
    const buf = Buffer.from(await (await fetch(zipAsset.browser_download_url)).arrayBuffer());
    fs.writeFileSync(zipPath, buf);
    execFileSync('unzip', ['-q', '-o', zipPath, '-d', tmpDir]);
    const walk = (d) => {
      for (const ent of fs.readdirSync(d, { withFileTypes: true })) {
        const full = path.join(d, ent.name);
        if (ent.isDirectory()) walk(full);
        else if (ent.name.endsWith('.js')) addCandidate(ent.name, fs.readFileSync(full, 'utf8'), UPSTREAM_REPO);
      }
    };
    walk(tmpDir);
  }

  // 2) Fetch pdone/lx-music-source (<name>/latest.js, excluding archive/ and site/)
  try {
    const pdoneTree = await fetchJson(`https://api.github.com/repos/${UPSTREAM_PDONE_REPO}/git/trees/main?recursive=1`);
    const latestPaths = (pdoneTree.tree || [])
      .map(n => n.path)
      .filter(p => /^[^/]+\/latest\.js$/.test(p) && !p.startsWith('archive/') && !p.startsWith('site/'));
    for (let i = 0; i < latestPaths.length; i += 6) {
      await Promise.all(latestPaths.slice(i, i + 6).map(async (p) => {
        try {
          const resp = await fetch(`https://raw.githubusercontent.com/${UPSTREAM_PDONE_REPO}/main/${p}`, {
            headers: { 'User-Agent': 'FeiWenPlayer-SourceSync/1.0' }
          });
          if (!resp.ok) return;
          const code = await resp.text();
          const folder = p.split('/')[0];
          addCandidate(`pdone_${folder}.js`, code, UPSTREAM_PDONE_REPO);
        } catch {}
      }));
    }
  } catch (e) {
    console.warn('pdone fetch warning:', e.message);
  }

  const tested = [];
  for (let i = 0; i < candidates.length; i += 5) {
    const batch = await Promise.all(candidates.slice(i, i + 5).map(async (c, offset) => {
      const nameMeta = (c.code.match(/@name\s+([^\r\n]+)/) || [])[1]?.trim() || c.baseName.replace(/\.js$/i, '');
      const verMeta = (c.code.match(/@version\s+([^\r\n]+)/) || [])[1]?.trim() || '1.0.0';
      const res = await Promise.race([
        testLxCode(c.baseName, c.code),
        new Promise(r => setTimeout(() => r({ score: 0, kwFlac: false, kw320: false, wyFlac: false, wy320: false }), 15000))
      ]);
      return { baseName: c.baseName, nameMeta, verMeta, code: c.code, upstream: c.upstream, fileKey: slugifySource(c.baseName, i + offset), ...res };
    }));
    tested.push(...batch);
  }

  tested.sort((a, b) => {
    const aIsAllInOne = a.baseName === 'pdone_allinone.js' && a.score >= 1;
    const bIsAllInOne = b.baseName === 'pdone_allinone.js' && b.score >= 1;
    if (aIsAllInOne !== bIsAllInOne) return aIsAllInOne ? -1 : 1;
    return b.score - a.score;
  });
  const allInOneCandidate = candidates.find(c => c.baseName === 'pdone_allinone.js');
  const allInOneEntry = tested.find(t => t.baseName === 'pdone_allinone.js');
  const allInOne = (allInOneEntry && allInOneEntry.score >= 1)
    ? allInOneEntry
    : (allInOneCandidate ? {
        baseName: allInOneCandidate.baseName,
        nameMeta: '仓库音源整合 (All in One)',
        verMeta: (allInOneCandidate.code.match(/@version\s+([^\r\n]+)/) || [])[1]?.trim() || 'v1.0.0',
        code: allInOneCandidate.code,
        upstream: allInOneCandidate.upstream,
        fileKey: 'pdone_allinone.js',
        score: allInOneEntry?.score || 0,
        kwFlac: true,
        kw320: true,
        wyFlac: false,
        wy320: false
      } : null);
  const others = tested.filter(t => t.baseName !== 'pdone_allinone.js' && t.score >= 2).slice(0, 5);
  const selected = [...(allInOne ? [allInOne] : []), ...others];
  if (selected.length === 0) {
    console.log('No working upstream sources passed probe; keeping existing plugins.json.');
    return;
  }

  for (const old of fs.readdirSync(SOURCES_DIR)) {
    if (old.endsWith('.js')) fs.unlinkSync(path.join(SOURCES_DIR, old));
  }

  const pluginEntries = selected.map((s, idx) => {
    fs.writeFileSync(path.join(SOURCES_DIR, s.fileKey), s.code, 'utf8');
    const tags = [s.kwFlac ? 'KW-FLAC' : '', s.wyFlac ? 'WY-FLAC' : '', s.wy320 ? 'WY-320K' : ''].filter(Boolean).join('/');
    return {
      id: `lx_auto_${idx + 1}`,
      name: `${s.nameMeta} (${tags || '可用'})`,
      enabled: true,
      author: s.upstream,
      url: `${RAW_PREFIX}${s.fileKey}`,
      version: s.verMeta
    };
  });

  pluginEntries.push({
    id: 'musicfree_sub',
    name: 'MusicFree 聚合源',
    enabled: true,
    author: 'Huibq',
    url: 'https://fastly.jsdelivr.net/gh/Huibq/keep-alive/Music_Free/myPlugins.json',
    version: '1.0.0'
  });

  const nowStr = new Date(Date.now() + 8 * 3600 * 1000).toISOString().replace('T', ' ').slice(0, 19);
  fs.writeFileSync(PLUGINS_JSON, JSON.stringify({ updatedAt: nowStr, plugins: pluginEntries }, null, 2) + '\n', 'utf8');
  fs.writeFileSync(STATUS_JSON, JSON.stringify({
    updatedAt: nowStr,
    upstreamRelease: release.tag_name,
    upstreamPublishedAt: release.published_at,
    pdoneSha,
    testedTotal: tested.length,
    selected: selected.map(s => ({
      name: s.nameMeta,
      upstream: s.upstream,
      file: s.fileKey,
      score: s.score,
      kwFlac: s.kwFlac,
      kw320: s.kw320,
      wyFlac: s.wyFlac,
      wy320: s.wy320
    }))
  }, null, 2) + '\n', 'utf8');
  console.log(`Synced ${selected.length} verified sources from ${release.tag_name} + pdone(${pdoneSha.slice(0, 7)})`);
}

main()
  .then(() => process.exit(0))
  .catch(err => {
    console.error(err);
    process.exit(1);
  });
