# HSK パート別 JSON スキーマ＆プロンプト設計書

AI 生成（Gemini Structured Outputs / OpenRouter）で HSK 形式の Listening・Reading 問題を作るための
**レスポンス JSON スキーマ・プロンプト方針・アプリ側バリデーション** をまとめる。

- 実装: `app/src/main/kotlin/com/hanyumock/hsk/data/remote/gemini/`
  - `GeminiJsonSchemas.kt` — パート別 `responseJsonSchema`
  - `GeminiPromptFactory.kt` — パート別プロンプト
  - `GeminiQuestionMapper.kt` — DTO → `ExamQuestion` 変換と選択肢シャッフル
  - `GeminiPartQuestionGenerator.kt` — 生成〜検証〜リトライのオーケストレーション
- 検証: `app/src/main/kotlin/com/hanyumock/hsk/domain/engine/QuestionValidator.kt`
- 型: `app/src/main/kotlin/com/hanyumock/hsk/domain/model/ExamModels.kt`

---

## 1. スキーマ設計の重要原則

1. **パートごとに独立したフラットなスキーマ**を使う。全パート共通の巨大な `anyOf` は Gemini のスキーマ状態数上限（`400 INVALID_ARGUMENT`）に触れるため禁止。
2. **配列長は `minItems` / `maxItems` で固定**し、生成数とアプリ側の期待値を一致させる。
3. **`additionalProperties: false`** を全オブジェクトに指定し、余計なフィールドを排除する。
4. **選択肢の並びは AI に決めさせない**。`correctIndex` を受け取った後にアプリ側でシャッフルする（`randomizeOptionOrder`）。
5. **和訳・解説は必須フィールド**としてスキーマに含め、復習画面で必ず表示できる状態にする。

---

## 2. 共通生成パラメータ（プロンプト注入コンテキスト）

`GeminiPromptFactory` の各プロンプトは以下を共通で受け取る。

| パラメータ | 内容 |
|---|---|
| `level` | `HskLevel`（LEVEL_1〜LEVEL_6）。語彙数（150 / 300 / 600 / 1200 / 2500 / 5000）と文法難度の基準 |
| `domain` / `domains` | 場面（例：社区菜市场、机场值机柜台、办公室、医院、校园）。`TopicDiversityEngine.pickDomains` で重複を避けて選択 |
| `avoidTopics` | 直近の出題履歴から作る禁止話題リスト。プロンプト内で明示的に除外 |
| `[Variation #n]` | 同一パラメータでも文面が固定化しないよう、生成ごとに付与するバリエーション指示 |

### API リクエスト共通設定
* `responseMimeType = "application/json"`
* `responseJsonSchema = <パート別スキーマ>`
* `thinkingConfig.thinkingLevel` / OpenRouter `reasoning.effort`（既定は思考オフ: OpenRouter DeepSeek 系は `effort = "none"`、Gemini 3.5/3.6 系は `minimal`、Gemini 4 / 3.8 系など無効化非対応モデルは最小値の `low` にフォールバック）
* 出力は **简体字の中国語**。ピンインは声調記号付き（`zhège` 形式）で付与する。

---

## 3. パート別 `responseJsonSchema` とプロンプト設計

### 3.0 全パート共通のプロンプト原則

公式形式の**設問設計**を抽象化して、全パートのプロンプトに共通ルールとして埋め込んでいる。

| 原則 | 内容 |
|---|---|
| 正解の作り方 | 原文の**同義改変・概括**。整句コピー禁止。原文から一意に支持できること |
| 誤答の作り方 | 1か所だけ変える（主体・数量・時間・範囲・因果・肯定否定・未提及の比較） |
| 絶対語の禁止 | 原文にない「都・一定・完全・从来」を正解に使わない |
| 問いの順序 | 音声・本文の流れと設問順を一致させる |
| 難易度 | 書面語・四字熟語・近義語弁別は許可。1文に理解困難点は1つまで |
| 採点可能性 | 解説で「原文のどの文が根拠か」「どの誤答がなぜ違うか」を必ず言語化 |
| 多様性 | `[Variation #seed]` と `avoidTopics`（直近の出題履歴）で重複を防ぐ |
| 陳詞の排除 | 教科書的な人物名・場面を禁止し、具体的な現代中国の情景を要求 |

### 3.1 Listening Part 1：内容一致（`HskPart.LISTENING_1`・8問）

* スキーマ: `dialogueBatchSchema(expectedCount, optionCount = 4)`
* プロンプト: `listeningDialoguePrompt(...)`
* DTO: `DialogueBatchResponseDto` / `DialogueQuestionDto` / `DialogueOptionDto`
* ルール:
  * 1問 = 80〜130字の短い中国語短文（音声のみ） ＋ **画面に表示される4択（A/B/C/D）**。
  * 正解の選択肢は短文の内容を同義言い換えで言い表したものにする。
  * 誤答は「局所すり替え」「因果逆転」「誇張」「未言及」などのトラップにし、`distractorTrapType` に記録する。

