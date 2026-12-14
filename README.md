# GIFT Jobs Hub — Android app

A free Android app with two sections, **Private Sector** and **Government Sector**. It lists GIFT City jobs and
government recruitment notices. The list updates every day, users get daily alerts, and every job has an
**Apply now** link, the company or official website, or an **HR email** button. An optional **UPI donation**
screen shows your QR code.

```
gift-jobs-app/
├─ app/                     Android app (Kotlin + Jetpack Compose)
├─ feed/
│   ├─ sources.json         official websites checked every day   ← edit to add sources
│   ├─ manual_jobs.json     private / GIFT City jobs you add by hand ← edit to add jobs
│   ├─ build_feed.py        the collector (runs on GitHub, free)
│   └─ jobs.json            the list the app downloads (auto-updated)
├─ .github/workflows/
│   ├─ update-jobs.yml      runs the collector every day (6:17 AM and 3:13 PM IST)
│   └─ build-app.yml        builds the test APK and the Play Store .aab
├─ docs/
│   ├─ privacy-policy.html  required by Google Play (hosted free with GitHub Pages)
│   └─ store-listing.md     store text and Play Console answers, ready to paste
├─ store-assets/            512×512 icon and 1024×500 feature graphic
└─ gradle.properties        YOUR SETTINGS (email, UPI, donations on/off)
```

## How it works

```
Official sites (UPSC, IFSCA, RBI, GPSC, OJAS…) + your manual_jobs.json
        │  every day, GitHub Actions runs feed/build_feed.py
        ▼
feed/jobs.json on GitHub  ──►  App downloads it (on open, on pull-to-refresh, and once a day in the background)
                                  └─► notification "5 new jobs added today"
```
There's no server to pay for: GitHub runs the collector and hosts the list for free.

---

## Step-by-step: from this folder to Google Play

### 1. Put the project on GitHub (about 10 minutes)
1. Create a free account at github.com.
2. Create a **new public repository** named `gift-jobs-app`. It has to be **public**: the app reads the job list from
   it, and free GitHub Pages hosting needs it too.
3. Upload all the files in this folder. On the repo page, click **Add file → Upload files** and drag in everything,
   including the hidden `.github` folder. If your computer hides it, install GitHub Desktop and publish the folder from there.
4. **Settings → Actions → General → Workflow permissions** → choose **Read and write permissions** → Save.
5. **Settings → Pages** → Source: *Deploy from a branch* → Branch `main`, folder `/docs` → Save.
   Your privacy policy will then be at `https://YOUR_USERNAME.github.io/gift-jobs-app/privacy-policy.html`.
6. **Actions** tab → *Update job list (daily)* → **Run workflow**. After 1–2 minutes, `feed/jobs.json` fills with jobs.
   Open the run's log to see which sources worked (`OK`) and which failed (`FAIL`).

### 2. Fill in your settings
Edit `gradle.properties` on GitHub (click the file → pencil icon):
- `FEED_URL` → replace `companydhaval` with your username
- `CONTACT_EMAIL` → your email (shown in the app; employers use it to send you jobs)
- `PRIVACY_URL` → the GitHub Pages link from step 1.5
- `UPI_ID` / `UPI_NAME` → already set to `dhavalchavda2110@okicici`; check that the name matches your bank name
- `DONATIONS_ENABLED` → `true` or `false` (see the warning below)

Also replace `companydhaval@gmail.com` in `docs/privacy-policy.html` and `docs/store-listing.md`.

### 3. Build the app
**Option A – Android Studio (easiest on Windows or Mac):** install Android Studio, **File → Open** this folder, and wait
for "Gradle sync" to finish.
- To test: connect your phone (USB debugging on) and press ▶ Run.
- For Play Store: **Build → Generate Signed App Bundle / APK → Android App Bundle → Create new…** key store.
  Save the `.jks` file and its passwords somewhere safe; you need them for every update. Then **Finish** → you get `app-release.aab`.

**Option B – no Android Studio (built on GitHub):** see step 4 to add your key, then **Actions → Build Android app →
Run workflow**. When it finishes, download `app-debug-apk` (to test on your phone) and `app-release-aab` (for Play Store).

### 4. (Option B only) Add your upload key to GitHub
Create a key once (needs Java, or use Android Studio's wizard from Option A):
```
keytool -genkeypair -v -keystore upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```
Then in the repo: **Settings → Secrets and variables → Actions → New repository secret**, add:
| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | output of `base64 -w0 upload.jks` (Mac: `base64 -i upload.jks`) |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | `upload` |
| `KEY_PASSWORD` | the key password |

Never upload the `.jks` file itself to the repository.

### 5. Google Play Console
1. Sign up at play.google.com/console ($25 one-time fee, identity verification).
2. **Create app** → name *GIFT Jobs Hub*, App, Free.
3. Fill in **Store listing**, **Data safety**, **Content rating**, **Target audience**, **Ads**, **App access** and
   **Privacy policy** using `docs/store-listing.md`. Upload the images from `store-assets/` plus 2–4 phone screenshots.
4. **Testing → Closed testing** → create a release → upload `app-release.aab` → add testers.
   **Personal accounts created after 13 Nov 2023 must have at least 12 testers opted in for 14 days in a row**
   before you can apply for Production. Ask friends and family to join through the test link and keep the app
   installed. Organization (business) accounts don't need this step.
5. After 14 days: **Apply for production** → answer the questions → release.
6. Each later update: build again (the GitHub build raises the version number automatically; in Android Studio,
   increase `VERSION_CODE` in `gradle.properties`) and upload the new `.aab`.

---

## Adding jobs and sources

**Private / GIFT City jobs by hand:** edit `feed/manual_jobs.json`, copy the `_template` block into `"jobs": [ … ]`
and fill it in. Saving the file starts the update automatically, and the job appears in the app within minutes.
Include at least one of `applyUrl`, `companyWebsite` or `hrEmail`. Only add real openings you have permission to
share, for example ones companies email to your `CONTACT_EMAIL` through the app's "Employers: post a job for free" button.

**More official websites:** add a block to `feed/sources.json`:
- `"type": "rss"` for an RSS feed
- `"type": "links"` for a careers or recruitment page with links to notices (works on most government sites)
- `"type": "table"` for a page listing openings in a table without links

**Don't add** LinkedIn, Naukri, Indeed or other job portals as sources. Their terms don't allow automated copying.
The app links to their GIFT City searches instead (Private tab → "Search more GIFT City jobs").

## Things to know
- **Donations and Google Play:** Google's payments policy only allows in-app donation links for verified tax-exempt
  charities. Personal UPI donations can be flagged; Google has asked other apps (e.g. AnkiDroid) to remove donation
  buttons for this reason. If you get a "Payments policy" email, set `DONATIONS_ENABLED=false`, rebuild and upload.
  Keeping the UPI ID on your own website or social media is always allowed.
- **Some government sites block servers outside India.** GitHub's servers are in the US, so a few sources may show
  `FAIL`. Disable them in `sources.json` (the app still links to them under "Official recruitment websites"), or run
  `python feed/build_feed.py` from a computer in India and upload the new `jobs.json`.
- Websites change their layout. Check the *Update job list* log once a week; a source showing `0 jobs` for a long time
  may need a different URL.
- The government-information rules (no government logos, clear "not affiliated" disclaimer, and an official source
  link on every job) are already built in. Keep them, because Google rejects apps without them.

## Run the collector on your computer
```
cd feed
pip install -r requirements.txt
python build_feed.py      # updates jobs.json
python -m pytest -q       # offline self-tests
```
