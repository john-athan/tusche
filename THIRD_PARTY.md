# Third-party material in Tusche

This app is GPL-3.0-or-later. Its own source was written for this project. This
file records the material that came from elsewhere and the obligations attached
to it.

## Dependencies shipped inside the APK

An Android APK bundles its libraries, so the published artifact contains this
code and carries its notices. All of it is Apache-2.0, which is compatible with
GPL-3.0 in this direction (Apache-2.0 code may be combined into a GPL-3.0 work,
not the reverse).

The six declared dependencies and everything they pull in, as resolved on the
release runtime classpath (92 coordinates, all Apache-2.0):

| Library | License | Copyright |
| --- | --- | --- |
| androidx.compose (ui, ui-graphics, foundation, animation) | Apache-2.0 | Copyright (c) The Android Open Source Project |
| androidx.activity:activity-compose | Apache-2.0 | Copyright (c) The Android Open Source Project |
| the AndroidX libraries those depend on (annotation, arch.core, autofill, collection, concurrent, core, customview, graphics, interpolator, lifecycle, navigationevent, profileinstaller, savedstate, startup, tracing, versionedparcelable, window) | Apache-2.0 | Copyright (c) The Android Open Source Project |
| Kotlin standard library, kotlinx.coroutines | Apache-2.0 | Copyright (c) JetBrains s.r.o. |
| org.jetbrains:annotations | Apache-2.0 | Copyright (c) JetBrains s.r.o. |
| com.google.guava:listenablefuture (the empty placeholder artifact) | Apache-2.0 | Copyright (c) The Guava Authors |
| org.jspecify:jspecify | Apache-2.0 | Copyright (c) The JSpecify Authors |

Apache-2.0 requires the license text and any NOTICE content to travel with the
binary. The Android toolchain does not do this on its own, so the app carries
`app/src/main/res/raw/licenses.txt` and shows it behind Settings, Licences. It
reads with no network, which is also what F-Droid expects.

## Typeface

Alegreya (`app/src/main/res/font/alegreya.ttf`), Copyright 2011 The Alegreya
Project Authors (https://github.com/huertatipografica/Alegreya), under the SIL
Open Font License 1.1. The license text is `app/src/main/res/raw/ofl_alegreya.txt`
and is shown in the app together with the Apache notices. The OFL permits
bundling the font in a GPL-3.0 app as long as the font is not sold on its own.

## Icons and metadata

`app/src/main/res/`, `assets/` and `fastlane/metadata/` contain the launcher
icon, social card, screenshots and store text produced for this project.
