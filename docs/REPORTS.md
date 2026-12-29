# 作業レポート

コミットごとに日付・コミット ID (短縮)・概要を末尾へ追記する.

```
YYYY-MM-DD | <commit> | 概要
```
2026-11-27 | 60a7009 | OAuth 検証向けに冗長な calendar.events スコープを MAIN_SCOPES から削除し docs を整合
2026-11-27 | 8ed4970 | アプリ名を Orbing に変更し client を app.orbing.veruxen.com, website を orbing.veruxen.com の Workers カスタムドメインへデプロイ
2026-11-27 | adb263a | logo/ に Penpot からの PNG/SVG 書き出しを追加, docs/TASK.md と環境ドキュメント, tools/emu.sh を追加
2026-11-27 | e91b3ad | logo/ 正本から client/website のアイコン・OGP・favicon を差し替えて両 Worker へ再デプロイ
2026-11-27 | 928d890 | BFF スタックを docker-compose.orbing.yml でコンテナ化 (orbit_server + orbit_redis + orbit_tunnel), Realm は named volume へ引き継ぎ, tunnel ingress を orbit_server:8787 に更新
2026-11-27 | ccb4410 | demo-video 03-event-crud でカレンダー一覧ロードを待って保存先を明示選択するよう修正 (calendarId 空による削除ボタン欠落タイムアウトの解消)
2026-11-27 | 1042e61 | demo-video 04/05 修正: otherContacts 用 readMask 分離 (userDefined 400 拒否), ensureEventAlbum 結果をローカル保存へ書き戻し (アルバム二重作成・offline-id PATCH 404 の解消), batchCreate 個別ステータス検査, 05 の詳細開き直しと実画像 PNG 化
- 2026-11-27 `2cac4d6` Android ネイティブ対応: OAuth を外部ブラウザで行いコールバックを me.proxaxis.orbit:// ディープリンクでアプリへ戻す構成に変更. BFF は client=capacitor の state 振り分け + X-Orbit-Session ヘッダー認証 + https://localhost の CORS 許可, client は native-session.js でセッション保持・ヘッダー注入・appUrlOpen 処理. Android アイコンを logo/ 正本から全密度生成 (背景 #FF3434)
- 2026-11-27 `06dd740` ネイティブ同期不具合修正: OAuth ディープリンク復帰時に目的画面へ移してリロード (未認証 bootstrap の残留解消), event-sync-worker へ postMessage 経由でセッション ID を注入 (Worker 内の X-Orbit-Session 欠落による書き込み 401 解消)
- 2026-11-30 `b9d8af8` bff-orbit.proxaxis.me 暫定対応: Host 別のクライアント base/redirect_uri 切替 (旧クライアントは orbit.proxaxis.me へ戻す), CORS に旧オリジン追加, orbit-bff トンネル ingress に旧ホスト追加
- 2026-12-01 `5c86b7d` Android applicationId / deep link スキームを `me.proxaxis.orbit` から `com.veruxen.orbing.app` に変更 (capacitor.config.js, build.gradle, Java パッケージ移動, intent-filter, strings.xml, BFF `NATIVE_APP_SCHEME`, native-session.js を統一). BFF 再デプロイ済み. debug APK 再ビルド済み.
- 2026-12-02 `db5282e` 起動時のカレンダー初回表示を高速化: `fetchToken` の BFF 往復と並行してキャッシュ済みカレンダーを読み込み (ファーストビューがトークン待ちにブロックされなくなった), トークン確定後に一覧最新化 + `notifyEventDataChanged` で予定再取得. `getStoredEvents` の同時呼び出し共有で起動時の IndexedDB 全件読み出し・Dayjs 変換を 1 回に集約. Web 版デプロイ済み (orbit-client `2830ce94`), debug APK 再ビルド済み.
- 2026-12-02 `1d9921c` ネイティブ通知の検証と修正: LocalNotifications モックによるテスト新設 (スケジュール登録/差分キャンセル/チャンネル作成/即時配信/タップ URL 正規化/reschedule E2E, 11 件). 即時通知タップ時の `//evt/detail` 二重スラッシュによる遷移失敗を修正 (`initNativeNotificationActions` で正規化). Web 版デプロイ済み (`2fc9b544`), debug APK 再ビルド済み. エミュレータは KVM 不可のため実機検証は未実施.

