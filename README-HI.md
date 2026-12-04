# NIGHT AI v0.3 — GitHub Upload & Build Guide

NIGHT AI ek Android voice/chat assistant aur Node.js API server hai. Is repository me Android source, Vercel server aur GitHub Actions APK build workflow diya gaya hai.

## 1. GitHub par upload (sirf ek baar)

1. ZIP ko extract karein.
2. Extracted `NIGHT-AI` folder ke andar ki sabhi files/folders repository ke root me upload karein. `NIGHT-AI/NIGHT-AI/...` jaisa double folder na banayein.
3. `.github` folder bhi upload karein; isme APK build workflow hai.
4. `.env` ya koi real API key/token upload na karein. `.env.example` safe template hai.
5. Commit changes karein.

Repository root ka expected pattern:

(repository root)/
├── .github/workflows/android-apk.yml
├── .gitignore
├── README-HI.md
├── android-app/
│   ├── app/
│   ├── build.gradle.kts
│   ├── gradle.properties
│   └── settings.gradle.kts
└── night-server/
    ├── src/
    ├── .env.example
    ├── package.json
    └── vercel.json

## 2. APK kaise milega

GitHub repository me Actions tab kholein → Build NIGHT AI APK workflow select karein → Run workflow dabayein. Workflow green/success ho jaaye to us run ko kholein → neeche Artifacts me NIGHT-AI-debug-APK download karein. ZIP artifact ke andar app-debug.apk hoga. Ye debug/testing APK hai, Play Store release-signed APK nahi.

Workflow Android SDK wale GitHub runner par build karta hai. Is source package ke saath local machine par APK pehle se bundled nahi hai.

## 3. Server ko Vercel par deploy karna

1. Vercel me isi GitHub repository ko import karein.
2. Project Settings → General → Root Directory me night-server set karein.
3. Environment Variables me neeche ki zaroori values add karein.
4. Deploy karein.
5. https://YOUR-PROJECT.vercel.app/health kholkar { "ok": true } verify karein.
6. Android app kholkar Settings me server URL (https) aur wahi APP_TOKEN daalein.

### Server environment variables

- APP_TOKEN: kam-se-kam 32 random characters ka secret.
- AI_API_KEY: AI provider API key.
- AI_BASE_URL: provider ka OpenAI-compatible API base URL.
- AI_MODEL: tool/function calling support wala model.
- YOUTUBE_API_KEY: public YouTube search ke liye.
- GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, GOOGLE_REDIRECT_URI, GOOGLE_REFRESH_TOKEN: optional YouTube channel management ke liye.
- INSTAGRAM_ACCESS_TOKEN: optional Instagram professional account API ke liye.
- OWNER_NAME: optional display/prompt name.
- ALLOWED_ORIGINS: sirf tab exact website origins ki comma-separated list jab browser-based web client add karein. Native Android client ke liye blank reh sakta hai.

.env.example ko copy karke local .env bana sakte hain, lekin .env GitHub par kabhi commit na karein.

## 4. Optional account connections

### YouTube channel management

Google Cloud me YouTube Data API v3 enable karke OAuth Web Client banayein. Authorized redirect URI ko Vercel URL ke saath /auth/google/callback par set karein. Upar diye Google environment variables set karein, deploy karein, phir owner-only OAuth start URL kholein:

https://YOUR-PROJECT.vercel.app/auth/google/start?key=YOUR_APP_TOKEN

Refresh token ko Vercel ke GOOGLE_REFRESH_TOKEN variable me save karein aur redeploy karein. Is URL/token ko kisi ke saath share na karein.

### Instagram

Instagram integration ke liye eligible Professional (Business/Creator) account, Meta developer configuration, correct permissions aur valid access token chahiye. Personal account support ya har Instagram feature ka access guaranteed nahi hai.

## 5. App capabilities and limitations

- Voice recognition/TTS language device ke speech services aur current app language setting par depend karti hai; current default Hindi (India) hai.
- Phone calls, messages, comments, likes aur posts jaise sensitive actions me app confirmation dikhata hai. WhatsApp/SMS me final send user khud karta hai.
- Android OS permissions, installed apps, network, API quotas, provider availability aur account eligibility ke bina related features kaam nahi karenge.
- App token ko APK se poori tarah secret nahi rakha ja sakta. Private repository, strong unique token, limited access aur token rotation ka istemal karein. Public distribution ke liye per-user authentication/backend design chahiye.
- Server-side write actions ke liye short-lived signed confirmation ticket use hota hai; server arguments ko app se dobara accept nahi karta. In-memory replay protection server instance tak simit ho sakti hai.

## 6. Verification

- Server syntax: npm run check
- Server local run: npm install phir npm run dev
- Android APK: GitHub Actions workflow se assembleDebug
- Actual phone, Google OAuth, Instagram API aur Vercel production behavior ko real credentials/device par alag se test karna zaroori hai.
