# HanyuMock HSK — 画面仕様とデザイントークン

実装済みの Compose 画面構成とテーマトークンをまとめる。
スクリーンショットは準備中（`design/` の旧 TOEIC 用モックアップは削除済み）。

- ナビゲーション: `app/src/main/kotlin/com/hanyumock/hsk/Navigation.kt`
- 画面: `app/src/main/kotlin/com/hanyumock/hsk/ui/`
- テーマ: `ui/theme/AppColors.kt` / `ui/theme/Theme.kt` / `ui/theme/Type.kt`

---

## 1. 画面一覧

| # | 画面 | 実装ファイル | 主な役割 |
|---|---|---|---|
| 01 | Home | `ui/home/HomeScreen.kt` | HSK 6級 模擬テスト開始、Part 別演習（書写含む）、再開、直近スコア |
| 02 | Settings | `ui/settings/SettingsScreen.kt` | **試験形式（2.0 / 3.0）**、プロバイダ選択、API キー、接続テスト、モデル（会話音声と短文音声を個別選択）、目標スコア（0〜300）、キャッシュ |
| 03 | Generation | `ui/exam/GenerationAndBridgeScreens.kt` | Unit 生成の進捗表示 |
| 04 | Unit Bridge | `ui/exam/GenerationAndBridgeScreens.kt` | Unit 1 結果と Unit 2 準備待ち表示（HSK 6 固定） |
| 05 | Listening Exam | `ui/exam/ListeningExamScreen.kt` | 音声同期の受験画面（Part 1〜3 すべて選択肢4つを表示） |
| 06 | Reading Exam | `ui/exam/ReadingExamScreen.kt` | タイマー付き読解（20分×2）、6択句子填空対応、消し込み、フラグ |
| 07 | Question Grid | `ui/exam/ReadingExamComponents.kt` | 問題一覧シートと Unit 提出確認 |
| 08 | Writing Exam | `ui/exam/WritingExamScreen.kt` | 第81問（150字〜）・第82問（300字〜）のタイマー付きエディタ・文字数カウント・提出 |
| 09 | Exam Result | `ui/exam/ExamResultScreen.kt` | 300点満点の推定スコア、L/R/W 内訳、書写AI講評、パート別正答率 |
| 10 | Review Detail | `ui/exam/ReviewDetailScreen.kt` / `ReviewWritingSection.kt` | 解説・和訳・音声リピート・再生成、書写の講評・添削文・模範解答・再採点 |
| 11 | History | `ui/history/HistoryScreen.kt` | スコア推移（0〜300軸）と弱点パートの分析 |

> L1（短对话）は写真を使わないため、写真表示コンポーネントは廃止した。

---

## 2. 主要画面の仕様

### 2.1 Home
* ヒーローカード: 「HSK 听读模拟考试 / 听力 42問・阅读 40問 / 約50分・82問」。
* 開始ボタン → `StartModePickerSheet`（新規生成 or 既存問題から）を表示。
* Part 別演習は L1〜L4 / R1〜R3 の7パートを横並びのチップで選択。
* 中断中セッションがある場合は再開バナーを最上部に表示。
* 直近の推定スコア（200点満点）と到達 HSK レベルをカードで表示。

### 2.2 Listening Exam
* 上部: Unit 進捗・現在パート（`听力 Part 3 · 长对话` など）・問題番号。
* L1 / L2: 選択肢は **ラベル（A/B/C）のみ** を表示し、テキストと和訳は伏せる。
* L3 / L4: 先読み時間中に設問と図表（`GraphicTableCard`）を表示。会話再生中も図表は参照可能。
* 音声は自動進行。再生インジケータのみ表示し、シークは不可（中断レジュームを除く）。
* 下部: 再生状態、次の問題への自動遷移。

### 2.3 Reading Exam
* 上部に残り時間（`23:00` 形式の等幅数字）と Unit 表示。
* R1: 1文＋空欄＋4択を1画面で表示。
* R2: パッセージ（`[1]`〜`[4]` マーカー付き）と設問を上下分割。空欄タップで該当設問へ移動。
* R3: 文書タブ（SINGLE / DOUBLE）と設問を分割表示。大画面では2ペイン。
* 各選択肢に消し込み（strike）と見直しフラグを付与可能。
* 問題一覧シートから未解答・フラグのみのフィルタと Unit 提出ができる。

