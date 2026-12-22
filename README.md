<p align="center">
  <img src="art/spark-launcher-icon.svg" alt="The Spark Launcher icon: a white rounded tile cut into an S by two slits, each ending in a round hole, on an orange gradient" width="128" height="128">
</p>

<h1 align="center">Spark Launcher</h1>

<p align="center"><strong>A free, fast, privacy-oriented launcher for Android 12+.</strong></p>

Spark Launcher is my take on the perfect Android launcher: fast and clean in the spirit of the Pixel launcher, with the customization users want, and no internet access, ads, or AI features at all. It is free and open source for life under the GPLv3 or later.

## Privacy promise

- **No internet permission.** Spark cannot send anything off your device. A unit test fails the build if the internet permission, or any of a few other tracking related permissions, ever appear in the merged manifest.
- No ads, analytics, tracking, crash reporters, Google Play Services, paywalls, or AI features.
- Release builds write nothing to the system log. The build strips every logging call, so nothing about your apps can show up in logcat.
- Optional access (contacts in search, notification access for dots, and the gesture accessibility service) is only requested when you enable the feature that needs it, either in settings or from its page in the introduction. Each page says what Spark can see before it asks, and every one can be skipped.
- Notification dots only check which apps have notifications and, with counts on, how many. Spark never reads or keeps what they say. The accessibility service is configured so it cannot read the screen.
- Searching the web is a hand off: tapping the row, or pressing enter when nothing on the phone matched, passes what you typed to your own search app or browser. Spark sends nothing itself, and the row can be switched off.
- The only other permissions are three normal ones granted at install. One lets a gesture open the notification shade, one hands uninstalls to the system's own confirmation screen, and one lets Spark, while it is your home app, show private space so you can lock and unlock it.

## Features

### Introduction

- A short introduction, shown once on a new install or after updating from a version without it: choose a home layout, then practice swiping up, swiping down, opening an app's menu, making a folder, and opening the home menu on a small practice phone
- Optional pages for notification dots (with or without counts), contacts in search, and the accessibility service
- Every page can be skipped, and the whole introduction can be replayed from About in Spark Settings

### Home screen

- Multiple home pages holding apps, shortcuts, folders, and widgets, with a dock of up to seven icons
- A slide-up app drawer **or** an all-apps-on-home layout, switchable at any time. Each layout is kept separately, so switching back restores the other one
- Custom home grids from 3 to 8 columns and 3 to 9 rows, drawer grids from 3 to 7 columns, icon sizes from 70 to 130 percent, and labels that can be hidden or wrapped onto two lines
- Optional half cell (subgrid) positioning, so icons and widgets can sit between grid cells
- Foldables and tablets: phone sized screens (including a closed foldable) and large screens (an open foldable or a tablet) each keep their own grid and their own layout, so folding or unfolding never moves anything. The first time you use a large screen, its layout starts as a copy of your phone layout. Large screens default to a 6 by 5 grid, can rotate, keep cells in proportion in landscape, center the dock under the grid, and open the drawer and widget picker as narrower centered sheets
- Folders with multiple pages, inline renaming, and drag and drop in and out
- Long press menus with app shortcuts, swipe actions, rename, change icon, app info, uninstall, and remove, plus a menu on empty space for widgets, wallpaper, locking the home screen, and Spark Settings
- Lock the home screen from the menu on empty space, so nothing on home or in the dock can be moved, added, removed, or resized until you unlock it. Apps, shortcuts, renaming, icons, and swipe actions keep working while it is locked
- Per icon swipe actions: give any app icon its own swipe up and swipe down, each opening an app, one of an app's shortcuts, or a pinned shortcut such as a website. Icons without a swipe action keep the normal home swipes, so your gestures are never blocked
- Folder swipe actions: a folder can have its own swipe up and swipe down too, set from its long press menu and picked the same way as an app icon's
- Notification dots that follow each app's own notification settings, with an option to show how many notifications each app has in a larger, easy to read badge, capped at 99+, and a folder's total on the folder
- Apps can pin their shortcuts and widgets to your home screen, and you confirm each one first. A pinned shortcut can also be kept off the home screen and used only as a swipe action
- A pinned shortcuts page in settings lists every shortcut apps have pinned to Spark, shows where each one is used, and lets you remove one so the app that made it can delete it
- A starter dock built from your default phone, browser, and camera apps
- Work profile apps appear alongside your other apps with the system's profile badge, and they keep their spots on home while the profile is paused. Paused work apps are greyed out, and tapping one offers to unpause

### Widgets

- A searchable widget picker with previews, including widgets from apps that have no launcher icon
- Free resizing on the grid, plus reconfiguring widgets that support it
- Per widget options: padding, corner rounding, opacity, overlap, and ignoring a widget's own size limits

