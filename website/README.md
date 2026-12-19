# pintask website

Plain static HTML/CSS/JS — no build step, no framework, no external dependencies (fonts,
analytics, CDNs). Three pages: product showcase (`index.html`), `changelog.html` (mirrors
[`CHANGELOG.md`](../CHANGELOG.md)) and `privacy.html` (mirrors [`PRIVACY_POLICY.md`](../PRIVACY_POLICY.md)).

## Preview locally

Open `index.html` directly in a browser, or serve the folder so relative links behave exactly
like a real deployment:

```bash
cd website
python3 -m http.server 8000
# then open http://localhost:8000
```

## Deploy

Any static host works (GitHub Pages, Netlify, Vercel, Cloudflare Pages) — point it at this
`website/` folder as the site root.

**This repo ships with `.github/workflows/pages.yml`**, which deploys the `website/` folder to
GitHub Pages on every push to `main`/`master` that touches it (or on demand via "Run workflow").
Note that the basic "Deploy from a branch" option in Pages settings only serves `/` or `/docs` —
it cannot serve a `/website` subfolder, which is why this uses the GitHub Actions deployment
method instead. To turn it on:

1. Push this repo to GitHub as a repo named `pintask` under the `hpnightowl` account (so it
   lands at `hpnightowl.github.io/pintask`, as a *project* Pages site — distinct from the
   `hpnightowl.github.io` *user* Pages site, which is a separate repo and untouched by this).
2. In that repo: Settings → Pages → Source → **GitHub Actions** (one-time, in the GitHub web UI).
3. Push (or re-run the workflow) — it deploys to `https://hpnightowl.github.io/pintask/`.

## Keeping it in sync

This site has no build step, so when the source docs change, update the matching HTML by hand:

- New release → add an entry to `CHANGELOG.md`, then add a matching `<article class="release">`
  block to `changelog.html` (copy the most recent one as a template).
- Privacy policy change → edit `PRIVACY_POLICY.md`, then mirror the change in `privacy.html`
  and bump the "Last updated" date in both.
- New screenshot → drop it in `assets/screenshots/` and reference it from `index.html`.

The Play Store link in the nav/CTAs assumes the live listing is at
`https://play.google.com/store/apps/details?id=com.hpnightowl.pintask` — confirm that once the
app is actually published under this `applicationId`.