### 2.4 Exam Result
* 合計スコア（0〜200）を大きく表示し、`听力 xx / 100` `阅读 xx / 100` を並べる。
* 合格ライン 120点との比較バッジ。
* Unit 1 → Unit 2 のレベル遷移（例: `HSK 3 → HSK 4`）。
* パート別正答率バー（L1〜L4 / R1〜R3）。
* 「公式スコアではない」旨の注記を必ず表示。

### 2.5 Review Detail
* フィルタ: 誤答のみ / フラグのみ / パート別。
* 音声: リピート再生と速度変更（0.75x / 1.0x / 1.25x / 1.5x）。
* 中国語スクリプトと和訳を同期表示し、`evidenceQuote` をハイライト。
* 語彙カード（`word` / `pinyin` / `meaningJa`）。
* 「このセットを再生成」ボタン。

---

## 3. デザイントークン（`ui/theme/AppColors.kt`）

| トークン | Hex | 用途 |
|---|---|---|
| `Background` | `#F8FAFC` | 画面ベース背景（長文読解の疲労を抑えるペーパーホワイト） |
| `Surface` | `#FFFFFF` | カード・設問コンテナ |
| `SurfaceAlt` | `#F1F5F9` | 補助入力枠・テーブルヘッダ・非選択バッジ |
| `Border` / `BorderBright` | `#E2E8F0` / `#CBD5E1` | 区切り線・アウトライン |
| `Primary` / `PrimaryDark` / `PrimaryDeep` | `#1D4ED8` / `#1E3A8A` / `#172554` | 主要 CTA・選択状態・スコアヘッダのグラデーション |
| `PrimaryBg` / `PrimaryBorder` | `#EFF6FF` / `#93C5FD` | 情報バナー |
| `Teal` / `TealBar` / `TealBg` | `#047857` / `#059669` / `#ECFDF5` | 正解・完了・Listening 識別 |
| `Amber` / `AmberBar` / `AmberBg` | `#B45309` / `#D97706` / `#FFFBEB` | 見直しフラグ・タイマー注意・中断再開 |
| `Rose` / `RoseBg` | `#BE123C` / `#FFF1F2` | 誤答・削除・残り時間警告 |
| `Violet` / `VioletBg` | `#6D28D9` / `#F5F3FF` | Reading 識別・図表アクセント |
| `TextPrimary` / `TextSecondary` / `TextMuted` | `#0F172A` / `#334155` / `#475569` | 本文・解説・補助ラベル |
| `OnPrimary` | `#FFFFFF` | 濃色背景上の文字 |

* **数値表示**: `TabularNumberStyle`（等幅数字）をスコア・タイマー・正答率に使用する。
* **タイポグラフィ**: 日本語 UI ＋ 中国語本文（簡体字）。ピンインは補助ラベル色で小さく添える。

---

## 4. 共通コンポーネント

| コンポーネント | ファイル | 用途 |
|---|---|---|
| `HanyuMockTopBar` / `TopBarIconButton` | `ui/components/CommonComponents.kt` | 画面共通のトップバー |
| `StatusPill` | `ui/components/CommonComponents.kt` | 状態バッジ（生成中・完了など） |
| `GraphicTableCard` | `ui/components/MediaAndChartComponents.kt` | 図表のネイティブ描画 |
| `AccuracyProgressRow` | `ui/components/MediaAndChartComponents.kt` | パート別正答率バー |
| `StartModePickerSheet` / `StartLaunchTargetPickerHost` | `ui/components/StartModePickerSheet.kt` | 新規生成 or 既存問題の選択 |

> 画面骨組み・状態分岐・ボタンなどの汎用部品は `shared/android-core`（`dev.sghar.android:core-ui`）を依存に追加済み。
> 新規に同等の独自実装を作らず、まず共通部品の利用を検討すること。
