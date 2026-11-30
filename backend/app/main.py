from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from pydantic_settings import BaseSettings
from cachetools import TTLCache
import httpx, os, logging

class Settings(BaseSettings):
    youtube_data_api_key: str = ""
    lrclib_base_url: str = "https://lrclib.net/api"
    app_name: str = "MOCHY API"
    cors_origins: str = "*"
    class Config: env_file = ".env"

cfg = Settings()
app = FastAPI(title=cfg.app_name, version="1.0.0")
app.add_middleware(CORSMiddleware, allow_origins=cfg.cors_origins.split(","), allow_methods=["*"], allow_headers=["*"])
cache = TTLCache(maxsize=512, ttl=300)
logging.basicConfig(level=logging.INFO)
log = logging.getLogger("mochy")

@app.get("/health")
async def health():
    return {"status":"ok","service":"mochy-api","catalog":"youtube-data-api" if cfg.youtube_data_api_key else "not-configured"}

@app.get("/api/search")
async def search(q: str = Query(min_length=1), type: str = "songs"):
    key=f"search:{type}:{q.lower()}"
    if key in cache: return cache[key]
    if not cfg.youtube_data_api_key:
        raise HTTPException(503, "YOUTUBE_DATA_API_KEY belum dikonfigurasi di backend.")
    params={"part":"snippet","q":q,"type":"video","videoCategoryId":"10","maxResults":20,"key":cfg.youtube_data_api_key}
    async with httpx.AsyncClient(timeout=15) as client:
        r=await client.get("https://www.googleapis.com/youtube/v3/search",params=params)
    if r.status_code != 200: raise HTTPException(r.status_code, "YouTube Data API request failed")
    items=[]
    for x in r.json().get("items",[]):
        sn=x.get("snippet",{}); vid=x.get("id",{}).get("videoId")
        if not vid: continue
        items.append({"id":vid,"title":sn.get("title","Unknown"),"artist":sn.get("channelTitle",""),"album":None,
          "artwork":sn.get("thumbnails",{}).get("high",{}).get("url"),"durationMs":None,"playableUrl":None,"provider":"youtube"})
    result={"tracks":items}
    cache[key]=result
    return result

@app.get("/api/trending")
async def trending():
    if not cfg.youtube_data_api_key: raise HTTPException(503,"Configure YOUTUBE_DATA_API_KEY.")
    params={"part":"snippet","chart":"mostPopular","videoCategoryId":"10","regionCode":"ID","maxResults":20,"key":cfg.youtube_data_api_key}
    async with httpx.AsyncClient(timeout=15) as client: r=await client.get("https://www.googleapis.com/youtube/v3/videos",params=params)
    if r.status_code != 200: raise HTTPException(r.status_code,"Trending API request failed")
    tracks=[]
    for x in r.json().get("items",[]):
        sn=x.get("snippet",{})
        tracks.append({"id":x["id"],"title":sn.get("title",""),"artist":sn.get("channelTitle",""),"artwork":sn.get("thumbnails",{}).get("high",{}).get("url"),"provider":"youtube","playableUrl":None})
    return {"tracks":tracks}

@app.get("/api/recommendations")
async def recommendations():
    raise HTTPException(501,"Recommendations require a configured personalization/catalog provider.")

@app.get("/api/lyrics/{track_id}")
async def lyrics(track_id: str):
    # LRCLIB requires artist/title metadata; caller should use the metadata lookup route below.
    raise HTTPException(501,"Lyrics lookup needs title and artist metadata. Use /api/lyrics/search?track_name=...&artist_name=...")

@app.get("/api/lyrics/search")
async def lyrics_search(track_name: str, artist_name: str = ""):
    async with httpx.AsyncClient(timeout=12) as client:
        r=await client.get(f"{cfg.lrclib_base_url}/get",params={"track_name":track_name,"artist_name":artist_name})
    if r.status_code == 404: raise HTTPException(404,"Lyrics not found")
    if r.status_code != 200: raise HTTPException(r.status_code,"Lyrics provider unavailable")
    data=r.json()
    return {"synced":bool(data.get("syncedLyrics")),"source":"LRCLIB","plainLyrics":data.get("plainLyrics"),"syncedLyrics":data.get("syncedLyrics")}

@app.get("/api/metadata/{video_id}")
async def metadata(video_id: str):
    if not cfg.youtube_data_api_key: raise HTTPException(503,"Configure YOUTUBE_DATA_API_KEY.")
    async with httpx.AsyncClient(timeout=12) as client:
        r=await client.get("https://www.googleapis.com/youtube/v3/videos",params={"part":"snippet,contentDetails","id":video_id,"key":cfg.youtube_data_api_key})
    if r.status_code != 200: raise HTTPException(r.status_code,"Metadata provider failed")
    data=r.json().get("items",[])
    if not data: raise HTTPException(404,"Track not found")
    x=data[0]; sn=x["snippet"]
    return {"id":video_id,"title":sn["title"],"artist":sn["channelTitle"],"description":sn.get("description",""),"provider":"youtube","playback":"Open through an authorized YouTube playback experience; no direct stream URL is exposed."}
