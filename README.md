# EV Health Guardian — Live Web Dashboard

### [🌐 Open EV Health Guardian Web Dashboard](https://uthayakumar250489-spec.github.io/EV-Health_Guardian/)

> The page is published as a web interface. Real sensor readings will appear only after Firebase and the Java CloudPublisher are configured and running.


This repository hosts the companion **read-only web dashboard** for the existing ESP32 + Java RMI + Weka project. The desktop app remains the source of sensor readings and AI classifications.

## Status

Web deployment files are being prepared. **No cloud backend is configured yet.** Do not treat sample data as live ESP32 measurements.

## Deployment plan

ESP32 USB serial → existing Java RMI server → separate Java cloud publisher → Firebase Realtime Database → GitHub Pages browser dashboard.

Security: the dashboard will be a public, read-only view of non-sensitive telemetry. Only an authenticated publisher may write. Do not commit Gmail app passwords, Firebase private credentials, or local databases.
