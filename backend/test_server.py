"""Tes offline: ytmusicapi diganti objek tiruan (hanya untuk tes)."""
import json, threading, unittest, urllib.request, urllib.error
from unittest.mock import MagicMock
import server

class T(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.s = server.ThreadingHTTPServer(("127.0.0.1", 0), server.Handler)
        threading.Thread(target=cls.s.serve_forever, daemon=True).start()
    @classmethod
    def tearDownClass(cls): cls.s.shutdown(); cls.s.server_close()
    def setUp(self):
        server._cache.clear(); server._hits.clear(); server._yt = MagicMock()
    def get(self, p):
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(
                    f"http://127.0.0.1:{self.s.server_port}{p}") as r: return r.status, json.load(r)
        except urllib.error.HTTPError as e: return e.code, json.load(e)
    def test_search_and_cache(self):
        server._yt.search.return_value = [{"videoId": "abc", "title": "T", "artists": [{"name": "A"}]}, {"title": "x"}]
        for _ in range(2): code, body = self.get("/search?q=t")
        self.assertEqual((code, len(body["items"]), body["items"][0]["subtitle"]), (200, 1, "A"))
        self.assertEqual(server._yt.search.call_count, 1)
    def test_errors(self):
        self.assertEqual(self.get("/search")[0], 400)
        self.assertEqual(self.get("/nope")[0], 404)
        server._yt.get_album.side_effect = KeyError("berubah")
        self.assertEqual(self.get("/albums/abc")[0], 502)
    def test_rate_limit(self):
        old, server.RATE = server.RATE, 2
        try: self.assertEqual([self.get("/health")[0] for _ in range(3)], [200, 200, 429])
        finally: server.RATE = old

if __name__ == "__main__": unittest.main()
