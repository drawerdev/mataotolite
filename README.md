# Mataoto Lite

Apps for old Android phones.

Mataoto Lite is a lightweight music player that can also be used as your home
screen. It is the light edition of Mataoto, written in plain Java with the
standard Android View toolkit and no libraries, so it runs on very old devices.

- No ads, no tracking. The app does not use the network.
- Plays music stored on the device.
- Optional home-screen (launcher) mode.
- English and Japanese.

## Supported range

| | |
|---|---|
| minSdk | 7 (Android 2.1) |
| targetSdk | 23 (Android 6.0) |

## Tested on

| Device | Android | Date |
|---|---|---|
| VFD 200 | 5.1 | 2026-11 |

## Build

Requirements: JDK 21 and the Android SDK (set `sdk.dir` in `local.properties`
or the `ANDROID_HOME` environment variable).

```sh
./gradlew assembleDebug
```

On Windows you can also run `build.cmd`, or `install.cmd` to build and install
with adb. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
The bundled Open Sans font is under the SIL Open Font License 1.1.

---

# Mataoto Lite（日本語）

古い Android のためのアプリを作っています。

Mataoto Lite は、ホーム画面としても使える軽い音楽プレイヤーです。Mataoto の軽量版で、
Java と Android 標準の View だけで作り、ライブラリを使っていないので、とても古い端末でも動きます。

- 広告・追跡なし。通信しません。
- 端末に入っている音楽を再生します。
- ホーム画面（ランチャー）としても使えます。
- 英語と日本語。

## 対応範囲

| | |
|---|---|
| minSdk | 7（Android 2.1） |
| targetSdk | 23（Android 6.0） |

## 動作確認済み

| 機種 | Android | 日付 |
|---|---|---|
| VFD 200 | 5.1 | 2026-11 |

## ビルド

必要なもの: JDK 21 と Android SDK（`local.properties` の `sdk.dir` か、環境変数 `ANDROID_HOME` で場所を指定）。

```sh
./gradlew assembleDebug
```

Windows では `build.cmd`（ビルド）や `install.cmd`（ビルドして adb で入れる）も使えます。
APK は `app/build/outputs/apk/debug/app-debug.apk` にできます。

## ライセンス

GPL-3.0-or-later。[LICENSE](LICENSE) と [NOTICE](NOTICE) を見てください。
同梱のフォント Open Sans は SIL Open Font License 1.1 です。