- 2026-12-05 `5ad359e` 通知詳細表示の0分前バグ修正と通知アイコンの設定 — 0分前が「0日前」と出る表示バグを修正し, LocalNotifications にマスコットシルエットの smallIcon + iconColor を設定

- 2026-12-05 `ad693d7` 複製時に元カレンダーが書き込み可能なら初期選択する — 複製フォームが常にデフォルトカレンダーを選んでいたのを, 書き込み可能なら元カレンダーを保持するよう修正

- 2026-12-05 `03e3db9` 通知アイコンを実ロゴ由来のカレンダーシルエットに差し替え — Capacitor デフォルトロボットを使っていたのを logo.png の白グリフから生成した PNG に全密度分変更, iconColor もアプリの accent #ff3434 に統一

- 2026-12-06 `4e7b424` 誕生日カレンダーを「特別な日」に改名 — 仮想エントリと Google 実エントリの summary をアプリ内で「特別な日」に正規化. eventTypes=birthday が記念日・カスタム日を含むため改名のみで特別な日も表示される

- 2026-12-06 `0b85083` 通知カテゴリから未使用の Default チャンネルを除外 — プラグインが起動時に作る "Default" チャンネルを独自チャンネル作成後に削除. TASK.md に特別な日カレンダー残タスク (Google 反映待ち確認・年齢表示) を追記

- 2026-12-06 `1cd8397` ストア掲載文を作成 — Play ストア向けの簡単な説明・詳しい説明を docs/STORE_LISTING.md に作成

- 2026-12-06 `b52b945` ストア掲載用のスクリーンショットとフィーチャーグラフィックを追加 — 実機撮影の月表示・詳細 2 枚 (2:1 トリミング) と 1024x500 バナーを docs/store/ に

- 2026-12-06 `c08a4ae` スクリーンショットを 9:16 (1080x1920) に再トリミング — Play Console 要件に合わせて 2:1 から規格内へ修正

- 2026-12-06 `6bfff1a` ストア用スクリーンショット (タブレット 900x1600 / デスクトップ 1920x1080) + 撮影ツール tools/store-shots.mjs を追加

- 2026-12-06 `d633566` タブレット/デスクトップのスクリーンショットを公開用アカウントで撮り直し

- 2026-12-06 `760ee67` デスクトップ用スクリーンショットを4枚構成に拡充 (月表示/詳細/作成/検索)

- 2026-12-06 `93095cc` リリース用 AAB の署名設定を追加 (keystore.properties 経由, 鍵は ~/.secrets 保管)

- 2026-12-06 `f782913` リリース名とリリースノート (1.0) を docs/RELEASE_NOTES.md に作成

- 2026-12-06 `4b8cbb1` GET /api/grants 新設 + 設定画面へ Google API 認可状況を反映 (認可済み/未認可・トークン整合)

- 2026-12-06 `ead8b2c` versionCode を 2 に更新して AAB を再ビルド (docs/store/orbing-release-1.0-vc2.aab)

- 2026-12-06 `f9b6c6c` リリースノートに versionCode 2 用のエントリを追加 (リリース名 "1.0 (2)")

- 2026-12-06 d33815d 「特別な日」の誕生日イベントを primary カレンダーから取得するよう修正 (新形式アカウントでは primary 上に生成されるため). 他カレンダーから誕生日イベントを除外してトグルに一元化, テスト 4 件追加 (233 パス)

- 2026-12-06 ee6ef8f 月取得に singleEvents=true を付与して繰り返しイベントを発生回ごとに展開 (未指定だとマスターが初回日付で返り当月に表示されない問題. 誕生日・記念日の非表示の根本原因). cancelled インスタンスの除外と getEventById の誕生日カレンダー取得先解決も修正

- 2026-12-06 eb75f04 versionCode 3 の AAB ビルド (docs/store/orbing-release-1.0-vc3.aab). singleEvents による繰り返しイベント展開と誕生日の primary 取得を含む

