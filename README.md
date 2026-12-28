# Yoroz — 自律型AIエージェント Android アプリ（Material 3 Expressive 準拠）

スマートフォンから自律型AIエージェントを安全かつ直感的に指揮するための Android ネイティブアプリケーションです。  
**Self-Hosted Gateway（OpenClaw型）** と **Managed Cloud Sandbox（NuboBot型）** のハイブリッド実行モデルを統合し、Jetpack Compose 1.13 + Compose Material 3 1.5.0（Expressive 安定版）+ Navigation 3 で構築しています。

## 主な機能

- **Bot Hub（ホーム / ボット一覧）**
  - ボット別の稼働ステータス（待機中 / 実行中 / 承認待ち / 完了）、実行モード（Gateway / Cloud Sandbox）、モデル・ハーネス表示
  - `FloatingActionButtonMenu` による「新規ボット作成」「クイックタスク指示」「スキル追加」
  - 端末幅に応じた適応ナビゲーション（スマホ：`ShortNavigationBar`、タブレット・大画面：`WideNavigationRail` + 2ペイン並列表示）
- **Agent Chat & Live Workspace（専用チャット＆リアルタイム実行）**
  - 実行コンソール（Sandbox Terminal / Tool Trace）のワンタップ展開
  - 最大3並列のバックグラウンドサブエージェント稼働カード（`LinearWavyProgressIndicator`）
  - Markdown・コードブロック・展開式ツール実行トレース・成果物（HTML / Markdown 等）のインラインプレビュー＆共有
  - `HorizontalFloatingToolbar`（モデル切替・Web検索ON/OFF・並列ワーカー起動・HITL承認）＋一体型入力バー
- **HITL Approval Sheet（高リスク操作 承認ボトムシート）**
  - `MotionScheme.standard()` 適用、差分プレビュー、リスクバッジ（LOW / MEDIUM / HIGH）
  - `SplitButtonLayout` による「1回のみ許可」「セッション中許可」「拒否」選択
  - HIGH リスク操作時の `BiometricPrompt` 生体認証ガード
- **Automation & Triggers（自律実行・スケジュール管理）**
  - Material 3 `TimePicker` / `TimeInput` と Expressive `FilterChip` による Cron・Gmail・Web監視・Webhook トリガー作成
  - WorkManager 連携およびチャットセッション直結の実行履歴
- **Skills, Tools & Memory（拡張・記憶管理）**
  - スキル・MCP サーバーの ON/OFF、権限スコープ表示、`sandboxOnly` 隔離制御、署名検証表示
  - ワンタップ **セキュリティ監査（Doctor / Audit）** と一括ハードニング機能
  - ボット別長期メモリ（`MEMORY.md`）および日次ログの全文検索・作成・編集・削除
- **Settings & Gateway Console（接続・モデル・テーマ設定）**
  - Self-Hosted Gateway（Cloudflare Tunnel / Tailscale / mTLS）登録・ヘルスチェック
  - 外部エージェントハーネス（Google Antigravity / OpenAI Codex / Claude Code / 組み込み）設定
  - カスタムAPIプロバイダ（OpenAI互換 / Anthropic互換 / Gemini互換）登録・Android Keystore 暗号化保管・接続テスト
  - Dynamic Color / ブランドシード `#20266E` / ダークテーマ / 視覚負荷軽減（Reduced Motion）
- **Yoroz Pup マスコットアニメーション**
  - `Yoroz-idle.svg` / `Yoroz-thinking.svg` / `Yoroz-done.svg` / `Yoroz-Pup-Icon.svg` / `Yoroz-Pup.svg` を Jetpack Compose Canvas & Adaptive Icon として完全実装（Reduced Motion 対応）

## 技術スタック

- **Android**: API 33+（compileSdk / targetSdk 36、Edge-to-Edge・Predictive Back 対応）
- **UI**: Jetpack Compose 1.13（BOM `2026.12.00`）+ Compose Material 3 `1.5.0` Stable + Navigation 3 `1.2.2`
- **アーキテクチャ**: Clean Architecture + MVI（単一 `StateFlow<YorozUiState>` + `SharedFlow<YorozUiEvent>`）
- **永続化・セキュリティ**: Room `2.8.5`、Jetpack DataStore `1.3.0`、Android Keystore（AES-256-GCM / StrongBox 優先）、`allowBackup="false"`、`BiometricPrompt`
- **通信・非同期**: Ktor Client `3.6.3`（OkHttp + WebSockets + ContentNegotiation）、WorkManager `2.12.0`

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
