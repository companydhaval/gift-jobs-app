"""Offline tests for build_feed.py (no internet needed):  python -m pytest feed -q"""
import sys
from datetime import timedelta
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import build_feed as bf  # noqa: E402

FUTURE = bf.TODAY + timedelta(days=20)
PAST = bf.TODAY - timedelta(days=20)
F = FUTURE.strftime("%d/%m/%Y")
P = PAST.strftime("%d/%m/%Y")

CAREERS_HTML = f"""
<html><body><nav><a href="/recruitment">Recruitment</a></nav>
<table>
 <tr><th>Sr</th><th>Title</th><th>Last date</th><th>View</th></tr>
 <tr><td>1</td><td>Advertisement for the position of Young Professional at IFSCA, GIFT City</td>
     <td>Last date: {F}</td><td><a href="/Document/Career/yp.pdf">View</a></td></tr>
 <tr><td>2</td><td>Recruitment of Assistant Manager (Grade A) - 20 posts</td><td>{F}</td>
     <td><a href="/jobs/am-grade-a">Details</a> <a href="mailto:recruitment@example.gov.in">Email</a></td></tr>
 <tr><td>3</td><td>Result of Assistant Manager recruitment exam</td><td>{F}</td><td><a href="/result.pdf">View</a></td></tr>
 <tr><td>4</td><td>Tender for housekeeping services</td><td>{F}</td><td><a href="/tender.pdf">View</a></td></tr>
</table></body></html>
"""

TABLE_HTML = f"""
<table><tr><th>Position Name</th><th>Job Description</th></tr>
<tr><td>Assistant Manager, O&amp;M</td><td>Contract 5 years. Last date to apply {F}. Send CV to hr@giftgujarat.in</td></tr>
<tr><td>Company Secretary</td><td>Last date {P}</td></tr></table>
"""


class FakeResp:
    def __init__(self, text, ctype="text/html"):
        self.text, self.content, self.headers = text, text.encode(), {"content-type": ctype}

    def raise_for_status(self):
        pass


class FakeSession:
    def __init__(self, pages):
        self.pages = pages

    def get(self, url, **kw):
        if url not in self.pages:
            raise RuntimeError(f"no page {url}")
        return FakeResp(self.pages[url])


SRC_LINKS = {"name": "IFSCA – Careers", "type": "links", "url": "https://ifsca.gov.in/Career", "sector": "govt",
             "organization": "IFSCA", "website": "https://ifsca.gov.in", "giftCity": True}
SRC_TABLE = {"name": "GIFT openings", "type": "table", "url": "https://gift.example/openings", "sector": "govt",
             "organization": "GIFTCL", "giftCity": True}
DETAIL = '<a href="https://ifsca.example.gov.in/apply">Apply Online</a> Contact: careers@ifsca.gov.in'


def run(previous=None):
    session = FakeSession({
        SRC_LINKS["url"]: CAREERS_HTML,
        SRC_TABLE["url"]: TABLE_HTML,
        "https://ifsca.gov.in/jobs/am-grade-a": DETAIL,
    })
    return bf.build([SRC_LINKS, SRC_TABLE, {**SRC_LINKS, "name": "Broken", "url": "https://down.example"}],
                    previous or [], session)


def test_links_reader_finds_jobs_and_skips_results_and_tenders():
    titles = [j["title"] for j in run()]
    assert any("Young Professional" in t for t in titles)
    assert any("Assistant Manager (Grade A)" in t for t in titles)
    assert not any("Result" in t or "Tender" in t for t in titles)


def test_apply_link_email_and_last_date():
    jobs = {j["title"][:20]: j for j in run()}
    am = next(j for t, j in jobs.items() if t.startswith("Recruitment of Assis"))
    assert am["applyUrl"] == "https://ifsca.example.gov.in/apply"   # found on the detail page
    assert am["hrEmail"] == "recruitment@example.gov.in"            # mailto in the row
    assert am["lastDate"] == FUTURE.isoformat()
    yp = next(j for t, j in jobs.items() if t.startswith("Advertisement"))
    assert yp["applyUrl"].endswith("/Document/Career/yp.pdf")
    assert yp["companyWebsite"] == "https://ifsca.gov.in"
    assert yp["giftCity"] is True


def test_table_reader_keeps_open_and_drops_expired():
    jobs = run()
    om = [j for j in jobs if j["title"].startswith("Assistant Manager, O&M")]
    assert om and om[0]["hrEmail"] == "hr@giftgujarat.in"
    assert not any(j["title"] == "Company Secretary" for j in jobs)


def test_previous_jobs_survive_when_a_source_fails():
    old = {"id": "abc", "title": "Recruitment of Old Open Job posts", "sector": "govt", "lastDate": FUTURE.isoformat(),
           "firstSeen": PAST.isoformat()}
    expired = {"id": "def", "title": "Recruitment of Old Closed Job posts", "sector": "govt", "lastDate": PAST.isoformat()}
    ids = {j["id"] for j in run([old, expired])}
    assert "abc" in ids and "def" not in ids


def test_date_parsing_formats():
    y = bf.TODAY.year + 1
    assert bf.last_date_from(f"Closing date: 5th March {y}") .isoformat() == f"{y}-03-05"
    assert bf.last_date_from(f"published 01-01-{y}, last date 15.02.{y}").isoformat() == f"{y}-02-15"
