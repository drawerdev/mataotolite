# Mataoto Lite

Apps for old Android phones.

Mataoto Lite is a lightweight music player that can also be used as your home
screen. It is the light edition of Mataoto, written in plain Java with the
standard Android View toolkit and no libraries, so it runs on very old devices.

- No ads, no tracking. The app does not use the network.
- Plays music stored on the device.
- Optional home-screen (launcher) mode.
- English and Japanese.

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="180" alt="Screenshot 1"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="180" alt="Screenshot 2"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="180" alt="Screenshot 3"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="180" alt="Screenshot 4">

Screenshots: Android 2.3.7 emulator, with demo songs made for the screenshots.

## Download

Get it from <https://drawerdev.github.io/> or this repository's Releases.
Each release lists the APK's SHA-256 and the signing certificate's SHA-256 fingerprint.
Copies from anywhere else may be fake.

On Android 2.x–4.x, download the APK on a PC or another phone, then copy it to the device.

## Designed for

| | |
|---|---|
| Installs on | Android 2.1 – 14 |
| minSdk | 7 (Android 2.1) |
| targetSdk | 23 (Android 6.0) — the rules the app follows, not an upper limit |

Android 15 and later refuse to install apps that target Android 6.0 or lower, so Mataoto Lite cannot be installed there.

## Permissions

The app has no `INTERNET` permission.

| Permission | Why |
|---|---|
| `android.permission.READ_EXTERNAL_STORAGE` | To find and play the music files on the device. On Android 6.0 and later it is asked for when the library is first loaded. |
| `android.permission.WRITE_EXTERNAL_STORAGE` (Android 5.1 and older only) | Declared, but the app does not write any files. |
| `android.permission.WAKE_LOCK` | To keep the CPU running while music plays with the screen off. |
| `android.permission.MODIFY_AUDIO_SETTINGS` | For the equalizer (Android 2.3 and later). |
| `android.permission.ACCESS_NOTIFICATION_POLICY` | For "quiet mode" on Android 6.0 and later: muting the ringer and notification sounds needs Do Not Disturb access, which you grant in the system settings. |
| `android.permission.FOREGROUND_SERVICE` | To keep playback running in the background, with its notification. |

## Tested by the author

| Device | Android | How | What was checked | Date |
|---|---|---|---|---|
| Sony Xperia acro HD (SO-03D) | 4.0.4 | real phone | Everything | 2026-11 |
| Vodafone VFD 200 | 5.1 | real phone | Everything | 2026-11 |
| Sony Xperia Z5 Compact (SO-02H) | 7.0 | real phone | Everything | 2026-12 |
| Sony Xperia X Compact (SO-02J) | 8.0 | real phone | Everything | 2026-12 |
| Oilsky M308 | 9 | real phone | Everything | 2026-12 |
| Sony Xperia XZ2 Premium (SOV38) | 10 | real phone | Everything | 2026-12 |
| Sony Xperia X Performance (F8132) | 13 (LineageOS) | real phone | Everything | 2026-12 |
| Emulator | 2.3.7 | emulator | Everything except the sound | 2026-11 |
| Emulator | 4.4.2 | emulator | Everything except the sound | 2026-12 |

Not checked on a real phone yet: anything on Android 2.x, including headphone buttons and how the app waits for the SD card after a restart. Android 3.x has not been checked at all.
Headphone, Bluetooth and lock-screen buttons are not supported yet.

Known limits:
- On Android 4.0.x, some `.m4a` files (the "fragmented MP4" kind, often made by download tools) show in the list but do not play. This is a limit of the old Android player.
- On Android 2.3, a few symbols (such as the charging mark) show as an empty box.

## Reports from users

| Device | Android | Result | Report | Date |
|---|---|---|---|---|
| — | — | — | — | — |

Does it work on your phone? Tell us with the "Device report" issue form, or the form at <https://drawerdev.github.io/>.

## Build

Requirements: JDK 21 and the Android SDK (set `sdk.dir` in `local.properties`
or the `ANDROID_HOME` environment variable).

