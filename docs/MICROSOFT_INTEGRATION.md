# Microsoft (Teams) カレンダー連携のセットアップ

アプリから Microsoft 365 / Outlook (Teams) の予定を読み取り専用で表示する連携.
BFF が Microsoft Graph へのプロキシと OAuth トークン管理を担う.

## 概要

- 認可タイプ `microsoft` — 既存の photo-sharing や people と同じ OAuthGrant に保存
- スコープ: `User.Read` `Calendars.Read` `offline_access` `openid` `profile` (delegated, 読み取りのみ)
- クライアントは Graph API を直接呼ばず, `service: 'graph'` で BFF の `/request` 経由
- 認証 URL は `/auth/microsoft`, コールバックは共通の `/enable`

## Entra (Azure) アプリ登録

1. [Microsoft Entra 管理センター](https://entra.microsoft.com) → "ID" → "アプリケーション" → "アプリの登録" → "新規登録"
2. 名前: 例 `Orbit Calendar`
3. サポートされるアカウントの種類:
   - 職場アカウントのみなら "この組織ディレクトリのみ" または "任意の組織ディレクトリ"
   - 個人の Microsoft アカウントも対象にするなら "任意の組織ディレクトリと個人の Microsoft アカウント" (common)
4. リダイレクト URI: プラットフォーム "Web", URI `https://<BFF のホスト>/enable`
   - 例: `https://sv.orbing.veruxen.com/enable`
   - BFF は認可コード交換時に同じ URI を送るため一致必須. 複数ホストで運用する場合はその分すべて登録
5. "API のアクセス許可" → "Microsoft Graph" → "委任されたアクセス許可" で `Calendars.Read` と `User.Read` を追加 (offline_access, openid, profile は自動付与)
6. "証明書とシークレット" → "新しいクライアントシークレット" を発行し値を控える
7. "概要" の "アプリケーション (クライアント) ID" を控える

## BFF の環境変数

| 変数 | 値 |
| --- | --- |
| `MICROSOFT_CLIENT_ID` | アプリケーション (クライアント) ID |
| `MICROSOFT_CLIENT_SECRET` | 発行したクライアントシークレットの値 |
| `MICROSOFT_TENANT_ID` | 省略時 `common`. 単一組織のみならテナント ID, 複数組織なら `organizations` |

いずれも任意. 未設定でも BFF は起動し, `/auth/microsoft` が `501` を返すだけで
他機能には影響しない.

## 動作確認

1. 個人設定 → "Teams 連携" → "有効化" で Microsoft のサインイン画面へ
2. `Calendars.Read` の同意後 `/enable` 経由で戻り, カレンダー一覧に "Teams" が現れる
3. BFF 側では `OAuthGrant` に `type=microsoft` のレコードが作られる
4. `/api/grants` の応答に `microsoft` キーが含まれる

## エンタープライズ環境の注意点

- ユーザーコンセントを禁止している組織では, 利用者の組織の管理者が
  管理者同意を行う必要がある (管理者同意 URL: `https://login.microsoftonline.com/{tenant}/adminconsent?client_id={id}`)
- Conditional Access ポリシーでブロックされる場合はその組織のポリシー依存
- 公開アプリとして出す場合はパブリッシャー確認 (Partner Network + ドメイン検証) を推奨.
  未確認だと同意画面に "未確認の発行元" と表示される
