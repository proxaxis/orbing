# app_android

Orbit Calendar のネイティブ Android アプリ (Kotlin リライト版). `client/app` の Quasar + Capacitor 構成からの移行先.

## 構成

- Kotlin + Jetpack Compose + Material 3. 単一 Activity (`MainActivity`) + Navigation 3 (`rememberNavBackStack`), 状態は `MainViewModel` の StateFlow
- `applicationId` は `com.veruxen.orbing.app` — Capacitor 版と同じ. Play では同じアプリの後継として扱われる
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

## 実機デバッグ (検証手順)

この環境の `localhost:5037` は SSH リバーストンネル経由でユーザーの Windows PC 上の adb server に繋がっている. その先の Android 端末 (ワイヤレスデバッグ接続) をローカルの adb から直接操作できる.

### 接続

- adb は `~/.local/bin/adb` (PATH が通っていなければ直接指定)
- 必ず `export ADB_SERVER_SOCKET=tcp:127.0.0.1:5037` を付けて実行 (IPv6 ::1 のローカル server に誤接続するのを防ぐ)
- 端末シリアルは `adb devices` の `192.168.137.*` 形式のものを `-s` で指定 (mDNS 名の重複エントリが出ることがある)

```bash
export ADB_SERVER_SOCKET=tcp:127.0.0.1:5037
ADB="~/.local/bin/adb -s adb-QV7109TU5J-rhUZVP._adb-tls-connect._tcp"   # シリアルは adb devices の最新出力から取る (ワイヤレスデバッグのポートは端末側で変わる. mDNS 名のエントリでも可)
```

### ビルドからインストールまで

```bash
./gradlew :app:assembleDebug
~/.local/bin/adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

- `INSTALL_FAILED_UPDATE_INCOMPATIBLE` が出たら署名が違う. `adb uninstall com.veruxen.orbing.app` してから install し直す
- `adb start-server` / `connect` / `pair` / `kill-server` は禁止. `adb devices` が空や "cannot connect" / "protocol fault" なら `pkill -f fork-server` して再試行, 駄目ならトンネル切断なのでユーザーに依頼する (PC 側は `adbtunnel.bat` を最小化ウィンドウで常駐起動, 切断時は自動再接続)

### 画面の確認 (スクリーンショットベースで検証する)

```bash
$ADB shell am force-stop com.veruxen.orbing.app
$ADB shell am start -n com.veruxen.orbing.app/.MainActivity
sleep 2
$ADB exec-out screencap -p > /tmp/s.png   # exec-out 必須 (バイナリ破壊を防ぐ)
# /tmp/s.png を画像として read して目視確認
```

### タップやスワイプ

```bash
$ADB shell input tap X Y                # タップ (画面は 1096x2560)
$ADB shell input swipe X1 Y1 X2 Y2 300  # スワイプ (最後はミリ秒)
$ADB shell "cmd uimode night yes"       # ダークモード強制 (戻す: no)
$ADB shell uiautomator dump /sdcard/ui.xml && $ADB pull /sdcard/ui.xml .  # view 階層 (bounds 確認用)
```

- セルのタップ座標はスクリーンショットの表示位置から計算する. 画像は縮小表示されるため実座標に換算すること
- ドラッグ中の見た目 (ちらつきなど) は, swipe 実行直後に複数枚 screencap を連打して中間フレームを取ると確認できる
- 端末のワイヤレスデバッグポートは端末側で変わることがある. シリアルは常に最新の `adb devices` から取ること

### 検証できない操作

- `input` 注入では「長押ししたままドラッグ」が再現できない (ホールドしながらの移動イベントを送れない). 日付範囲選択のようなホールド+ドラッグ系ジェスチャーは実機検証不可なので, ユーザーに指での確認を依頼すること
- アニメーションの中間描画は screencap 連打でおおよそ追えるが, 完全な動作品質はユーザー確認に委ねる

## 移行時の注意

- `client/app/src-capacitor/android` には既に Kotlin/Java 資産がある (`AlarmChannels.java`, `widget/` の AppWidgetProvider 群). 移植元として参照すること
- BFF 通信仕様は `client/app/src/services/bff-request.js` と `server/` が正本. 認証は cookie セッション方式
- UI 仕様は Penpot ファイル "App" の "モバイル UI" ページ (39 画面) と `docs/` のスクリーンショットを参照
- `extendedProperties.shared.orbit*` のキー名 (orbitTags, orbitTentativeGroup など) は既存データ互換のため変えないこと
- アプリ内表記・コメントは日本語. リポジトリのマークダウン記述ルール (親 AGENTS.md) に従う
