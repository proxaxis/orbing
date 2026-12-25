# app_android

Orbit Calendar のネイティブ Android アプリ (Kotlin リライト版). `client/app` の Quasar + Capacitor 構成からの移行先.

## 構成

- Kotlin + 従来型 XML レイアウト + ViewBinding (Jetpack Compose ではない. UI は `res/layout` の XML, ロジックは Kotlin)
- `applicationId` は `com.veruxen.orbing.app` — Capacitor 版と同じ. Play では同じアプリの後後継として扱われる
- versionCode は Play 公開版より常に大きくする (Capacitor 版は 6. 現在 7 から開始)
- minSdk 24 / targetSdk 36 / AGP 8.13.0 / Kotlin 2.0.21 / Gradle 8.14.3 (wrapper 同梱)

## コマンド

```bash
./gradlew :app:assembleDebug     # デバッグ APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease   # リリース APK (署名設定があれば署名済み)
./gradlew :app:bundleRelease     # AAB → app/build/outputs/bundle/release/app-release.aab
./gradlew installDebug           # 接続中デバイスへインストール
```

## 署名

- release ビルドは `app/keystore.properties` があればそれを使い, なければ `../client/app/src-capacitor/android/keystore.properties` を参照する
- 鍵は既存のアップロード鍵 (`orbing-upload` / `/home/ubuntu/.secrets/orbing-upload.jks`) を共有. 同じ applicationId なので同じ鍵が必須

## 移行時の注意

- `client/app/src-capacitor/android` には既に Kotlin/Java 資産がある (`AlarmChannels.java`, `widget/` の AppWidgetProvider 群). 移植元として参照すること
- BFF 通信仕様は `client/app/src/services/bff-request.js` と `server/` が正本. 認証は cookie セッション方式
- UI 仕様は Penpot ファイル "App" の "モバイル UI" ページ (39 画面) と `docs/` のスクリーンショットを参照
- `extendedProperties.shared.orbit*` のキー名 (orbitTags, orbitTentativeGroup など) は既存データ互換のため変えないこと
- アプリ内表記・コメントは日本語. リポジトリのマークダウン記述ルール (親 AGENTS.md) に従う