- 2026-12-06 1145ba3 リリースノートに versionCode 3 のエントリを追記

- 2026-12-09 63204a3 Microsoft Graph (Teams/Outlook) カレンダー連携を追加. BFF に microsoft グラント (OAuth v2 認可/交換/リフレッシュ, oauth.js でプロバイダ振り分け) と graph プロキシサービスを追加, client は Teams 仮想カレンダーを calendarView で読み取り専用表示. 設定に "Teams 連携" セクション, セットアップ手順は docs/MICROSOFT_INTEGRATION.md (BFF 86 テスト, client 243 テスト パス)

- 2026-12-09 ae86571 feat/teams-calendar を main へマージ (Microsoft Graph Teams カレンダー連携). 本番 BFF 再デプロイ + orbit-client Workers b9b6149b デプロイ済み, /auth/microsoft 動作確認済み

- 2026-12-10 4bcc7fc versionCode 4 の AAB ビルド (docs/store/orbing-release-1.0-vc4.aab). Microsoft Graph Teams カレンダー連携を含む main ブランチのリリース

- 2026-12-10 3e5fea6 リリースノートに versionCode 4 のエントリを追記 (Teams カレンダー連携を追加点として記載)

- 2026-12-10 93cd602 繰り返しイベントの "休日の扱い" (X-HANDY-HOLIDAY-ADJUSTMENT) を発生インスタンスへ適用. 保存だけで未実装だった NEXT/PREVIOUS_WEEKDAY のずらしを applyHolidayAdjustment で実装し, 月取得・検索・個別取得・通知へ反映. 月境をまたぐ発生回のため取得窓を 11 日前倒しし, 書き戻しで消えないよう元の発生日でガード (client 255 テスト パス)

- 2026-12-10 ed8eac8 Microsoft パブリッシャー認証用の microsoft-identity-association.json を公開. website/app/public/.well-known に配置して orbit-docs (orbing.veruxen.com) へデプロイ, /.well-known/microsoft-identity-association.json が 200 application/json で配信されることを確認

- 2026-12-12 5d98d14 iOS プラットフォーム追加 + GitHub Actions シミュレータビルドワークフロー. @capacitor/ios + cap add ios (SPM), URL スキーム com.veruxen.orbing.app 登録, アイコン・スプラッシュを Orbing ロゴ化. workflow ファイルは PAT の workflow 権限制約でローカルブランチ ios-workflow-backup に退避, 権限更新後に push 予定

- 2026-12-12 1aa006d 月ビューに向こう 1 週間の天気表示を追加. 設定の "天気" セクションで場所名を指定すると Open-Meteo (API キー不要) で座標解決し日別予報を日付セル右上へ表示. 更新は起動時と日付変更時, 予報と座標は IndexedDB キャッシュ. タスクチップはセル左下へ移動, アイコンは FontAwesome Free v7 SVG. 新規テスト 5 件含め全 260 件パス

- 2026-12-13 feae455 共有カレンダーの非公開イベント表示を改善 + 下部ペイン最小化中の × ボタン非表示. 非公開イベントは共有相手へ summary/subject が伏せられるため "Unknown Event" になっていたのを "非公開" と表示するよう変更, 詳細画面に "このイベントは非公開に設定されています" の説明を追加. SmHomeZone で最小化中はメニューバーの × ボタンを非表示に. 新規テスト 5 件含め全 265 件パス

- 2026-12-13 a639092 RRULE の round-trip 損失を修正. BYMONTHDAY=-1 が 1 に化けるバグと複数指定ドロップを修正, フォームで繰り返し未変更時は元の recurrence 配列をそのまま再送して BYDAY 序数・WKST・RDATE 等の消失を防止 (テンプレートも rawRecurrence 保持), frequency 空で休日調整プロパティを出力しないよう修正, 未使用の moveTo*Weekday を削除. 全 269 件パス

- 2026-12-13 79f4fae 繰り返しフォームで "第N曜日" "最終曜日" "毎月末日" を選択可能に. BYDAY 序数 (1SU 等) の parse/build 対応, 月次に "曜日の位置" セレクト追加, 序数混在は未変更再送で保持, Quick Add も "毎月第2火曜" "毎月末日" (BYMONTHDAY=-1) を変換可能に. 全 274 件パス