### 3.2 Listening Part 2：長文（`HskPart.LISTENING_2`・20問 = 4問×5本）

* スキーマ: `monologueSetSchema`
* プロンプト: `monologueSetPrompt(...)`
* DTO: `MonologueSetResponseDto`（`topic` / `speaker` / `segments` / `hasGraphic` / `graphic` / `questions` / `vocabulary`）
* ルール:
  * 1セット = **モノローグ4〜8セグメント（約400〜600字） ＋ 設問4問（4択）**。

### 3.3 Listening Part 3：インタビュー（`HskPart.LISTENING_3`・12問 = 4問×3本）

* スキーマ: `conversationSetSchema`
* プロンプト: `conversationSetPrompt(...)`
* DTO: `ConversationSetResponseDto`（`topic` / `speakers` / `turns` / `hasGraphic` / `graphic` / `questions` / `vocabulary`）
* ルール:
  * 1セット = **司会者とゲストの対話8〜12ターン ＋ 設問4問（4択）**。
  * `speakers` は2名。`voice` は `F1` / `F2` / `M1` / `M2` から割り当て、同一話者はセット内で一貫させる。
  * `evidenceQuote` には会話中の根拠文をそのまま引用させる。

### 3.5 Reading Part 1：词语填空（`HskPart.READING_1`）

* スキーマ: `readingFillBatchSchema(expectedCount)`
* プロンプト: `readingFillPrompt(count, level, grammarCategories, domains, avoidTopics)`
* DTO: `ReadingFillBatchResponseDto` / `ReadingFillQuestionDto` / `ReadingFillOptionDto`
* ルール:
  * 1問 = **空欄 `____` を1つ含む1文 ＋ 4択**。
  * `grammarCategory`（`MEASURE_WORD` / `CONJUNCTION` / `ADVERB` / `PREPOSITION` / `ASPECT_PARTICLE` など）を明示し、同カテゴリに偏らないようにする。
  * 4つの選択肢は **同じ品詞** で揃える（`partOfSpeech` に記録）。
  * `distractorNotesJa` に各誤答が不適切な理由を書かせる。

```json
{
  "questions": [
    {
      "grammarCategory": "MEASURE_WORD",
      "sentenceWithBlank": "请给我一____水。",
      "translationJa": "水を一杯ください。",
      "options": [
        { "label": "A", "text": "喝", "pinyin": "hē", "partOfSpeech": "動詞" },
        { "label": "B", "text": "杯", "pinyin": "bēi", "partOfSpeech": "量詞" },
        { "label": "C", "text": "很", "pinyin": "hěn", "partOfSpeech": "副詞" },
        { "label": "D", "text": "的", "pinyin": "de", "partOfSpeech": "助詞" }
      ],
      "correctIndex": 1,
      "explanationJa": "「水」を数える量詞は「杯」。",
      "distractorNotesJa": "他の品詞は量詞の位置に入らない。"
    }
  ]
}
```

### 3.5 Reading Part 2：句子填空（`HskPart.READING_2`・10問 = 5問×2組）

* スキーマ: `sentenceFillSetSchema`（6文の共通バンク、5空欄、1つ余り）
* プロンプト: `sentenceFillSetPrompt(level, domain, avoidTopics)`
* DTO: `SentenceFillSetResponseDto` / `SentenceFillAnswerDto`
* ルール:
  * 1セット = **パッセージ1本（`[1]`〜`[5]`） ＋ 共通候補6文 ＋ 解答5件**。
  * 5つの空欄はすべて同じ6文バンク（A〜F）をシャッフルした配列を共有する。

### 3.6 Reading Part 3：長文読解（`HskPart.READING_3`・20問 = 4問×5本）

* スキーマ: `readingPassageSchema(passageCount = 1, questionCount = 4)`

### 3.7 Writing 第81・82問＆AI 採点（`HskPart.WRITING_1` / `WRITING_2`）

* 生成スキーマ: `writingTaskSetSchema`（`PRACTICAL_TEXT` 150字以上 ＋ `OPINION_ESSAY` 300字以上）
* 採点スキーマ: `writingGradeSchema`（`score` 0〜100、`feedbackJa`、`strengthsJa`、`improvementsJa`、`correctedText`、`modelAnswer`）

---

## 4. リスニング TTS 連携設計

### 4.1 話者割り当て

`MandarinVoice` の 4 プロファイルをセット内で重複なく使う（`TopicDiversityEngine.balancedVoices`）。

