# RayNeo MapsNav

A **Google Maps Turn-by-Turn Navigation** bridge for **RayNeo iO** smart glasses + **Android**, designed to work **alongside the official RayNeo AI app** (no unpairing required, installs alongside `RayNeo KeepList`).

## Why a Dedicated Bridge App?

Google Maps posts a continuously mutating *ongoing* notification (often using custom `RemoteViews` or Android 15/16 Live Updates) that companion apps like **RayNeo AI** either ignore or fail to format cleanly for the compact green waveguide display.

**RayNeo MapsNav** listens to Google Maps' live navigation updates on your phone, parses the turn direction (using text, `RemoteViews` hierarchy, accessibility descriptions, and maneuver icon bitmap analysis), filters out noisy per-second ticks, and pushes crisp, waveguide-ready turn cards directly to your RayNeo iO glasses.

---

## Features

- **Zero-Touch Background Forwarding (`NotificationListenerService`)**: Start navigating in Google Maps as usual — turns stream automatically to your RayNeo iO display.
- **Smart Approach Alerts & Anti-Spam Throttling**: Pushes immediately on every new maneuver, rerouting, arrival, and key approach milestones (`1 mi`, `0.5 mi`, `0.25 mi`, `650 ft`, `330 ft`, `150 ft`, `65 ft`) without flooding Bluetooth.
- **Multi-Strategy Google Maps Parser + Bitmap Arrow Fallback**: Reads standard extras, `RemoteViews` layouts, view `contentDescription`, and even analyzes Google Maps' turn-arrow icon bitmap when Google Maps only shows a street name in text.
- **Waveguide-Tuned Layouts**: Switch between `Compact HUD`, `Turn Focus`, and `Ultra Minimal`, with either `Unicode Arrows (← → ↑)` or `ASCII Tags ([L] [R] [^])`.
- **Force Fresh Alert Mode**: Briefly cancels & re-posts the non-ongoing HUD notification so RayNeo AI reliably treats every turn update as a fresh alert.
- **Built-in 8-Step Demo Route**: Test your RayNeo iO glasses display right from your desk before hitting the road.
- **Quick Launch Google Maps**: Enter a destination, pick `Drive / Walk / Bike`, and launch straight into Google Maps navigation.
- **Raw Maps Capture Inspector**: Built-in debug log in **Setup & Debug** showing raw fields captured from Google Maps.

---

## Quick Start

### 1. Install the APK

Connect your Android phone with USB debugging enabled (or transfer `app-debug.apk` to your phone):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r rayneo-maps-nav\app\build\outputs\apk\debug\app-debug.apk
```

### 2. Enable Permissions & RayNeo AI Forwarding

1. Open **RayNeo MapsNav** on your phone.
2. Grant **Notification Access** (so the app can read Google Maps' active navigation card) and **Post Notifications**.
   - *Tip (Android 13–16 sideloading)*: If Notification Access is greyed out after installing via APK tap (not ADB), tap **Setup & Debug → This App Info → ⋮ (top right) → Allow restricted settings**, then enable Notification Access.
3. Keep your RayNeo iO paired with the official **RayNeo AI** app.
4. In **RayNeo AI → Notifications**, turn **ON** notifications for **RayNeo MapsNav** (and turn **OFF** Google Maps there so you don't receive duplicate/broken cards).
5. Tap **Demo Route** in **RayNeo MapsNav** to watch an 8-step simulated trip stream directly onto your RayNeo iO waveguide!

### 3. Tip for Android 15 / 16 Google Maps "Live Updates"

If Google Maps uses Android's experimental **Live Updates** chip instead of a standard ongoing notification on your device, open **Setup & Debug → Maps App Info → Notifications** and turn off **Live Updates** for Google Maps so it posts standard parseable navigation updates.
