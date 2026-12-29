# Yoroz

Android 13 以降で使えるボット別のチャットとタスク管理アプリです。新規インストール時は空のワークスペースから始まります。従来のサンプルボットはデータを消さずに非表示にしています。

## スマホだけで使う

1. 「設定」→「モデルと API」→「API追加」でプロトコル、HTTPS の Base URL、モデル ID、必要なキーを登録します。OpenAI Chat Completions / Responses、Anthropic Messages、Gemini generateContent に対応します。OpenAI 互換 URL には通常末尾の /v1 まで含めます。
2. 「接続テスト」は短い入力を送信します。プロバイダーによっては料金がかかります。
3. 「ボット」→「ボットを作成」でモデル、役割、プロンプトを選び、「API 直接接続」で開始します。クリップからテキストを挿入できます。音声入力には端末の音声認識アプリが必要です。

直接接続ではアプリがモデルへ問い合わせます。シェル操作は行いません。直近最大16件の発言とボットの長期メモ（最大12件、計8,000文字）は選択中の接続先に送られます。モデルを切り替えた場合も同様です。日次メモは送信しません。キーは Android Keystore で保護し、Room の会話・メモはアプリ専用領域に保存します。SQLCipher は未導入です。

## 自分の Gateway を使う

Python 3.10 以上と OpenAI Chat Completions 互換のストリーム対応モデルを用意します。例では同じ PC の Ollama を使います。モデル名はインストール済みのものに変更してください。

```bash
export YOROZ_TOKEN="$(python3 -c 'import secrets; print(secrets.token_urlsafe(32))')"
export MODEL_BASE=http://127.0.0.1:11434/v1
export MODELS=qwen3:8b
# 上流で認証が必要な場合は環境変数 MODEL_KEY も設定
python3 gateway/server.py
```

127.0.0.1 のポート 8787 を所有者専用の HTTPS トンネル経由で接続します。アプリの「設定」→「Gateway」に HTTPS URL と YOROZ_TOKEN を登録し、ヘルス確認を実行します。トークンを他人と共有しないでください。モデル設定にはサーバーで許可したモデル ID を指定します。Gateway 利用時はモデル設定の URL とキーを転送しません。登録時のモデル接続テストは直接接続用です。

ボット作成時に Gateway と BUILTIN を選択します。「スキル」で Markdown 保存を有効にし、チャットに「/save 今週の計画を表にして」と入力すると、ファイルの保存前に内容を確認できます。承認の有効期限は5分です。端末認証後に許可すると、起動ディレクトリの exports 以下に新規保存します。サーバー再起動で保留中の承認は失効します。

### 通信仕様と制限

- GET /health、POST /v1/runs、POST /v1/approvals は Bearer 認証が必要です。runs は単一行の JSON を SSE で返し、delta / trace / artifact / approval に対応します。終端は [DONE] または approval です。
- 同時実行は通常の会話を含めアプリ全体で3件までです。並列依頼は親の会話履歴を引き継ぎません。アプリのプロセス終了後は継続しません。
- 定期実行は WorkManager が毎日・平日・月曜の指定時刻以降に確認します。通信状態や省電力設定で遅れます。手動実行も当日の実行に数えます。
- 同梱の Gateway は単一所有者用の開発版です。クラウド隔離環境、外部 CLI、Web 検索は提供せず、非対応の要求に HTTP 422 を返します。Gmail 等のイベント起動、MCP、FCM、署名付きカタログ、PDF・ZIP のバイナリ転送は未実装です。

```bash
python3 -B -m unittest discover -s gateway
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

## ビルド・APK出力・リリース

```bash
# リリースAPKをビルドし、ルート直下の APK/ フォルダへ自動出力
# （APK/Yoroz-v<version>.apk, APK/Yoroz-latest.apk, APK/SHA256SUMS.txt）
./gradlew :app:assembleRelease

# デバッグAPKビルド
./gradlew :app:assembleDebug

# ユニットテスト実行
./gradlew :app:testDebugUnitTest
```

### GitHub リリース時の最新版 APK 自動添付

`.github/workflows/release.yml` により、以下のいずれかで最新版のリリース APK が自動ビルドされ、GitHub Release のファイル一覧（Assets）へ `Yoroz-v<version>.apk`・`Yoroz-latest.apk`・`SHA256SUMS.txt` が自動添付されます。

- `v*` タグのプッシュ（例: `git tag v1.0.0 && git push origin v1.0.0`）
- GitHub Releases 画面でのリリース作成／公開
- GitHub Actions の手動実行（`workflow_dispatch`）

署名鍵を使う場合は、GitHub Repository Secrets に `ANDROID_KEYSTORE_BASE64` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD` を設定してください（未設定時はインストール可能なテスト署名へ自動フォールバックします）。