| コード | 表示 | 主な用途 |
|---|---|---|
| `F1` | 女声 A | 会話の女性話者・女性ナレーション |
| `F2` | 女声 B | 2人目の女性話者（聞き分け用） |
| `M1` | 男声 A | 会話の男性話者・設問読み上げ |
| `M2` | 男声 B | 2人目の男性話者（聞き分け用） |

会話セットの `voicesLabel` は `"F2 / M1"` のように実際に使った声を記録し、復習画面の表示に使う。

### 4.2 マルチスピーカー合成
* Google AI 直接: `gemini-3.8-flash-tts` の `multiSpeakerVoiceConfig` で **1回の呼び出し** に対話全体を渡す。
* OpenRouter 既定: `qwen/qwen-audio-3.1-tts-flash`。ターンごとに話者IDを切り替えて合成する（`mergeDialogue = false`）。
  中国語の声は `longanhuan_v3.1` / `longanlingxin_v3.1` / `longanfengyue_v3.1` / `xunanchuan_v3.1` の4種を使用。
* 単話者（L1 / L2 / 選択肢読み上げ）の OpenRouter 既定は `hexgrad/kokoro-82m`。
  中国語は `zf_xiaobei` / `zf_xiaoni` / `zm_yunjian` / `zm_yunxi` の4種。
* 合成結果は WAV または MP3 で `AudioCacheManager` のセッションディレクトリへ保存する。

### 4.3 再生タイムライン（本番モード）

| 区間 | 内容 |
|---|---|
| セット先読み | L3 / L4 は会話開始前に設問を読む時間（プリロール）を確保 |
| 会話本編 | 1回のみ再生。本番モードではシーク禁止 |
| 設問読み上げ | 各設問の前に `M1` などで読み上げ |
| 設問間ポーズ | 5秒（無音 WAV をプレイリストに挿入） |
| 選択肢間ポーズ | 1秒 |
| 次問まで | 自動進行（Listening は巻き戻し不可） |

---

## 5. アプリ側バリデーション＆品質ゲート

### 5.1 決定論的チェック（即時・コストゼロ）
`QuestionValidator` が JSON パース直後に検証し、違反があれば同じプロンプトで自動リトライ（最大2回）する。

| 関数 | 主なチェック |
|---|---|
| `validateDialogueBatch(dto, expectedCount, optionCount)` | 問題数一致、選択肢数一致（L1=3 / L2=4）、`correctIndex` 範囲、中国語が空でないこと |
| `validateConversationSet(dto, expectGraphic)` | 話者IDの参照整合、ターン数、設問3問、`hasGraphic` と `graphic` の一致、図表の行の列数一致 |
| `validateMonologueSet(dto, expectGraphic)` | セグメント数、設問数、図表整合、`evidenceQuote` が本文に含まれること |
| `validateReadingFillBatch(dto, expectedCount)` | 空欄トークン `____` の存在、選択肢4つ、品詞の一貫性、問題数一致 |
| `validateReadingClozeSet(dto)` | マーカー `[1]`〜`[4]` の数と設問数・`markerNumber` の一致、選択肢4つ |
| `validateReadingPassageSet(dto, spec)` | `passageSetType` と文書数の一致、設問数の一致、`evidenceDocIndex` の範囲 |

### 5.2 LLM 2段階品質チェック（Solver 検証）
* 既定は **OFF**（生成速度とクォータを優先）。
* 有効時は解答を隠して別リクエストを投げ、`SolverCheckResponseDto`（`selectedIndex` / `isUnambiguous` / `reason`）で
  「正解が一意に定まるか」を検証する。`isUnambiguous = false` の場合は再生成する。

### 5.3 選択肢シャッフル（`randomizeOptionOrder`）
* AI が返した選択肢順を毎回シャッフルし、正解位置の偏りをなくす。
* シャッフル後も `correctIndex` と本文は対応を保つ（単体テストで 3択/4択の全スロットに均等分布することを検証済み）。
* L1 の音声スクリプトはシャッフル後のラベルに合わせて再構築する（`(A) 五块钱一斤。` の形式）。

---

## 6. 変更時のチェックリスト

1. `GeminiJsonSchemas` を変えたら `QuestionValidator` の検証も同時に更新する。
2. DTO を変えたら `GeminiQuestionMapper` と `ExamModels` の `ExamQuestion` への変換を更新する。
3. `HskBlueprint` の問題数を変えたら、要件定義書の表と `HskExamAndCatTest` の期待値を更新する。
4. すべての変更後に `.\gradlew.bat ktlintCheck detekt lintDevDebug testDevDebugUnitTest assembleDevDebug` を通す。
