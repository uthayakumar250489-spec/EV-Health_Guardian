# Deployment guide — EV Health Guardian

## What is ready
- Public read-only web dashboard: index.html, style.css, app.js.
- Config placeholder: config.js.
- Java 21 companion app: java/CloudPublisher.java.
- Restrictive database rules template: firebase/database.rules.json.

**The website is not live until Firebase is configured, the Java publisher is running and GitHub Pages is enabled.**

## Step 1 — Firebase (Spark / no billing)
1. Create a Firebase project in https://console.firebase.google.com/.
2. Build > Realtime Database > Create database. Copy its HTTPS database URL, including region.
3. Project Settings > General > Add app > Web. Copy the Web API key (not a secret).
4. Authentication > Sign-in method > Email/Password > Enable.
5. Authentication > Users > Add user. Create a **new dedicated publisher** email/password (not your Gmail app password). Copy that user's **UID** from the Users table.
6. Realtime Database > Rules. Paste the file firebase/database.rules.json, replacing REPLACE_WITH_PUBLISHER_UID with the dedicated user's actual UID, then Publish. Other paths remain private. Only the newest station telemetry is public. **Never use test-mode write rules in production.**
7. Edit config.js: verify the Firebase database URL in config.js (already entered: https://ev-health-guardian-default-rtdb.firebaseio.com). No passwords in web files.

## Step 2 — Java RMI publisher
1. Back up your existing Eclipse project EVHealthGaurdian.
2. Add java/CloudPublisher.java to the existing package `evgaurdian`. Do **not** modify existing classes or ESP32 code.
3. In Eclipse, Run Configurations > Java Application > CloudPublisher > Environment add:
   - FIREBASE_DB_URL = full HTTPS Realtime Database URL
   - FIREBASE_WEB_API_KEY = Firebase Project Settings > General > Web API key
   - FIREBASE_PUBLISHER_EMAIL = dedicated publisher email address
   - FIREBASE_PUBLISHER_PASSWORD = its new password
4. Start the existing **Dashboard** and click **START MONITORING**. Confirm live sensors.
5. Run CloudPublisher as a **second** Java application (separate from Dashboard). Console should print `Published ...`.
6. Confirm Firebase Realtime Database displays `stations/EV-001/latest`.

The publisher does not open COM3; it only calls your existing Java RMI service on localhost port 5012 and uploads fresh measurements. Keep laptop, Dashboard and CloudPublisher running for live data. The web dashboard shows OFFLINE if the reading is over 12 seconds old. Simulated fault values are not published, intentionally: the site reflects only real sensor measurements.

**Security:** No publisher password, Gmail credential, idToken, or Firebase private credentials belong in GitHub. Firebase database URL and Web API key can appear in the public read-only web configuration; write permissions are enforced by database security rules.

## Step 3 — GitHub Pages
1. In GitHub repo Settings > Pages > Build and deployment select **Deploy from a branch**.
2. Choose **main** and **/(root)**, then Save.
3. Open https://uthayakumar250489-spec.github.io/EV-Health_Guardian/ .
4. If it says configuration required, verify config.js points to the Firebase database URL.
5. Test using mobile data, with the Java app still running on the laptop.

This is a low-voltage educational demo, not a certified EV charging safety monitor.
