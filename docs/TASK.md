# タスクメモ

## アプリ名を Orbit から Orbing に改名する

タイミング: Google OAuth 審査が通ってから. 審査中に表示名を変えるとデモ動画・同意画面と不整合になる.

### A. 表示名の変更 (ユーザーに見える名前. 安全)

- `client/app/public/manifest.*.webmanifest` — `name`, `short_name`
- `client/app/index.html` — `og:title`, `og:site_name`
- `client/app/src-capacitor/capacitor.config.js` — `appName`
- `client/app/src-capacitor/android/app/src/main/res/values/strings.xml` — `app_name`, `title_activity_main`
- `website/app` — ヘッダ, フッタ, `src/consts.ts`, privacy/terms 本文, `package.json` の name
- `client/app/package.json`, `client_v1/app/package.json` — `orbit-client`
- `docs/`, `client/app/docs/manual.md`, 各 AGENTS.md — 本文中の製品名
- Google Cloud 同意画面のアプリ名 (GCP コンソール側の設定. 変更すると再審査になる可能性あり)
- Play Console のアプリ名 (ストア公開時)

### B. リポジトリ名の変更 (安全)

- GitHub Settings → Rename で `proxaxis/orbit` → `proxaxis/orbing`. 旧 URL のリダイレクトは残るため既存の remote 設定でも動く. `git remote set-url` は任意

### C. 内部識別子は変えない (変更すると既存データが壊れる)

- IndexedDB `orbit-offline` — 変えると全ユーザーのオフラインキャッシュ消失
- `extendedProperties.shared.orbitTags` — 変えると既存イベントのタグ認識が外れる
- `postMessage` の `orbit-*` プレフィクス — SW と旧ページ間の通信不一致
- `ORBIT_COOKIE_*` env 名 — tools スクリプトの手順

これらはユーザーから見えないので残す. 変えるならマイグレーション処理が必要.

### D. 外部インフラ名は基本そのまま (変える場合はコスト大)

- `orbit.proxaxis.me`, `bff-orbit.proxaxis.me`, `doc-orbit.proxaxis.me` — URL を変えるなら DNS, TLS, OAuth 承認済みドメインの再登録, OGP/リダイレクト URI 変更が必要. 表示名だけ変えて URL は残す運用も可能
- Android `applicationId: me.proxaxis.orbit` — アプリの同一性. 変えると別アプリ扱いになり既存インストールへ更新が届かない
- docker compose のサービス名 `orbit_*`, wrangler.toml — 内部的

### 未決事項

- 表示名は `Orbing` 単体か `Orbing Calendar` か
- ドメインを `orbing.proxaxis.me` に変えるか残すか

## "特別な日" カレンダー周辺の残タスク

### Contacts の誕生日が Google カレンダーへ反映されるのを確認する (2026-12-06 時点で未反映)

ユーザーが Google Contacts に誕生日を登録したが, Google カレンダー Web にもまだ出ていない. 連絡先→誕生日カレンダーの自動生成は数分〜数時間の遅延があるので, 時間を置いて Google カレンダー Web で再確認する. Google 側に出ればアプリにも差分同期で現れる想定 (`eventTypes=birthday` で誕生日・記念日・カスタム日を全て取得済み).

### 生まれ年が分かる場合に年齢 (回数) を表示する

要望: 誕生日イベントで生まれ年が分かるなら年齢を表示したい.

- `birthdayProperties.type` が `birthday` → "N歳", `anniversary`/`custom` → "N回目" の表示が考えられる
- 年の算出元: マスターイベントの DTSTART (`raw.start.date`) は生年月日になるはず (要検証. `singleEvents=false` の月フェッチでマスターが取れる). インスタンス側には DTSTART 年が残らない可能性があるため, 年が不明な場合 (`type` から推定不能 or 年が非現実的) は非表示にする
- 表示先候補: `EventDetailView` の日付行 `dateText.duration` 付近 (現状 `birthdayProperties.type` はデバッグ AccordionMenu 内にのみ表示)
