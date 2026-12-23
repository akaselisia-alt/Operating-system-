# iOS 26-style Android Launcher

Native Android launcher in Kotlin + Jetpack Compose that recreates the iOS 26 experience as closely as Android allows. An independent implementation: no Apple code or assets.

## Features (all wired to real behaviour)
- Home Screen with PackageManager app discovery and launching; HOME launcher intent filter
- Drag-and-drop reordering, jiggle edit mode, drag between pages, dock drag; app folders (create by dropping, rename, move out, delete)
- App Library with automatic categories; live-filter Search with web fallback
- Widgets (Clock, Calendar, Battery, Notes) with resize / move / remove
- Lock Screen: clock with customisable colour/weight, depth-effect wallpapers, widgets, notifications, flashlight and camera buttons
- Control Centre (torch, volume, window brightness, dark mode, media controls; Wi-Fi/Bluetooth/airplane show live state and open the system panel, because Android forbids third-party apps from toggling them)
- Notification Centre + Dynamic-Island-style banner via `NotificationListenerService`
- iOS-style Settings app, wallpaper picker (generated wallpapers + your photo)
- Layout and settings persisted with DataStore; light/dark; reduce-motion, haptics, screen-reader labels
- App-open animation replaced by a photo splash (`res/drawable-nodpi/open_splash.jpg`)

## Build & test
```
gradle :app:testDebugUnitTest :app:assembleDebug
```
CI (`.github/workflows/build.yml`) runs both on every push and uploads the debug APK.

## Browser prototype
Open `prototype/index.html` in a browser (press `l` to re-lock).

## Honest limits
- The in-launcher lock screen does not replace Android's secure keyguard.
- Glass is a real blurred-backdrop approximation, not Apple's renderer; Apple fonts/icons can't be shipped.
- Verified so far: unit tests and a debug build on CI. Not yet tested on a physical device (drag-and-drop feel, notification access, performance).
