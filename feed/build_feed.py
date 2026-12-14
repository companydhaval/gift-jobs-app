#!/usr/bin/env python3
"""
Builds feed/jobs.json — the job list the app downloads.

Runs every day on GitHub Actions (.github/workflows/update-jobs.yml). It:
  1. reads the sources in sources.json (official career pages and RSS feeds),
  2. finds recruitment notices on each page, with apply link / website / HR email,
  3. adds the private-sector jobs you type into manual_jobs.json,
  4. keeps older jobs that are still open, drops expired ones,
  5. writes jobs.json (newest first).

Run locally:  pip install -r requirements.txt && python build_feed.py
"""
from __future__ import annotations

import hashlib
import json
import re
import sys
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from urllib.parse import urljoin, urlparse

import feedparser
import requests
from bs4 import BeautifulSoup

HERE = Path(__file__).resolve().parent
SOURCES = HERE / "sources.json"
MANUAL = HERE / "manual_jobs.json"
OUT = HERE / "jobs.json"

IST = timezone(timedelta(hours=5, minutes=30))
TODAY = datetime.now(IST).date()
KEEP_UNDATED_DAYS = 30          # jobs without a last date stay this long
MAX_DETAIL_FETCHES = 25         # detail pages opened per run to look for apply links / emails
UA = "Mozilla/5.0 (Linux; Android 14) GiftJobsHubBot/1.0 (+job listing aggregator)"

JOB_WORDS = re.compile(
    r"recruit|vacanc|advertisement no|advt|notification for|engagement of|walk[- ]?in|apprentice|"
    r"hiring|posts? of|applications? (are |is )?invited|inviting applications|appointment of|"
    r"deputation|contract basis|contractual|project (staff|positions?|fellow|assistant)|"
    r"(junior|senior) (research|resident)|research fellow|trainee|officers? in grade|"
    r"advertisement for (the )?(post|position)|positions? of|vacancy notice",
    re.I,
)
NOT_JOB_WORDS = re.compile(
    r"\b(results?|answer keys?|admit cards?|call letters?|syllabus|marks|cut[- ]?off|merit list|"
    r"interview schedule|shortlist(ed)?|selected candidates|tenders?|rti|archives?|login|extension of (the )?last date|corrigendum|addendum)\b",
    re.I,
)
# link text that says nothing about the job: use the table row's text instead
GENERIC_LINK = re.compile(r"^(download|view|click here|read more|details|apply|pdf|advertisement)\b|\(\d+(\.\d+)? ?(kb|mb)\)|^(english|hindi)", re.I)
NAV_TITLE = re.compile(r"\b(faqs?|home|career progression|career development|about|current opportunities|view all|centre wise)\b", re.I)
DEVANAGARI = re.compile(r"[\u0900-\u097F]")


def is_job_title(title: str) -> bool:
    if len(title) < 20 or NAV_TITLE.search(title) or NOT_JOB_WORDS.search(title):
        return False
    if len(DEVANAGARI.findall(title)) > len(title) * 0.3:   # Hindi duplicate of an English notice
        return False
    return bool(JOB_WORDS.search(title))
GIFT_WORDS = re.compile(r"gift\s*city|gift\s*sez|giftcl|ifsca|\bifsc\b", re.I)
EMAIL_RE = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")
HR_EMAIL_HINT = re.compile(r"hr|career|recruit|job|hiring|talent|people", re.I)
APPLY_TEXT = re.compile(r"apply\s*(online|now|here)?|online\s*application|registration|register", re.I)