- 2026-12-13 ee5845d 天気の場所設定にサジェストと現在地取得を追加, 表示はアイコンのみに. 場所入力に地名サジェスト (最大 5 件) を表示し選択で座標 (weatherCoords, Drive 同期対象) を保存してジオコーディングをスキップ, "現在地" ボタンで端末の位置情報から設定可能. Android に ACCESS_COARSE/FINE_LOCATION, iOS に NSLocationWhenInUseUsageDescription を追加. 月ビューの気温表示を除去し予報取得も weather_code のみに. resolvedLocation の再ジオコーディング漏れも修正. 全 276 件パス

- 2026-12-13 7484fba 下部ペイン (DateEventsView) の日別予定タイトルに天気を表示. 選択中の日付が予報期間内ならアイコン + 天気テキスト + 最高/最低気温を表示. weather.js に WMO コード→日本語テキストの weatherText を追加, 気温取得を復元. 全 277 件パス

- 2026-12-13 0479546 下部ペインの天気表示を日付タイトルの下の行へ移動し "アイコン テキスト - 最高°/最低°" 形式に変更

- 2026-12-13 3dbfa28 共有イベントはイベントセルのアイコンを表示しない. Google 共有カレンダー (accessRole が owner 以外) と期間指定共有のコピーカレンダーのイベントはアイコンが相手側の設定のため非表示に. 誕生日・Teams 仮想カレンダーは対象外 (🎂 は維持). 全 279 件パス

- 2026-12-13 ea8a931 3dbfa28 (共有イベントのアイコン非表示) を取り消し. ユーザー確認で意図と異なったため元に戻した

- 2026-12-13 d1b3830 月ビューのイベントセルから参加者アイコン (IconUserGroup) を削除. 自分以外の参加者がいる予定の横に出ていた 👥 を非表示に

- 2026-12-13 02b0d3d イベント招待の通知を追加. attendees に self=true かつ needsAction のイベントを未回答の招待として同期後スキャンで検出し通知. 初回スキャンは既存分を既知化するのみ (一斉通知を防止). タップで詳細画面を開き承諾・辞退・未回答を選択可能. 全 285 件パス
## 2026-12-14 (666dc67) Android ホーム画面ウィジェット (今日の予定 / 月間カレンダー) を追加
## 2026-12-17 (e381ddd) アジェンダウィジェット強化と versionCode 5. 空日は次の予定表示・予定タップで詳細・日付タップでホーム・‹›で前後日. versionName 1.0 vc5 の AAB を作成
## 2026-12-22 (5ae0ee8) 2x2 アジェンダウィジェットを追加. Penpot 2x2 デザイン準拠のコンパクト版で, ヘッダ左右の透明タップゾーンで前後日移動 (RemoteViews はスワイプ不可のためタップ方式). プロバイダを小型レイアウト対応にリファクタ
## 2026-12-22 (9c79328) PR 用の Linux CI (ci.yml) を追加. client/app 変更時に lint:check と npm test を ubuntu で実行. macOS ビルドはコスト節約で含めず

## 2026-12-25 (9704d26) app_android: ネイティブ Kotlin 版の雛形と全画面 UI 試作を追加. XML レイアウト + ViewBinding 構成, FontAwesome OTF 組込の FAIconView, 月/縦/週ビューと全画面をモックデータで実装し実機検証済

## 2026-12-25 (0321380) 日付ペインをドラッグ拡縮・最小化対応. 上端ハンドルで高さ調整, ✕で日付のみ表示, FABはペインに追従

## 2026-12-25 (4c9f1f4) 日付セルタップでその日を選択し, 下部ペインにその日のイベント一覧を表示するように

## 2026-12-25 (c52bb7a) 日付範囲をドラッグ選択可能に. ペインタイトル中央化・件数縮小

## 2026-12-25 (1b6c1b8) ツールバーを "12月" 中央+年小表示に. セル長押しのメニューを廃止し長押し→ドラッグで範囲選択, メニューはペインタイトル長押しへ移動