```sh
./gradlew assembleDebug
./gradlew lint
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
`lint` stops when an API newer than minSdk is used without a version check.
On Windows you can also run `build.cmd`, or `install.cmd` to build and install with adb.

Release signing reads `MATAOTOLITE_KEYSTORE`, `MATAOTOLITE_KEYSTORE_PASSWORD`,
`MATAOTOLITE_KEY_ALIAS` and `MATAOTOLITE_KEY_PASSWORD` from `~/.gradle/gradle.properties`
or the environment. Without them, `./gradlew assembleRelease` still succeeds and leaves the
release APK unsigned; it never falls back to the debug key.

## Report a problem

Tap "copy error report" in Settings → about, then open an issue at
<https://github.com/drawerdev/mataotolite/issues> and paste it.
The report contains only the app version, the Android version and the device model.
No GitHub account? Use the form at <https://drawerdev.github.io/r/>.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
The bundled Open Sans font is under the SIL Open Font License 1.1.

AI is used in development.

## Other apps by drawerdev

- Mataoto — a music player and home screen (Android 5.0 and later)
- Kurakagi — offline two-step verification codes (Android 2.1 and later)
- HauntChat — an AI chat that works on old phones (Android 2.3 and later)

See <https://drawerdev.github.io/> for the full list.

## Support

If you like the app, you can support drawerdev on OFUSE or GitHub Sponsors. The links are on <https://drawerdev.github.io/>.

---

# Mataoto Lite（日本語）

古い Android のためのアプリを作っています。

Mataoto Lite は、ホーム画面としても使える軽い音楽プレイヤーです。Mataoto の軽量版で、
Java と Android 標準の View だけで作り、ライブラリを使っていないので、とても古い端末でも動きます。

- 広告・追跡なし。通信しません。
- 端末に入っている音楽を再生します。
- ホーム画面（ランチャー）としても使えます。
- 英語と日本語。

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="180" alt="Screenshot 1"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="180" alt="Screenshot 2"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="180" alt="Screenshot 3"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="180" alt="Screenshot 4">

画面: Android 2.3.7 のエミュレーター。曲は写し用のデモの曲です。

## 入手

<https://drawerdev.github.io/> か、このリポジトリの Releases から入れてください。
各リリースに、APK の SHA-256 と、署名の証明書の指紋（SHA-256）を載せています。
ほかの場所から入れたものは、偽物の可能性があります。

Android 2.x〜4.x では、PC や別のスマホで APK を保存してから、端末へ送ってください。

## 設計の対象

| | |
|---|---|
| 入れられる版 | Android 2.1〜14 |
| minSdk | 7（Android 2.1） |
| targetSdk | 23（Android 6.0）。合わせている決まりの版で、上限ではありません |

Android 15 以降は、Android 6.0 以下向けのアプリを入れさせない決まりがあるため、Mataoto Lite は入りません。

## 権限

`INTERNET` の権限はありません。

| 権限 | 使う理由 |
|---|---|
| `android.permission.READ_EXTERNAL_STORAGE` | 端末の中の音楽ファイルを探して再生するため。Android 6.0 以上では、最初にライブラリを読むときに確認します。 |
| `android.permission.WRITE_EXTERNAL_STORAGE`（Android 5.1 以下だけ） | 宣言していますが、ファイルは書き込みません。 |
| `android.permission.WAKE_LOCK` | 画面を消して再生している間、CPU を止めないため。 |
| `android.permission.MODIFY_AUDIO_SETTINGS` | イコライザー（Android 2.3 以上）のため。 |
| `android.permission.ACCESS_NOTIFICATION_POLICY` | Android 6.0 以上の「quiet mode」で、着信音と通知音を消すため。「マナーモード（通知の鳴動制限）へのアクセス」の許可が要り、システムの設定で許可します。 |
| `android.permission.FOREGROUND_SERVICE` | 通知を出して、裏で再生を続けるため。 |

## 作者が確かめた範囲

| 機種 | Android | 確かめ方 | 何を確かめたか | 日付 |
|---|---|---|---|---|
| Sony Xperia acro HD（SO-03D） | 4.0.4 | 実機 | 一通り | 2026-11 |
| Vodafone VFD 200 | 5.1 | 実機 | 一通り | 2026-11 |
| Sony Xperia Z5 Compact（SO-02H） | 7.0 | 実機 | 一通り | 2026-12 |
| Sony Xperia X Compact（SO-02J） | 8.0 | 実機 | 一通り | 2026-12 |
| Oilsky M308 | 9 | 実機 | 一通り | 2026-12 |
| Sony Xperia XZ2 Premium（SOV38） | 10 | 実機 | 一通り | 2026-12 |
| Sony Xperia X Performance（F8132） | 13（LineageOS） | 実機 | 一通り | 2026-12 |
| エミュレーター | 2.3.7 | エミュレーター | 音以外 | 2026-11 |
| エミュレーター | 4.4.2 | エミュレーター | 音以外 | 2026-12 |

実機ではまだ確かめていないもの: Android 2.x のすべて（イヤホンのボタン、再起動したあと SD カードを待つ間合いを含む）。Android 3.x は、まったく確かめていません。
イヤホン・Bluetooth・ロック画面のボタンには、まだ対応していません。

分かっている制限:
- Android 4.0.x では、一部の `.m4a`（ダウンロードの道具が作る「fragmented MP4」の形）が、一覧には出ますが再生できません。古い Android の再生の仕組みの制限です。
- Android 2.3 では、いくつかの記号（充電の印など）が空の四角になります。

## 利用者の報告

| 機種 | Android | 結果 | 報告 | 日付 |
|---|---|---|---|---|
| — | — | — | — | — |

お使いの端末で動きましたか？ Issue の「動作の報告」か、<https://drawerdev.github.io/> のフォームで知らせてください。

## ビルド

必要なもの: JDK 21 と Android SDK（`local.properties` の `sdk.dir` か、環境変数 `ANDROID_HOME` で場所を指定）。

```sh
./gradlew assembleDebug
./gradlew lint
```

APK は `app/build/outputs/apk/debug/app-debug.apk` にできます。
`lint` は、minSdk より新しい API を版の確かめなしに使うと止まります。
Windows では `build.cmd`（ビルド）や `install.cmd`（ビルドして adb で入れる）も使えます。

release の署名は、`~/.gradle/gradle.properties` か環境変数の `MATAOTOLITE_KEYSTORE`・
`MATAOTOLITE_KEYSTORE_PASSWORD`・`MATAOTOLITE_KEY_ALIAS`・`MATAOTOLITE_KEY_PASSWORD` を読みます。
無ければ `./gradlew assembleRelease` は署名なしの APK を作ります（debug の鍵では署名しません）。

## 問題の報告

設定 →「情報」の「エラー報告をコピー」を押してから、
<https://github.com/drawerdev/mataotolite/issues> に新しい issue を作って貼り付けてください。
報告に入るのは、アプリの版・Android の版・機種名だけです。
GitHub のアカウントが無い方は、<https://drawerdev.github.io/r/> のフォームから送れます。

## ライセンス

GPL-3.0-or-later。[LICENSE](LICENSE) と [NOTICE](NOTICE) を見てください。
同梱のフォント Open Sans は SIL Open Font License 1.1 です。

開発に AI を使っています。

## drawerdev のほかのアプリ

- Mataoto — 音楽プレイヤー兼ホーム（Android 5.0 以上）
- Kurakagi — オフラインの 2 段階認証（Android 2.1 以上）
- HauntChat — 古い端末でも使える AI チャット（Android 2.3 以上）

一覧は <https://drawerdev.github.io/> にあります。

## 応援

気に入ったら、OFUSE や GitHub Sponsors で drawerdev を応援できます。案内は <https://drawerdev.github.io/> にあります。
