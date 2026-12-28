# Deploying Apex Blitz Legal Site on Cloudflare Pages (via GitHub)

This folder (`site/`) contains the static **English (default) & French** website for **Apex Blitz**:
- `index.html` — Official game homepage
- `privacy.html` — Privacy Policy (no AdMob policy yet)
- `terms.html` — Terms of Use
- `data-deletion.html` — Data Deletion instructions
- `contact.html` — Contact & Support (`samuelbayeka59@gmail.com`)
- `style.css` & `app.js` — Styling and safe EN/FR toggle + French translation banner

## Exact Setup Steps (Auto-deploy on every GitHub push)
1. In AI Studio, click **Push to GitHub** so your repo contains the `/site` folder.
2. Open the **Cloudflare Dashboard** → **Workers & Pages** → **Create** → **Pages** → **Connect to Git**.
3. Select your **Apex Blitz** GitHub repository and branch (usually `main`).
4. Set the **Build configuration**:
   - **Framework preset**: `None`
   - **Build command**: *(leave empty)*
   - **Build output directory**: `site`
5. Click **Save and Deploy**.
6. Every time you modify a file inside `/site` and push to GitHub, Cloudflare Pages automatically redeploys the updated legal pages in a few seconds.
7. Copy your deployed Cloudflare Pages HTTPS URL (e.g. `https://<project>.pages.dev`) and paste it into `OFFICIAL_SITE_BASE_URL` inside `app/src/main/java/com/example/ui/screens/HomeHubScreen.kt`.