### App drawer and search

- A drawer that blurs the home screen and wallpaper behind it, when the system allows blur
- Personal, work, and private space tabs. The work tab has a switch to pause and unpause work apps, and the private tab locks and unlocks private space, opens its settings, and installs apps into it. Private space apps stay in their tab: they never go on home, in folders, in swipe actions, or in pickers, and nothing private shows while the space is locked. If you hide private space while it is locked, search for it by name to unlock it
- Hide apps from the drawer and from search; the hidden apps page in settings is the only way to see or restore them, and it opens with your fingerprint, face, or screen lock
- Search across apps, app shortcuts such as "New message", system settings screens such as Wi-Fi or Battery, and contacts
- A built-in calculator in search, with tap to copy
- A fast scroller along the drawer's edge: drag it to jump to a letter, with a bubble showing where you are
- A search the web row that hands your query to your own search app
- Every search source runs on your phone. App shortcuts, system settings, and contacts can each be switched off, and contacts are off until you turn them on

### Colors and icons

- Material You theming from your wallpaper or a custom accent color
- Light, dark, or system theme, with five palette styles: Tonal spot, Vibrant, Expressive, Fidelity, and Monochrome
- Icon shapes: circle, squircle, rounded with a corner radius slider, square, and teardrop
- Themed (monochrome) icons, with an option to generate themed icons for apps that do not ship one. Spark takes the logo from the app's own icon layers when it can, lifts it from the full icon otherwise, and recolors glowing or detailed artwork as a whole picture
- Nova and ADW icon pack support, with per app icon picking from any installed pack
- Renaming for any app or folder

### Gestures

- Six configurable gestures: swipe up, swipe down, two finger swipe up, two finger swipe down, double tap on empty space, and the home button while already on the first page
- Each gesture can open the app drawer, open search, open notifications, open quick settings, lock the screen, show recent apps, open any app you choose, open Spark Settings, or do nothing
- Locking the screen and showing recent apps work through an accessibility service that you turn on yourself

### Accessibility

- Home screen items can be moved, and widgets resized, with screen reader actions instead of drag gestures
- Pages announce their position, such as "Page 1 of 3"

## App animations

- **Opening an app** uses the system's default animation. Android ignores custom launch animations from third party launchers, so Spark does not fake one. On Android 13 and newer, Spark asks for the app's icon on its splash screen.
- **Swiping home** shrinks the app back into its icon and crossfades into it, using the gesture handshake Pixel phones offer to third party launchers. The icon's label and notification badge stay in place throughout. This only works for icons on the visible home page or dock. Other apps use the system's default close animation.

## Building

Requirements: JDK 21 and the Android SDK (platform 37). Spark runs on Android 12 (API 31) and newer.

Spark is tested on a Pixel 10 running Android 17 and in Android 12 and 12L emulators. I do not have a physical Android 12 device, so please report any problems you find there.

```
./gradlew assembleDebug
./gradlew testDebugUnitTest lint
./gradlew assembleRelease
```

The debug build installs as `dev.gearturner.sparklauncher.debug`, so it sits beside a release install. Release builds are minified and stay unsigned unless you set the `SPARK_KEYSTORE_FILE`, `SPARK_STORE_PASSWORD`, and `SPARK_KEY_ALIAS` environment variables.

If your default JDK is newer than 21, point Gradle at JDK 21 with `org.gradle.java.home` in your user-level `~/.gradle/gradle.properties`.

## Module layout

Spark is written in Kotlin with Jetpack Compose and Material 3, and uses Hilt, Room, and DataStore.

| Module | Purpose |
| --- | --- |
| `app` | Launcher activity, dependency graph, and manifest |
| `build-logic` | Gradle convention plugins shared by every module |
| `core:model` | Plain Kotlin domain types and grid logic |
| `core:data` | Room database, settings store, and repositories |
| `core:apps` | Installed apps, profiles, and shortcuts via `LauncherApps` |
| `core:icons` | Icon loading, shapes, themed icons, and icon packs |
| `core:design` | Material 3 color schemes, design tokens, and the settings components |
| `core:ui` | Shared Compose components |
| `feature:*` | Workspace, drawer with search, widgets, and settings |

## Development

I built Spark Launcher with the assistance of Claude Code. If you do not want to use Spark because of this, I entirely understand. I thoroughly tested every feature by hand before adding it. The app itself contains no AI features and never connects to any AI service.

## License

Copyright (C) 2026 ThisIsHP64 and Spark Launcher contributors

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

The libraries Spark is built on are licensed under Apache 2.0 and MIT, and their licenses are listed in the app under Settings > About.
