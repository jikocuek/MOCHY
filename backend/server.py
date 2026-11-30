"""MOCHY backend. Metadata: ytmusicapi (library TIDAK RESMI, tanpa login/API key). Lirik: LRCLIB."""
import json, logging, os, re, threading, time
from collections import OrderedDict, defaultdict, deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs
import requests

PORT = int(os.getenv("PORT", "8080"))
COUNTRY = os.getenv("COUNTRY", "ID")
LANG = os.getenv("YT_LANGUAGE", "en")
TIMEOUT = float(os.getenv("TIMEOUT", "12"))
RATE = int(os.getenv("RATE_PER_MINUTE", "120"))
log = logging.getLogger("mochy")

class ApiError(Exception):
    def __init__(self, status, message):
        super().__init__(message); self.status = status

class TimeoutSession(requests.Session):
    def request(self, *a, **k):
        k.setdefault("timeout", TIMEOUT)
        return super().request(*a, **k)

_yt = None
def yt():
    global _yt
    if _yt is None:
        from ytmusicapi import YTMusic
        _yt = YTMusic(language=LANG, location=COUNTRY, requests_session=TimeoutSession())
    return _yt

_cache, _lock, _hits = OrderedDict(), threading.Lock(), defaultdict(deque)
def cached(key, ttl, fn):
    with _lock:
        item = _cache.get(key)
        if item and item[0] > time.time(): return item[1]
    value = fn()
    with _lock:
        _cache[key] = (time.time() + ttl, value); _cache.move_to_end(key)
        while len(_cache) > 500: _cache.popitem(last=False)
    return value

def allowed(ip):
    now = time.time()
    with _lock:
        q = _hits[ip]
        while q and q[0] <= now - 60: q.popleft()
        if len(q) >= RATE: return False
        q.append(now); return True

def thumb(x):
    t = x.get("thumbnails") or x.get("thumbnail") or []
    if isinstance(t, dict): t = t.get("thumbnails", [])
    url = t[-1]["url"] if t else ""
    return re.sub(r"=w\d+-h\d+", "=w544-h544", url)

def names(x):
    a = x.get("artists") or []
    return ", ".join(i["name"] for i in a if i.get("name")) or x.get("artist") or x.get("author") or ""

def song(x, art=""):
    if not x.get("videoId") or x.get("isAvailable") is False: return None
    album = x.get("album")
    return {"type": "song", "id": x["videoId"], "title": x.get("title") or "",
            "subtitle": names(x), "image": thumb(x) or art,
            "album": album.get("name", "") if isinstance(album, dict) else album or ""}

def songs(rows, art=""):
    return [s for s in (song(r, art) for r in rows or []) if s]

def album_card(x):
    if not x.get("browseId"): return None
    return {"type": "album", "id": x["browseId"], "title": x.get("title") or "",
            "subtitle": names(x) or str(x.get("year") or ""), "image": thumb(x), "album": ""}

def artist_card(x):
    i = x.get("browseId")
    if not i: return None
    name = x.get("artist") or x.get("title") or ""
    if not name and x.get("artists"): name = x["artists"][0].get("name", "")
    return {"type": "artist", "id": i, "title": name, "subtitle": x.get("subscribers") or "Artis",
            "image": thumb(x), "album": ""}

def cards(fn, rows):
    return [c for c in (fn(r) for r in rows or []) if c]

def search(q, kind):
    if not q: raise ApiError(400, "Parameter q wajib diisi")
    if kind not in ("songs", "artists", "albums"): raise ApiError(400, "Filter tidak valid")
    rows = yt().search(q, filter=kind, limit=25)
    if kind == "songs": return {"items": songs(rows)}
    return {"items": cards(album_card if kind == "albums" else artist_card, rows)}

def song_info(i):
    d = yt().get_song(i).get("videoDetails")
    if not d: raise ApiError(404, "Lagu tidak ditemukan")
    return {"type": "song", "id": i, "title": d.get("title", ""), "subtitle": d.get("author", ""),
            "image": thumb(d), "album": "", "duration": int(d.get("lengthSeconds") or 0)}

def album(i):
    a = yt().get_album(i)
    return {"title": a.get("title", ""), "subtitle": names(a), "image": thumb(a),
            "items": songs(a.get("tracks"), thumb(a))}