MONTHS = {m: i for i, m in enumerate(
    ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"], 1)}
DATE_PATTERNS = [
    (re.compile(r"\b(\d{1,2})[./-](\d{1,2})[./-](20\d\d)\b"), "dmy"),
    (re.compile(r"\b(20\d\d)-(\d{1,2})-(\d{1,2})\b"), "ymd"),
    (re.compile(r"\b(\d{1,2})(?:st|nd|rd|th)?\s+([A-Za-z]{3,9})\.?,?\s+(20\d\d)\b"), "dMy"),
    (re.compile(r"\b([A-Za-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(20\d\d)\b"), "Mdy"),
]


# ----------------------------------------------------------------- helpers
STATUS: list[str] = []


def log(*a):
    msg = " ".join(str(x) for x in a)
    STATUS.append(msg)
    print(msg, file=sys.stderr, flush=True)


def clean(text: str | None) -> str:
    return re.sub(r"\s+", " ", text or "").strip(" -–|: ")


def find_dates(text: str) -> list[date]:
    out = []
    for rx, kind in DATE_PATTERNS:
        for m in rx.finditer(text or ""):
            try:
                if kind == "dmy":
                    d, mo, y = int(m[1]), int(m[2]), int(m[3])
                elif kind == "ymd":
                    y, mo, d = int(m[1]), int(m[2]), int(m[3])
                elif kind == "dMy":
                    d, mo, y = int(m[1]), MONTHS[m[2][:3].lower()], int(m[3])
                else:
                    mo, d, y = MONTHS[m[1][:3].lower()], int(m[2]), int(m[3])
                out.append(date(y, mo, d))
            except (KeyError, ValueError):
                pass
    return out


def last_date_from(text: str) -> date | None:
    """Closing date: the date after 'last date/closing/till', else the latest date in the text."""
    m = re.search(r"(last|closing|end|due)\s*date|till|upto|up to|before|deadline", text or "", re.I)
    if m:
        after = find_dates(text[m.end(): m.end() + 60])
        if after:
            return after[0]
    dates = find_dates(text)
    return max(dates) if dates else None


def job_id(sector: str, title: str, link: str | None) -> str:
    key = f"{sector}|{title.lower()}|{(link or '').lower()}"
    return hashlib.sha1(key.encode()).hexdigest()[:16]


def site_root(url: str) -> str:
    p = urlparse(url)
    return f"{p.scheme}://{p.netloc}"


def get(session: requests.Session, url: str) -> requests.Response:
    r = session.get(url, timeout=25, headers={"User-Agent": UA, "Accept-Language": "en-IN,en;q=0.9"})
    r.raise_for_status()
    return r


def pick_email(text: str, prefer_hr: bool = True) -> str | None:
    emails = [e.rstrip(".") for e in EMAIL_RE.findall(text or "")]
    emails = [e for e in emails if not re.search(r"\.(png|jpg|gif|pdf)$", e, re.I)]
    if not emails:
        return None
    if prefer_hr:
        for e in emails:
            if HR_EMAIL_HINT.search(e.split("@")[0]):
                return e
    return emails[0]


def make_job(src: dict, title: str, link: str | None, context_text: str = "", email: str | None = None) -> dict:
    title = clean(title)[:200]
    ld = last_date_from(context_text)
    text_for_gift = f"{title} {context_text}"
    return {
        "id": job_id(src["sector"], title, link),
        "title": title,
        "organization": src.get("organization", src["name"]),
        "sector": src["sector"],
        "location": src.get("location") or ("GIFT City, Gandhinagar" if GIFT_WORDS.search(text_for_gift) else None),
        "giftCity": bool(src.get("giftCity") or GIFT_WORDS.search(text_for_gift)),
        "postedDate": None,
        "lastDate": ld.isoformat() if ld else None,
        "applyUrl": link,
        "companyWebsite": src.get("website") or site_root(src["url"]),
        "hrEmail": email or src.get("hrEmail"),
        "salary": None,
        "experience": None,
        "summary": None,
        "sourceName": src["name"],
        "sourceUrl": src["url"],
    }


# ----------------------------------------------------------------- source readers
def read_rss(session, src) -> list[dict]:
    feed = feedparser.parse(get(session, src["url"]).content)
    jobs = []
    for e in feed.entries:
        title = clean(e.get("title"))
        link = e.get("link") or None
        if not title or NOT_JOB_WORDS.search(title) or (src.get("filter", True) and not is_job_title(title)):
            continue
        summary = clean(BeautifulSoup(e.get("summary", ""), "html.parser").get_text(" "))
        job = make_job(src, title, link, f"{title} {summary}", pick_email(summary))
        if e.get("published_parsed"):
            job["postedDate"] = date(*e.published_parsed[:3]).isoformat()
        jobs.append(job)
    return jobs


def row_text_for(a) -> str:
    """Text of the table row / list item that contains a link (for titles and dates)."""
    for parent in a.parents:
        if parent.name in ("tr", "li", "p") or (parent.name == "div" and len(parent.get_text(strip=True)) > 20):
            return clean(parent.get_text(" "))
    return clean(a.get_text(" "))


def row_title(a) -> str | None:
    """In a table row, the longest cell is usually the post title (skips serial no., dates, 'View')."""
    tr = a.find_parent("tr")
    if not tr:
        return None
    cells = [clean(td.get_text(" ")) for td in tr.find_all("td")]
    cells = [c for c in cells if len(c) >= 15 and not re.fullmatch(r"[\d\s./:-]+", c)]
    return max(cells, key=len) if cells else None


def read_links(session, src) -> list[dict]:
    """Generic reader for official 'Careers / Recruitment / What's new' pages."""
    soup = BeautifulSoup(get(session, src["url"]).content, "html.parser")
    for tag in soup(["script", "style", "nav", "header", "footer"]):
        tag.decompose()
    page_host = urlparse(src["url"]).netloc
    jobs, seen = [], set()
    for a in soup.find_all("a", href=True):
        href = a["href"].strip()
        if href.startswith(("#", "javascript:", "mailto:", "tel:")):
            continue
        link = urljoin(src["url"], href)
        anchor = clean(a.get_text(" "))
        context = row_text_for(a)
        title = anchor if len(anchor) >= 15 and not GENERIC_LINK.search(anchor) else (row_title(a) or context)
        if link in seen or not is_job_title(title):
            continue
        # stay on the official site unless it links to a well-known application portal
        host = urlparse(link).netloc
        if host and host != page_host and not host.endswith((".gov.in", ".nic.in", ".org.in", ".ac.in")):
            continue
        seen.add(link)
        mail = a.find_parent(["tr", "li"])
        email = None
        if mail:
            m = mail.find("a", href=re.compile(r"^mailto:", re.I))
            email = m["href"][7:].split("?")[0] if m else pick_email(mail.get_text(" "))
        jobs.append(make_job(src, title, link, context, email))
    return jobs[: src.get("max", 40)]


def read_table(session, src) -> list[dict]:
    """For pages that list openings as table rows without a link per job."""
    soup = BeautifulSoup(get(session, src["url"]).content, "html.parser")
    jobs = []
    for tr in soup.find_all("tr"):
        cells = tr.find_all(["td", "th"])
        if len(cells) < 2 or tr.find("th") and not tr.find("td"):
            continue
        title = clean(cells[0].get_text(" "))
        if len(title) < 4 or title.lower().startswith(("position", "post name", "sr", "s.no")):
            continue
        row = clean(tr.get_text(" "))
        a = tr.find("a", href=True)
        link = urljoin(src["url"], a["href"]) if a and not a["href"].startswith(("mailto:", "#")) else src["url"]
        jobs.append(make_job(src, title, link, row, pick_email(row)))
    return jobs[: src.get("max", 40)]


READERS = {"rss": read_rss, "links": read_links, "table": read_table}


def enrich(session, jobs: list[dict]) -> None:
    """Open HTML detail pages to find an 'Apply online' link and an HR email."""
    budget = MAX_DETAIL_FETCHES
    for job in jobs:
        url = job.get("applyUrl")
        if budget <= 0 or not url or url.lower().endswith(".pdf") or url == job.get("sourceUrl"):
            continue
        budget -= 1
        try:
            r = get(session, url)
            if "html" not in r.headers.get("content-type", ""):
                continue
            soup = BeautifulSoup(r.text, "html.parser")
            for a in soup.find_all("a", href=True):
                if APPLY_TEXT.search(clean(a.get_text(" "))) and not a["href"].startswith(("#", "javascript:")):
                    if a["href"].startswith("mailto:"):
                        job["hrEmail"] = job["hrEmail"] or a["href"][7:].split("?")[0]
                    else:
                        job["applyUrl"] = urljoin(url, a["href"])
                    break
            text = soup.get_text(" ")
            job["hrEmail"] = job["hrEmail"] or pick_email(text)
            if not job["lastDate"]:
                ld = last_date_from(clean(text))
                if ld and ld >= TODAY:
                    job["lastDate"] = ld.isoformat()
        except Exception as e:  # noqa: BLE001 - one bad page must not stop the run
            log(f"   detail skipped {url}: {e}")


# ----------------------------------------------------------------- manual jobs
def load_manual() -> list[dict]:
    if not MANUAL.exists():
        return []
    items = json.loads(MANUAL.read_text(encoding="utf-8")).get("jobs", [])
    out = []
    for m in items:
        if not m.get("title"):
            continue
        sector = "govt" if m.get("sector") == "govt" else "private"
        link = m.get("applyUrl")
        out.append({
            "id": m.get("id") or job_id(sector, m["title"], link or m.get("hrEmail") or m.get("organization")),
            "title": clean(m["title"]),
            "organization": m.get("organization", ""),
            "sector": sector,
            "location": m.get("location"),
            "giftCity": bool(m.get("giftCity", GIFT_WORDS.search(f"{m.get('location', '')} {m['title']}"))),
            "postedDate": m.get("postedDate") or TODAY.isoformat(),
            "lastDate": m.get("lastDate"),
            "applyUrl": link,
            "companyWebsite": m.get("companyWebsite"),
            "hrEmail": m.get("hrEmail"),
            "salary": m.get("salary"),
            "experience": m.get("experience"),
            "summary": m.get("summary"),
            "sourceName": m.get("sourceName") or m.get("organization"),
            "sourceUrl": m.get("sourceUrl") or link or m.get("companyWebsite"),
        })
    return out


# ----------------------------------------------------------------- main
def still_open(job: dict) -> bool:
    if job.get("lastDate"):
        try:
            return date.fromisoformat(job["lastDate"]) >= TODAY
        except ValueError:
            pass
    first = job.get("postedDate") or job.get("firstSeen")
    try:
        return (TODAY - date.fromisoformat(first)).days <= KEEP_UNDATED_DAYS
    except (TypeError, ValueError):
        return True


def build(sources: list[dict], previous: list[dict], session=None) -> list[dict]:
    session = session or requests.Session()
    fresh: list[dict] = []
    for src in sources:
        if not src.get("enabled", True):
            continue
        reader = READERS.get(src.get("type", "links"))
        try:
            found = reader(session, src)
            log(f"OK   {src['name']}: {len(found)} jobs")
            fresh.extend(found)
        except Exception as e:  # noqa: BLE001
            log(f"FAIL {src['name']}: {e}")

    manual_ids = {j["id"] for j in load_manual()}
    previous = [j for j in previous if j["id"] in manual_ids or is_job_title(j.get("title", ""))]
    prev_by_id = {j["id"]: j for j in previous}
    new_only = [j for j in fresh if j["id"] not in prev_by_id]
    enrich(session, new_only)
    fresh.extend(load_manual())

    merged: dict[str, dict] = {}
    for job in fresh:
        old = prev_by_id.get(job["id"])
        if old:  # keep the details we found before (apply link, email, first-seen date)
            for k in ("applyUrl", "hrEmail", "lastDate", "postedDate"):
                job[k] = job.get(k) or old.get(k)
            job["firstSeen"] = old.get("firstSeen") or TODAY.isoformat()
        job.setdefault("firstSeen", TODAY.isoformat())
        job["postedDate"] = job.get("postedDate") or job["firstSeen"]
        merged.setdefault(job["id"], job)
    # sources that failed today keep their previous, still-open jobs
    for old in previous:
        merged.setdefault(old["id"], old)

    jobs = [j for j in merged.values() if still_open(j)]
    jobs.sort(key=lambda j: (j.get("firstSeen", ""), j.get("postedDate", "")), reverse=True)
    return jobs


def main() -> int:
    sources = json.loads(SOURCES.read_text(encoding="utf-8"))["sources"]
    previous = []
    if OUT.exists():
        try:
            previous = json.loads(OUT.read_text(encoding="utf-8")).get("jobs", [])
        except json.JSONDecodeError:
            pass
    jobs = build(sources, previous)
    payload = {
        "updatedAt": datetime.now(IST).strftime("%d %b %Y, %I:%M %p IST"),
        "count": len(jobs),
        "jobs": jobs,
    }
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=1), encoding="utf-8")
    log(f"Wrote {len(jobs)} jobs to {OUT}")
    # Plain-text report of the last run (which sources worked), kept in the repo.
    (HERE / "last_run.txt").write_text(payload["updatedAt"] + "\n" + "\n".join(STATUS) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
