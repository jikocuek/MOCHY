# MOCHY Backend

FastAPI metadata/search backend using the official YouTube Data API v3 and LRCLIB lookup.

## Run
```bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Set YOUTUBE_DATA_API_KEY in .env
uvicorn app.main:app --reload
```
API docs: http://localhost:8000/docs

## Important provider limitations
YouTube Data API provides searchable metadata and thumbnails, not a public direct music-stream URL or unrestricted background playback. This backend intentionally does not scrape protected streams or fabricate playable URLs. For playback, integrate an authorized provider that supplies playback rights and a supported SDK/URL. LRCLIB may return lyrics only when a matching entry exists; availability and licensing vary. The current Android project exposes API contracts and UI but the full playback-provider adapter and timed-lyrics mapping still need a provider with appropriate rights.
