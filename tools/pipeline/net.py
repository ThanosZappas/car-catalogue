"""Polite, cached HTTP for the data pipeline.

- Identifies itself with a descriptive User-Agent.
- Checks robots.txt before fetching from a site (APIs and published data files included), unless the
  caller passes robots=False for a documented reason (see DECISIONS.md).
- Waits at least `min_interval` seconds between requests to the same host (or the site's
  Crawl-delay, whichever is longer).
- Caches every successful response on disk (tools/cache/), so re-running the pipeline does not hit
  the sites again. Delete the cache folder to refresh.
"""
from __future__ import annotations

import hashlib
import json
import time
import urllib.parse
import urllib.robotparser
from pathlib import Path

import requests

ROOT = Path(__file__).resolve().parents[2]
CACHE = ROOT / "tools" / "cache"
UA = "car-catalogue-data-pipeline/0.1 (+https://github.com/ThanosZappas/car-catalogue; open-source, non-commercial)"

_session = requests.Session()
_session.headers["User-Agent"] = UA
_last: dict[str, float] = {}
_robots: dict[str, urllib.robotparser.RobotFileParser] = {}


class Blocked(Exception):
    """robots.txt does not allow this URL for our user agent."""


def _robots_for(url: str) -> urllib.robotparser.RobotFileParser:
    p = urllib.parse.urlsplit(url)
    base = f"{p.scheme}://{p.netloc}"
    if base not in _robots:
        rp = urllib.robotparser.RobotFileParser()
        try:
            r = _session.get(base + "/robots.txt", timeout=30)
            rp.parse(r.text.splitlines() if r.status_code == 200 else [])
        except requests.RequestException:
            rp.parse([])
        _robots[base] = rp
    return _robots[base]


def _wait(url: str, min_interval: float, robots: bool) -> None:
    host = urllib.parse.urlsplit(url).netloc
    delay = min_interval
    if robots:
        cd = _robots_for(url).crawl_delay(UA)
        if cd:
            delay = max(delay, float(cd))
    elapsed = time.time() - _last.get(host, 0)
    if elapsed < delay:
        time.sleep(delay - elapsed)
    _last[host] = time.time()


def _cache_path(url: str, ext: str) -> Path:
    h = hashlib.sha256(url.encode()).hexdigest()[:24]
    host = urllib.parse.urlsplit(url).netloc.replace(":", "_")
    return CACHE / host / f"{h}{ext}"


def get(url: str, *, min_interval: float = 1.0, robots: bool = True, ext: str = ".txt",
        retries: int = 4, timeout: int = 120, cache: bool = True) -> bytes:
    """GET with optional disk cache, robots check and rate limit. Returns the response body."""
    path = _cache_path(url, ext)
    if cache and path.exists():
        return path.read_bytes()
    if robots and not _robots_for(url).can_fetch(UA, url):
        raise Blocked(url)
    err: Exception | None = None
    for attempt in range(retries):
        _wait(url, min_interval, robots)
        try:
            r = _session.get(url, timeout=timeout)
            if r.status_code == 200:
                if cache:
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_bytes(r.content)
                    (path.with_suffix(path.suffix + ".url")).write_text(url)
                return r.content
            if r.status_code in (429, 500, 502, 503, 504):
                err = RuntimeError(f"HTTP {r.status_code} for {url}")
                time.sleep(5 * (attempt + 1))
                continue
            raise RuntimeError(f"HTTP {r.status_code} for {url}: {r.text[:300]}")
        except requests.RequestException as e:
            err = e
            time.sleep(5 * (attempt + 1))
    raise RuntimeError(f"giving up on {url}: {err}")


def get_json(url: str, **kw):
    return json.loads(get(url, ext=".json", **kw))
