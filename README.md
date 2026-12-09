# Floating Friends

Little animated friends - a **butterfly, a bird, a bee and a ladybug** - that float over your other apps
(browser, Facebook, YouTube, anything). Tap, double tap, drag or long press them.

All artwork is original (drawn for this project) and included in the project. No internet access, no ads,
no data collected.

---

## 1. Upload to GitHub (no coding needed)

1. Unzip `FloatingFriends.zip` on your computer. You get a folder named **FloatingFriends**.
2. On github.com click **+ > New repository**. Give it a name (for example `FloatingFriends`), keep it empty
   (do **not** tick "Add a README"), click **Create repository**.
3. On the empty repository page click **uploading an existing file**.
4. Open the unzipped **FloatingFriends** folder, select **everything inside it**
   (`app`, `gradle`, `.github`, `build.gradle.kts`, `settings.gradle.kts`, ...) and drag it into the browser.
   Drag the *contents*, not the outer folder itself.
5. Wait until all files finish uploading, then click **Commit changes**.

**The `.github` folder is hidden on some computers.** Windows: File Explorer > View > Show > Hidden items.
Mac: press Cmd + Shift + . in Finder. If you cannot upload it, do this instead:

1. In your repository click **Add file > Create new file**.
2. In the name box type exactly `.github/workflows/android.yml` (typing each `/` creates a folder).
3. Open `android.yml.copy.txt` from the project, copy everything, paste it into the big editor, click **Commit changes**.

## 2. Build and download the APK

1. Open the **Actions** tab of your repository. If GitHub asks, click the green button to enable workflows.
2. The workflow **Build Floating Friends APK** starts by itself after every upload to `main`/`master`.
   You can also start it by hand: click the workflow name > **Run workflow**.
3. Wait about 5-10 minutes for the first build. A green check mark means success.
4. Click the finished run, scroll down to **Artifacts**, click **FloatingFriends-debug-apk** to download a ZIP.
5. Unzip it: inside is `app-debug.apk`.

If the run shows a red X, open it, click the failed step, copy the red error lines and send them to me - I will fix the project.

## 3. Install and use

1. Copy `app-debug.apk` to your phone and open it. Allow "Install unknown apps" when Android asks.
2. Open **Floating Friends**. Tap **Grant** next to *Display over other apps*, switch the permission on, go back.
3. Allow notifications when asked (optional - the app still works without them).
4. Tap **Start Animation**. Open any other app - your friends float on top. Use **Stop Animation** to end.

### Touch controls
| Gesture | What happens |
|---|---|
| Tap | Butterfly flies away, bird changes direction, bee zooms, ladybug hops |
| Double tap | Special trick (spin / loop) |
| Drag | Move the character yourself |
| Long press | Menu: trick, rest here, fly away, disable this character |

### Settings (home screen and Settings screen)
Choose which characters appear, speed, size, how many (1-8), opacity, flying behavior (gentle / zigzag / energetic),
random movement, touch interactions, landing behavior, optional floating control panel (Pause, Hide, App, Close),
and optional start after phone restart (off by default). Everything is saved automatically.

## 4. Battery and performance
* One animation loop for all characters, about 30 frames per second, only while something moves.
  While every character is resting it slows to about 10 frames per second.
* Animation stops completely while the screen is off and while paused or hidden.
* Sprites are loaded once and reused; no per-frame allocations in the drawing code.
* No background work other than the foreground service that draws the characters.

## 5. Project layout
```
app/src/main/
  AndroidManifest.xml
  java/com/floatingfriends/
    ui/           MainActivity, SettingsActivity, UiKit (screens are built in code)
    animation/    SpriteLoader (sprite sheets or frame files, safe fallback artwork)
    overlay/      OverlayController (animation loop), FriendActor (movement + touch),
                  CharacterView (Canvas drawing), ControlPanel, OptionsPopup
    service/      FloatingService (foreground service), BootReceiver, ServiceState
    characters/   CharacterType, FlyBehavior
    settings/     AppSettings (SharedPreferences)
    permissions/  PermissionHelper
    utils/        Notifications, MathUtils
  assets/characters/<butterfly|bird|bee|ladybug>/sheet.png + meta.properties
  res/            theme, colors, launcher icon, notification icon
.github/workflows/android.yml   builds the debug APK
```
**Replacing artwork:** put your own transparent `sheet.png` (frames side by side, equal width) or
`frame_0.png`, `frame_1.png`, ... into a character's asset folder and edit `meta.properties`
(`frames`, `fps`, `rest_frame`). Butterfly and ladybug art must face **up**; bird and bee art must face **right**.

## 6. What has and has not been verified  (please read)
* **Checked:** every Kotlin file was compiled with the real Kotlin 1.9.24 compiler against the Android platform
  jar (API 33), with the AndroidX/Material libraries and the generated `R` class replaced by small stand-ins.
  Result: no errors. All XML files were checked to be well-formed, and every resource referenced from code and
  manifest exists.
* **NOT verified:** the actual Gradle / Android Gradle Plugin build (resource merging, manifest merging, dexing),
  and running the app on a real phone. That could not be done in the environment this was written in.
  The first GitHub Actions run is the real test. If it fails, send me the error and I will fix it.
* The project targets Android 11 as the minimum (minSdk 30) and builds against Android 14 (targetSdk 34),
  so it also runs on Android 12, 13, 14 and newer.
* No `gradlew` wrapper is included; the GitHub workflow installs Gradle 8.9 itself.

Licensed under the MIT License (see LICENSE).