## 2026-12-25 (dec1565) セル長押し=コンテキストメニューに復帰 (離した時点で判定, ドラッグ開始なら範囲選択優先). ツールバー年を下ぞろえ

## 2026-12-26 (f331589) コンテキストメニューを長押し位置に生成. 画面端はクランプ

## 2026-12-26 (c333c6e) 今日セルを緑表示, 選択時は日付を緑丸塗り+白字に
## 2026-12-26 (51a50c0) ナビのアコーディオン開閉 + ツールバー年を月下配置 + 画面ヘッダー ✕ 右上
## 2026-12-26 (071092d) 自然言語登録を下部ペイン化 (Activity撤去, FAB/メニュー起動, IME連動)
## 2026-12-26 (1033fe6) 自然言語登録を閉じると予定一覧 (選択日または今日) を表示
## 2026-12-26 (6f24bf3) 予定一覧ペインの日付タップで半分まで拡大 (トグル)
## 2026-12-26 (72ee364) セル長押し→ドラッグ→離すでコンテキストメニュー
## 2026-12-26 (2b6024d) 予定作成フォームを実アプリ EventForm.vue 構造で再実装
## 2026-12-27 (cf3e54c) 月グリッドの左右スワイプで月を前後移動 (任意月生成, 縦表示も対応)
## 2026-12-27 (b12665b) 日付範囲選択を長押し+ドラッグのみに限定 (即ドラッグは無効化)
## 2026-12-27 (483b4bf) 月ツールバーの月/年表示を左寄せ
## 2026-12-27 (1b7e219) 月ツールバーの年を上・月を下に入れ替え
## 2026-12-27 (2a7aea9) 月グリッドのイベントバータップで詳細を開かない (セル選択にフォールスルー)
## 2026-12-27 (9a0d6e4) ペイン展開時に月グリッドを上下スクロール可能に (ScrollView化+下端インセット連動)
## 2026-12-27 (eadfd6e) 月グリッドの行を固定高105dp以上に制限 (潰さずスクロール)
## 2026-12-27 (90816b7) 予定一覧の時間列に継続線・矢印 + 天気行
## 2026-12-27 (a6f23cf) 予定一覧カードの時間列を中央揃えに修正
## 2026-12-27 (cdb5ef4) 時間列テキストの中央揃え (gravity=CENTER)
## 2026-12-27 (3b4fc73) 日付セル右上に天気アイコン
## 2026-12-27 (6552b7c) 月ツールバーの年月を横並び・下部揃えに
## 2026-12-27 (3303035) 月ツールバーは「12月 2026年」の順に
## 2026-12-27 (ea9b6c4) 月ツールバーの年月グループを上下中央配置に
## 2026-12-27 (ca3fcb1) セーフエリア外を背景色に + ライト/ダークテーマ対応
## 2026-12-26 (ebbff36) app_android を Jetpack Compose + M3 に全面書き換え (Nav3/ViewModel/DataStore, 旧XML・Activity削除)
## 2026-12-26 (3f21b66) app_android の TL・縦スクロール表示を削除し月表示のみに
## 2026-12-26 (2f853af) 月表示: ドロワー誤開き防止/月送りアニメーション/ペインドラッグのちらつき修正/カード中央揃え
## 2026-12-26 (5530d50) 日付選択時にペインが自動で上がらないよう修正
## 2026-12-26 (993a6fb) 複数日モックイベントをグリッドのバーにも展開 (+3件まで, 超過は +N件)
## 2026-12-26 (74a372f) 複数日イベントのバーを週内レーン固定でセル間連結表示に
## 2026-12-26 (29e8b6c) app_android/AGENTS.md に実機デバッグ手順を追記
## 2026-12-26 (49dd24e) 下ペインのドラッグガタつきを修正 (増分デルタ + VM 側で最新高さ参照)
## 2026-12-26 (e20d31f) ペインドラッグが指に追従しない問題を根本修正 (絶対高さを指位置から逆算)
## 2026-12-26 (bf42136) イベントバーのラベルは週左端のみ表示 + 天気アイコン由来の縦ずれ修正
## 2026-12-26 (ce047ff) イベントバーを小型化し6スタック表示に
## 2026-12-26 (fc196b7) +N件 をセル右下の半透明オーバーレイ表示に