def artist(i):
    a = yt().get_artist(i)
    return {"title": a.get("name", ""), "subtitle": a.get("subscribers") or "", "image": thumb(a),
            "items": songs((a.get("songs") or {}).get("results")),
            "albums": cards(album_card, (a.get("albums") or {}).get("results"))}

def playlist(i):
    p = yt().get_playlist(i, limit=100)
    return {"title": p.get("title", ""), "subtitle": "", "image": thumb(p), "items": songs(p.get("tracks"))}

def related(i):
    rows = yt().get_watch_playlist(videoId=i, radio=True, limit=25).get("tracks")
    return {"items": [s for s in songs(rows) if s["id"] != i]}

def charts():
    return cached("charts", 1800, lambda: yt().get_charts(COUNTRY))

def trending():
    videos = charts().get("videos") or []
    if isinstance(videos, dict): videos = videos.get("items") or []
    if not videos: raise ApiError(502, "Chart tidak tersedia")
    if videos[0].get("videoId"): return {"items": songs(videos)}
    return playlist(videos[0]["playlistId"])

def popular_artists():
    rows = charts().get("artists") or []
    if isinstance(rows, dict): rows = rows.get("items") or []
    return {"items": cards(artist_card, rows)}

def new_releases():
    return {"items": cards(album_card, yt().get_explore().get("new_releases"))}

def lyrics(title, artist_name):
    if not title: raise ApiError(400, "Parameter title wajib diisi")
    clean = re.sub(r"\([^)]*\)|\[[^\]]*\]", "", title).strip() or title
    first = artist_name.split(",")[0].replace(" - Topic", "").strip()
    r = requests.get("https://lrclib.net/api/search", params={"track_name": clean, "artist_name": first},
                     headers={"User-Agent": "MOCHY/2.0"}, timeout=TIMEOUT)
    r.raise_for_status()
    rows = r.json()
    hit = next((x for x in rows if x.get("syncedLyrics")), None) or \
          next((x for x in rows if x.get("plainLyrics")), None)
    if not hit: return {"found": False, "synced": "", "plain": "", "source": "LRCLIB"}
    return {"found": True, "synced": hit.get("syncedLyrics") or "", "plain": hit.get("plainLyrics") or "",
            "source": f"LRCLIB · {hit.get('trackName')} - {hit.get('artistName')}"}

def route(path, q):
    if path == "/health": return {"ok": True}
    simple = {"/search": (300, lambda: search(q.get("q", "").strip(), q.get("filter", "songs"))),
              "/trending": (1800, trending), "/new-releases": (3600, new_releases),
              "/artists/popular": (3600, popular_artists),
              "/lyrics": (86400, lambda: lyrics(q.get("title", ""), q.get("artist", "")))}
    key = path + "?" + json.dumps(q, sort_keys=True)
    if path in simple: return cached(key, *simple[path])
    m = re.fullmatch(r"/(songs|albums|artists|playlists|recommendations)/([\w-]{2,100})", path)
    if not m: raise ApiError(404, "Endpoint tidak ditemukan")
    fn = {"songs": song_info, "albums": album, "artists": artist,
          "playlists": playlist, "recommendations": related}[m[1]]
    return cached(key, 900, lambda: fn(m[2]))

class Handler(BaseHTTPRequestHandler):
    timeout = 30
    def do_GET(self):
        u = urlparse(self.path)
        try:
            if not allowed(self.client_address[0]): raise ApiError(429, "Terlalu banyak permintaan")
            status, body = 200, route(u.path, {k: v[0][:200] for k, v in parse_qs(u.query).items()})
        except ApiError as e:
            status, body = e.status, {"error": str(e)}
        except requests.Timeout:
            status, body = 504, {"error": "Sumber data terlalu lama merespons"}
        except Exception:
            log.exception("Gagal: %s", u.path)
            status, body = 502, {"error": "Gagal mengambil data dari sumber"}
        data = json.dumps(body).encode()
        try:
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers(); self.wfile.write(data)
        except (BrokenPipeError, ConnectionResetError): pass
    def log_message(self, fmt, *args): log.info("%s %s", self.client_address[0], fmt % args)

if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    log.info("MOCHY backend di port %s", PORT)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
