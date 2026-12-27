# Peek

> Watch TikToks and Instagram Reels without the apps. Privacy-first, distraction-free.

## What's This?

Peek lets you view social media content your friends share without installing the actual apps. No tracking, no algorithmic rabbit holes, no infinite scrolling—just the content you want to see.

Perfect for:
- 🔒 Privacy-conscious users who don't want social media apps
- 🧘 Social detox while staying connected
- 🪶 Keeping your phone lightweight and focused

## Features

**Content Support**
- TikTok videos & photo slideshows with music
- Instagram Reels, posts, IGTV, and carousels

**Experience**
- Material You 3 design with dynamic colors
- Native video playback (ExoPlayer)
- Picture-in-Picture mode (WIP)
- Download support (WIP)
- Intelligent fallback system

**Privacy**
- Zero tracking or analytics
- No accounts or login
- Open source and auditable
- Minimal permissions

## Tech Stack

Built with modern Android best practices:
- **Architecture**: MVVM + Clean Architecture
- **UI**: Jetpack Compose + Material 3
- **Language**: Kotlin + Coroutines
- **Principles**: SOLID, DRY, KISS

Key libraries: Media3, OkHttp, Coil

## Requirements

- Android 12+ (API 31)
- Internet connection
- That's it

## Setup

Peek opens from a link, not an app-drawer icon. After installing it:

1. In a browser or another app, tap **Share** on a supported public link.
2. Select **Peek** in Android’s share sheet. Share the link as plain text, not as an image or video attachment.
3. Peek opens its viewer. If tapping a link normally opens your browser instead, use **Share → Peek**; you do not have to change your default browser.

Peek does not need a social-media account, but opening content still makes network requests. “No analytics” does not mean the content providers cannot see your IP address.

## Supported URLs

```
TikTok:
  - tiktok.com/@user/video/123
  - vm.tiktok.com/xxx (short links)

Instagram:
  - instagram.com/reel/xxx
  - instagram.com/p/xxx (posts)
  - instagram.com/tv/xxx
```

## Building

Use JDK 17 and install Android SDK Platform 36. Set `ANDROID_HOME` to your SDK directory or set `sdk.dir` in a local `local.properties`. Run the checked-in Gradle wrapper from the repo root; Android Studio is optional.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. To install it and run the device tests, connect an Android 12+ (API 31+) device or start an emulator:

```bash
./gradlew :app:installDebug
./gradlew :app:connectedDebugAndroidTest
```

The device tests cover Android share-intent handling, not live playback or picture-in-picture behavior.

### Checking a direct APK update

Before attaching a new APK to a GitHub release, keep the old release asset and
check the signed candidate against it. On Linux/macOS, with Python 3 and the Android
SDK build tools installed, run:

```bash
python3 tools/check_release.py previous-Peek.apk candidate-Peek.apk --build-tools "$ANDROID_HOME/build-tools/35.0.0"
```

The check is read-only. It requires valid signatures, the same signer set,
the Peek package name, a higher version code and a non-debuggable candidate.
It also rejects the standard Android Debug certificate subject. A certificate
name cannot establish who controls the signing key.
A deliberate key rotation needs separate Android-version/lineage checks.
A pass still needs an install-over-previous smoke test on a disposable device.
Never upload a signing key or its password to the repository.


## Architecture

Clean, maintainable code organized by feature:

```
├── data/         Network & HTTP
├── domain/       Business logic contracts
├── extraction/   Platform extractors (TikTok, Instagram)
├── ui/           Compose UI + ViewModels
└── utils/        Constants, helpers, permissions
```

**Design patterns**: Facade, Strategy, Factory, Singleton, Observer  
**Code quality**: Comprehensive KDoc, zero magic numbers, type-safe errors

## Contributing

PRs welcome! Please:
- Follow SOLID principles
- Add documentation
- Write tests
- Keep it simple

## Known Limitations

- Can't access private or age-restricted content
- Some content requires authentication
- API rate limits may apply
- Regional restrictions may block content

## License

Apache 2.0

## Disclaimer

Independent project, not affiliated with TikTok, Instagram, Meta, or ByteDance.  
For educational and personal use. Respect platform ToS and applicable laws.

---

**Built with ❤️ and Kotlin**

*Clean • Maintainable • Privacy-First*
