# HanyuMock HSK

AI が生成する問題と AI 音声で、**HSK 3.0 六级（聴力・読解・書写の全82問）** の受験体験を再現する Android アプリです。
問題文・解説・音声・書写の採点まですべて AI で生成するため、同じ模試が二度と出題されません。

> 本アプリは個人開発の学習アプリであり、CTI / HSK 公式とは関係ありません。表示されるスコア・書写評価は本試験の採点ではなく、独自ロジックと AI による推定値です。

## 主な機能

- **HSK 3.0 / HSK 2.0 の切り替え** — 設定画面で試験形式を選択。3.0（82問・約125分）と 2.0（101問・約140分）の両方に対応
- **HSK 3.0 六级 模擬テスト（82問・約125分）**
  - **听力（40問・約30分）**: Part 1 内容一致（8問） / Part 2 長文（20問） / Part 3 インタビュー（12問）
  - **阅读（40問・40分）**: Part 1 語彙穴埋め（10問） / Part 2 文穴埋め 6択から5空欄（10問） / Part 3 長文読解（20問）
  - **书写（2問・45分）**: 第81問 実用文（150字以上） / 第82問 意見作文（300字以上）＋ AI 自動採点・添削
- **HSK 2.0 六级 模擬テスト（101問・約140分）**
  - **听力（50問・約35分）**: Part 1 内容一致（15問） / Part 2 インタビュー（15問） / Part 3 長文（20問）
  - **阅读（50問・50分）**: Part 1 病句（10問） / Part 2 語彙穴埋め（10問） / Part 3 文穴埋め 5択（10問） / Part 4 長文読解（20問）
  - **书写（1問・45分）**: 約1000字を読んで400字に要約（缩写）＋ AI 採点
- 配点は 听力 100点 + 阅读 100点 + 书写 100点 = **300点満点**（参考基準 180点）
- **Part 別演習** — 選んだ形式の各パートを単体で集中演習
- **新規生成 / 既存問題からランダム出題**
  - ボタンから出題方法を選択するシートを表示
  - 保存済みの問題を重複排除してランダムに再出題（API 消費なしで即開始）
- **バックグラウンド生成** — アプリを切り替えても Foreground Service で問題・音声の生成を継続
- **復習** — 和訳・解説・根拠箇所、音声のリピート再生・速度変更（0.75x〜1.5x）
- **学習履歴** — 推定スコア推移、Part 別正答率、弱点パートのドリル
- **モデル選択** — Google Gemini 直接接続 / OpenRouter を切り替え可能（BYOK）

## スクリーンショット

スクリーンショットは準備中です。UI の構成は [`docs/ui_design_showcase.md`](docs/ui_design_showcase.md) を参照してください。

## 動作環境

- Android 8.0（API 26）以上 / targetSdk 36
- ビルド: JDK 21、Android SDK Platform 36
- API キー: Google AI Studio の Gemini API キー、または OpenRouter の API キー（アプリ内の設定画面で入力）

API キーは Android Keystore で暗号化して端末内に保存され、リポジトリには含まれません。

## ビルド

`local.properties` に SDK パスを設定してからビルドします。

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

```powershell
# 静的解析・テスト・APK ビルド
.\gradlew.bat ktlintCheck detekt lintDevDebug testDevDebugUnitTest assembleDevDebug

# 出力: app/build/outputs/apk/dev/debug/app-dev-debug.apk
```

| フレーバー | applicationId | 用途 |
|---|---|---|
| `dev` | `com.hanyumock.hsk.dev` | 開発・動作確認 |
| `prod` | `com.hanyumock.hsk` | 本番 |

リリース署名は `keystore.properties`（gitignore 対象）で設定します。詳細は `keystore.properties.example` を参照してください。

## 技術スタック

- Kotlin 2.3 / Jetpack Compose（Material 3）/ Navigation 3
- AGP 9.0.1 / Gradle 9.1.0
- Room（セッション・回答の永続化）
- Media3 ExoPlayer（リスニング音声再生）
- OkHttp + kotlinx.serialization（Gemini / OpenRouter REST）
- Robolectric + Compose UI Test / JUnit4
- ktlint / detekt / Android Lint

## ディレクトリ構成

```text
app/src/main/kotlin/com/hanyumock/hsk/
├── data/        # Room, API クライアント, 設定・キーストア
├── domain/      # モデル, 問題生成エンジン, ゲートウェイ
├── service/     # バックグラウンド生成マネージャ / Foreground Service
├── notifications/
└── ui/          # home, exam, history, settings, components
```

`docs/` に要件定義・JSON スキーマ・UI デザイン資料を置いています。

## 既知の制約

- 問題・音声の生成は利用する AI モデルと API プランに依存します（無料枠のレート制限・利用不可モデルあり）。
- OS によるプロセス強制終了時は生成を自動再開しません。生成済みの内容は保存され、再度開くと続きから再開できます。
- 推定スコアは HSK 本試験の採点方式とは異なる独自計算です（CTI は HSK 3.0 の合格点を公表していないため、180点は HSK 2.0 の 60% 基準を参考値として表示しています）。
- 書写の AI 採点は学習支援目的であり、公式採点基準と完全一致するものではありません。

## ライセンス

ライセンスは現時点で未設定です（All rights reserved）。無断での再配布はご遠慮ください。

HSK is a registered trademark of the HSK Board. This application is not endorsed or approved by it.
