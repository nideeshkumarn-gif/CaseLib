# CaseLib — Nuclear Medicine Case Library (Android)

Version 1.18 · Kotlin + Jetpack Compose · Android 8.0 (API 26) and above

## What's in this version
- **Library home**: search, folder tiles with counts (Follow-up, Special, Tumour board, Publication, Others), timeline filter (All / This month / This year / custom date range), cases grouped by month.
- **Patients / cases**: patient name, diagnosis, several folders per case, study/tracer (quick picks), age/sex, case date, labels, description.
- **Many images per patient**: image grid on the case page; every image has its own ✎ annotate button, and **Annotate all** steps through them with Previous / Next. Annotated images are marked with a dot.
- **Tumour board PPT**: on the home screen tap **Select for PPT** (or long-press a patient), tap patients in the order you want, then **Make PPT**. Enter your hospital name once (it is remembered and shown on the first slide as "Nuclear Medicine · Hospital"), choose whether to show names and notes, then tap **Create**. The next screen offers **Share** (WhatsApp, email …), **Open** and **Save to phone**. The file name is simple and editable (e.g. "Tumour Board 2 Dec 2026.pptx"). The deck has a title slide listing all patients, a summary slide per patient (notes and study timeline), then the images with annotations — one per slide, or two side by side for comparison (baseline beside the next study). Empty sections (no notes) are left out.
- **Follow-up timeline**: add studies (Baseline, Interim, Restaging…) with date and note (e.g. SUVmax); swipe through images; tap a study to jump to it.
- **Camera with Monitor mode**: ≈6500 K white balance (matches medical displays), −0.7 EV exposure, AE lock, EV slider, grid, tap-to-focus, several shots in a row.
- **Gallery import**: pick several images at once.
- **Annotate**: draw, arrow, circle, text, and **Hide** (black box to cover patient names/IDs). **Move** (tap a mark to select it, drag to move, drag a ● handle to resize — arrow ends, box/circle/drawing corners, text size — or Delete it) and **Crop** (drag the frame corners; Reset any time). Annotations and crop are saved as editable layers on top of the untouched original, so Undo, Redo and Clear all work every time you reopen an image. "Restore original image" (⋮ menu) removes all edits.
- **Full-screen viewer**: pinch to zoom, double-tap to reset.
- **Share**: sends all images of a case and a text summary to WhatsApp, Gmail, etc.
- **Backup & restore**: one .zip file saved through the system picker; choose **Google Drive** there. Restore merges and skips duplicates.

## Build and install (Android Studio)
1. Unzip this folder.
2. Android Studio → **File › Open** → select the `CaseLib` folder. Let Gradle sync finish (first time takes a few minutes and needs internet).
3. Phone: Settings › About phone → tap **Build number** 7 times → Developer options → turn on **USB debugging**. Connect by USB.
4. Press the green **Run ▶** button. The app installs and opens.
5. To get an APK file instead: **Build › Build App Bundle(s)/APK(s) › Build APK(s)** → `app/build/outputs/apk/debug/app-debug.apk`. Copy it to the phone and open it to install.

If Android Studio offers to upgrade the Android Gradle Plugin, it is safe to accept.

## Changing the app name
Edit `app/src/main/res/values/strings.xml` → `app_name`.

## Project layout
- `export/` — PowerPoint writer (Pptx.kt), slide layout (DeckBuilder.kt), tumour-board export and sharing.
- `data/` — Room database (cases, images), image storage, backup.
- `ui/` — screens: Home, EditCase, CaseDetail, Camera, Annotate, Backup.
- `LibraryViewModel.kt` — filtering, saving, deleting.

## Font
The app uses Inter (SIL Open Font License), bundled in `app/src/main/res/font`. Licence: `FONT-LICENSE-Inter.txt`.

## Motion
Smooth screen transitions, animated list items, a soft press effect on cases, animated folder tiles, selection badges and toolbar states.

## Themes
Tap the palette button at the top of the home screen: **Clinical** (white + deep teal), **Pearl** (cool white + indigo), **Sage** (light green), **Sky** (light blue), **Oxford** (warm ivory + Oxford blue) or **Midnight** (calm dark theme). The choice is remembered. Camera and annotation screens stay dark in every theme for viewing scans.

## App icon
Adaptive icon: two stacked case cards with a scan "hotspot" on a teal-to-navy gradient (`res/drawable/ic_launcher_*.xml`).

## Arrange, text and corrections (v1.16)
- **Arrange images:** on a case page tap **Arrange** next to "Images": move images up/down or delete them. The presentation uses exactly this order (also when 2 images share a slide).
- **Text labels:** several lines (press Enter), choose text colour and an optional **box colour** behind the text. Tap an existing label with the **Text** tool (or select it with **Move** and tap **Edit text**) to change it.
- **Adjust tool** (sliders icon): brightness, contrast, saturation, invert, grayscale and rotate. Everything is undoable and can be changed again later; the corrections are applied to the saved image used for sharing and the PPT.

## Easier to use (v1.18)
- **New case** button opens three big choices: **Take photos**, **Choose from gallery** or **Details first**. With photos, the case is created straight away and a short details form follows (patient name or diagnosis is enough).
- **Bottom bar** on the home screen: **Library**, **Make PPT**, **Backup**, **Theme** — everything one tap away.
- Annotation tools show their **names** under the icons.
- Small text throughout the app is larger and easier to read.
- If the app ever closes unexpectedly, the next start offers to **share a crash report**.
