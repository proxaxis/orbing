# Orbit Calendar リポジトリルート

Google カレンダーがバックエンドの PWA. `client/`(Quasar+Vue3+Pinia, Capacitor によるネイティブアプリ化のため `client_v1/` の Vite 製から移行中), `server/`(BFF, Hono), `website/`(Astro LP)の構成. 各 `app/AGENTS.md` に詳細あり.

## マークダウン記述ルール

- `。` は使わず `. ` を使う(後ろに空白)
- `「」` は使わず `""` を使う(前後に空白)
- `・` は使わず `や` や `または` などで表現
- 全角の `（）` は使わず半角の `()` を使う
- `**` 太字は基本使用しない

## コミット時の記録

コミットしたときは, コミット ID とともにやったことを `docs/REPORTS.md` に簡潔に記録する. 新しい記録はファイル末尾に追記し, 1 コミットにつき日付・コミット ID (短縮)・概要の 1 エントリとする.

## この環境について

この作業環境は Docker コンテナ内で, docker デーモンは DinD (Docker-in-Docker) として同じコンテナ内で動作する. `DOCKER_HOST=tcp://localhost:2375` が環境変数として設定済みのため `docker` コマンドはそのまま使える. compose の相対パスもこの環境のパスで解決されるため `--project-directory` の指定は不要.

## ユーザーの PC への SSH

ユーザーの Windows PC には `/home/ubuntu/.ssh/private.wsl.host.key` を使い `192.168.2.4:49923` で SSH できる. 例: `ssh -i /home/ubuntu/.ssh/private.wsl.host.key -p 49923 me@192.168.2.4`. ADB トンネルの開設や PC 側の adb サーバ操作に使う.

## dev スタックのポートと NODE_ENV

- `.env.development` は `NODE_ENV=production` を全サービスに注入する(BFF の必須変数検証や Realm 設定のため意図的).
- `client` は Quasar 化に伴い `quasar dev` で port 9000 起動(devServer.host: 0.0.0.0). コンテナ内で手動実行する構成(compose は sleep + tty, 9000/9222 公開)に変わったため, vite.config.js の NODE_ENV 分岐問題は解消した.
- ポート対応: client `9000`(Quasar dev, Android デバッグ用に `9222` も公開), server `8787`(`BFF_APP_PORT`), website は `npm start` が 14321 固定のため dev compose の `4321:4321` マッピングとは不整合(website の dev 公開は未対応).