## 2026-02-11 (43d9daf) セルのイベント最大表示数を個人設定に追加しN本でセルを満杯表示

- UiState.maxBars (初期6, 2-10でクランプ) と setMaxBars() を追加
- 個人設定の表示セクションに "セルのイベント最大表示数" 行を追加 (minus/plus ステッパー)
- DayCell のバー領域を BoxWithConstraints 化し, バー高さ = 残り高さ ÷ N でセルを満杯にする
- 実機検証: 4件設定でバーが太くなりセルちょうど, 12/25 は 4本 + "+3件" オーバーレイ

## 2026-02-11 (4805d79) セル高を最大表示数分のバーで決める方式に変更し最小化ペインのバツを非表示に

- バーは固定高 (10dp ピッチ) に戻し, セル高 = 日付ヘッダー + バー x N で行高を決定. 前回の "残り高さ ÷ N" 方式をやめセル側を調整
- ヘッダー実高は M3 既定行高 (bodyLarge 24.sp) で ~30dp — 実測で合わせた
- ペイン最小化時 (!paneBodyVisible) はタイトル行のバツを非表示に
- 実機検証: 6本のバーがセルちょうどに収まる, 最小化でバツ非表示/展開で表示を確認

## 2026-02-11 (4f66d80) グリッドに余白が出る時は行を均等に引き延ばす

- 行高 = max(領域高 ÷ 週数, ヘッダー + バー x N). バーは固定高のままセル上部に配置, 余剰はセル下部に残る
- 実機検証: 6週の行が画面いっぱいに広がり 12/25 の6本 + "+1件" も収まる

## 2026-02-11 (8cd0f27) セル最小高を保証した上で引き延ばし時はバーも満杯表示に

- 行高 = max(領域高 ÷ 週数, ヘッダー + 最小バーピッチ x N). 余裕時は行が均等に伸びバーもセルを満杯に, 不足時は最小高を保って縦スクロール
- 前回の "バー固定高 + セル下部に余剰" を修正

## 2026-02-11 (183efe2) 引き延ばし時もバーは常に固定高に (余剰はセル下部に残す)

- 確定仕様: 行高 = max(領域高 ÷ 週数, ヘッダー + 最小バーピッチ x N). バーは常に固定高でセル上端に配置, 引き延ばした余剰分はセル下部に残る. 最小高を下回る場合は縦スクロール
- 前回入れた "バーも引き延ばす" 可変高を取り消し

## 2026-02-11 (b98214b) ペイン上昇時はペイン被り分を差し引いてセル高を計算

- 使える高さ = ビュー領域 - ペイン高. ペインを上げると行が最小セル高まで圧縮され, はみ出た週は縦スクロールで見られる
- 実機検証: ペイン展開で行が圧縮され上スワイプで下部の週をスクロール表示

## 2026-12-27 (180a421) AGENTS: 実機デバッグ手順をローカル adb (リバーストンネル経由) に更新

- localhost:5037 経由で Windows PC の adb server に接続し, ローカルの ~/.local/bin/adb から直接端末操作する手順に書き換え
- ADB_SERVER_SOCKET=tcp:127.0.0.1:5037 必須, シリアルは 192.168.137.* 形式を -s で指定, fork-server 誤起動時は pkill -f fork-server, トンネル切断時は galserver.bat rtunnel を依頼
- 疎通確認済み (screencap 取得成功)

## 2026-12-27 (8eb8593) 今日選択時に日付数字がずれないよう丸背景のpaddingを常時適用

- 実アプリと同じく day-num の横 padding を常時付与し, 今日+選択時はその裏に丸背景を出すだけに変更
- 選択前後でグリフ左端が一致することをピクセル計測で確認

## 2026-12-27 (d5daafa) ツールバーに「今日に戻る」ボタンを追加

- 3点メニューの左に rotate-left アイコンのボタンを配置. タップで今日のある月へ遷移 (実アプリの goToday 相当)
- 実機検証: 2027年1月表示中にタップで 2026年12月へ戻ることを確認

