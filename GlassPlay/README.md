# Glass Play

Black, glassy Android music app. Online search with no ads, offline downloads, Bluetooth and earphone animations, and a feed that learns your favourite genres.

## Run it

1. Install Android Studio (free): https://developer.android.com/studio
2. Open Android Studio, choose Open, and pick this `GlassPlay` folder. Let Gradle sync (needs internet the first time).
3. Get a free Jamendo client id at https://devportal.jamendo.com and paste it into `app/src/main/java/com/glassplay/music/data/Models.kt` (`JAMENDO_CLIENT_ID`).
4. Plug in your Android phone (USB debugging on) and press Run.

## Settings

- `Config.ONLY_WIFI = true` means search, streaming and downloads work only on wifi. Set it to `false` to allow mobile data too.

## Where things are

- `data/` Jamendo API, downloader, on-device storage (downloads, listening time, favourite genres)
- `MusicViewModel.kt` player, wifi detection, Bluetooth and earphone detection, feed logic
- `ui/App.kt` screens: home, search, mini and full player, three-dot menu, downloads
- `ui/Components.kt` glass style, search bar, download animation, earphone/Bluetooth animation

## Not done yet

- Playback in the background with a lock-screen notification (needs a MediaSession service)
- App icon