## 2026-12-27 (9e7c397) ボタン押下フィードバックを強化し今日に戻るで今日セルを選択

- FaButton のリップルを bounded に変更し円内が明確に反応するように
- goToday で今日セルを選択し最小化ペインも表示 (セルタップと同じ流れ)

## 2026-12-27 (1d3bbec) 日付数字まわりの余白を縮小

- セル内の左 padding を 3dp→1dp, 日付数字の横 padding を 6dp→3dp に縮小 (丸背景は位置ずれしない常時 padding を維持)
- 2026-12-27 | `2fb9d89` | app_android: 日付数字まわりの余白をさらに縮小 (上1dp/横1dp), イベントバーの上下に1dp余白追加 (ピッチ10→11.5dp)
- 2026-12-27 | `2e346d5` | app_android: 溢れイベント表示を右下の三角バッジ内 "+N" に変更 (アクセント色), 行引き延ばし時は入るだけバーを表示
- 2026-12-27 | `b5ac98f` | app_android: 日付数字に lineHeight 明示でヘッダー縮小 (30→19dp), Fa に lineHeight 引数追加し天気アイコンの上下はみ出しを解消
- 2026-12-27 | `ae7af49` | app_android: ドロワーのカレンダー項目行の左右 padding を除去し 3点ボタンをアコーディオンヘッダーと位置合わせ
- 2026-12-27 | `64c257d` | app_android: ドロワーのアコーディオンキャレットに lineHeight 指定で垂直位置ずれを解消
- 2026-12-28 | `c6fd7cb` | app_android/AGENTS.md: adb シリアルを 192.168.137.74:38981 に更新, トンネル常駐を adbtunnel.bat に修正
- 2026-12-28 | `29dd778` | app_android: MockData.events を StateFlow ストア化しカード CRUD (詳細表示/編集/複製/削除) とクイック登録を実装
- 2026-12-28 | `1df1e07` | app_android: 予定カードの ⋮ メニューをボタン位置にアンカー表示 (右上固定だったのを修正)
- 2026-12-28 | `c3a9738` | app_android: Google OAuth via BFF — deeplink com.veruxen.orbing.app://authorized?sid=, session X-Orbit-Session persiste (DataStore), BffClient Ktor (/login, /api/grants, /api/token, /logout, /request+polling), carte compte dans le drawer
| 2026-12-28 | 0af8e65 | app_android: 個人設定の全セクション実装 (DataStore 永続化, テーマ/週開始曜日/休日色/バースタイル/FAB位置/外部連携リンク) + 絵文字アイコンピッカー (履歴/検索/カテゴリ上書き) + MockEvent.icon でバー/カード/詳細に表示 |
| 2026-12-28 | 06366e9 | app_android: 戻るキーでのクラッシュ修正 (ルートで moveTaskToBack) + バー内絵文字のはみ出し解消 (絵文字ランを分割して縮小描画) |
| 2026-12-29 | bc28b62 | app_android: ドロワーのアカウントカードから "カレンダー: 連携済み" 表示を削除 |
| 2026-12-29 | d56ab87 | app_android: ドロワータイトル "Orbit カレンダー" を "Orbing カレンダー" に修正 |
| 2026-12-29 | 7f3995a | server: POST /login/android 追加 (serverAuthCode 交換 → User/OAuthGrant 保存 → sessionId 返却) |
| 2026-12-29 | 0182f4a | app_android: Google ログインをネイティブ Sign-In に切替え (AuthorizationClient + forceRefetch, 多段階 resolution 対応, debug もアップロード鍵署名で OAuth SHA-1 一致) |
| 2026-12-29 | a522d95 | app_android: ドロワーの ⋮ メニュー位置修正 (ボタン直下アンカー + オーバーレイをドロワー上層へ移動) |
| 2026-12-29 | e284243 | server: /login/android の交換失敗時に Google のエラー詳細をログ出力 |
| 2026-12-29 | e92f3c0 | client: アラーム機能と仮日程対応 (versionCode 6 リリース分) |
