package com.hanyumock.hsk.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hanyumock.hsk.audio.AudioPlaybackUiState
import com.hanyumock.hsk.data.security.AppSettings
import com.hanyumock.hsk.domain.engine.ExistingPoolSummary
import com.hanyumock.hsk.domain.gateway.AiModelConfig
import com.hanyumock.hsk.domain.gateway.AiProvider
import com.hanyumock.hsk.domain.gateway.GenerationProgress
import com.hanyumock.hsk.domain.model.EstimatedScoreSummary
import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.GraphicTableData
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.PartAccuracyStat
import com.hanyumock.hsk.domain.model.QuestionOption
import com.hanyumock.hsk.ui.components.StartModePickerContent
import com.hanyumock.hsk.ui.exam.ExamResultScreen
import com.hanyumock.hsk.ui.exam.GenerationLoadingScreen
import com.hanyumock.hsk.ui.exam.ListeningExamScreen
import com.hanyumock.hsk.ui.exam.ReadingExamScreen
import com.hanyumock.hsk.ui.home.HomeScreenContent
import com.hanyumock.hsk.ui.home.HomeUiState
import com.hanyumock.hsk.ui.settings.SettingsScreenContent
import com.hanyumock.hsk.ui.settings.SettingsUiState
import com.hanyumock.hsk.ui.theme.HanyuMockTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ScreensRobolectricTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeScreen_displaysMockAndOpensNewOrExistingPicker() {
        var startedNew = false
        var startedExisting = false
        composeTestRule.setContent {
            HanyuMockTheme {
                HomeScreenContent(
                    uiState = HomeUiState(
                        hasApiKey = true,
                        activeModelName = "gemini-4-hydrogen",
                        targetScore = 140,
                        existingPool = ExistingPoolSummary(
                            totalQuestions = 12,
                            countByPart = mapOf(HskPart.READING_1 to 7)
                        )
                    ),
                    onOpenSettings = {},
                    onOpenHistory = {},
                    onStartMock = { startedNew = true },
                    onStartExistingMock = { startedExisting = true },
                    onResumeSession = {},
                    onStartPartPractice = {}
                )
            }
        }
        composeTestRule.onNodeWithText("HSK 六级 全真模拟").assertIsDisplayed()
        composeTestRule.onNodeWithText("HSK 3.0（82問）").assertIsDisplayed()
        composeTestRule.onNodeWithText("模擬テストを始める").performClick()
        assertEquals(false, startedNew)
        assertEquals(false, startedExisting)
        composeTestRule.onAllNodesWithText("新規で問題を作成").assertCountEquals(1)
        composeTestRule.onAllNodesWithText("既存問題からランダム出題").assertCountEquals(1)

        composeTestRule.onNodeWithText("短時間で弱点克服").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("12問 · 読解").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("AI設定済み (gemini-4-hydrogen)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun startModePickerContent_invokesSelectedStartMode() {
        var selectedNew = false
        var selectedExisting = false
        composeTestRule.setContent {
            HanyuMockTheme {
                StartModePickerContent(
                    title = "阅读 Part 1 · 词语填空",
                    hasApiKey = true,
                    existingCount = 12,
                    onSelectNew = { selectedNew = true },
                    onSelectExistingRandom = { selectedExisting = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("新規で問題を作成").performClick()
        assertEquals(true, selectedNew)
        composeTestRule.onNodeWithText("既存問題からランダム出題").performClick()
        assertEquals(true, selectedExisting)
    }

    @Test
    fun startModePickerContent_disablesExistingWhenPoolIsEmpty() {
        composeTestRule.setContent {
            HanyuMockTheme {
                StartModePickerContent(
                    title = "HSK形式 听读模拟考试",
                    hasApiKey = false,
                    existingCount = 0,
                    onSelectNew = {},
                    onSelectExistingRandom = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("まだ保存済みの問題がありません（先に新規作成してください）").assertIsDisplayed()
        composeTestRule.onNodeWithText("0問").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_displaysLatestGoogleAiModels() {
        var previewClicked = false
        composeTestRule.setContent {
            HanyuMockTheme {
                SettingsScreenContent(
                    uiState = SettingsUiState(),
                    onBack = {},
                    onApiKeyChange = {},
                    onTestConnection = {},
                    onSelectLlm = {},
                    onSelectTtsConversation = {},
                    onSelectTtsSingle = {},
                    onSelectExamFormat = {},
                    onToggleSolver = {},
                    onSelectTargetScore = {},
                    onClearCache = {},
                    onSave = {},
                    onSendTestNotification = { previewClicked = true }
                )
            }
        }
        composeTestRule.onNodeWithText("gemini-4-hydrogen").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("gemini-3.5-flash-lite").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("gemini-3.8-flash-tts")[0].performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("テスト通知を送る").performScrollTo().performClick()
        assertEquals(true, previewClicked)
    }

    @Test
    fun settingsScreen_displaysOpenRouterModelsWhenSelected() {
        var selectedProvider: AiProvider? = null
        composeTestRule.setContent {
            HanyuMockTheme {
                SettingsScreenContent(
                    uiState = SettingsUiState(
                        settings = AppSettings(modelConfig = AiModelConfig.defaultForProvider(AiProvider.OPEN_ROUTER))
                    ),
                    onBack = {},
                    onApiKeyChange = {},
                    onTestConnection = {},
                    onSelectLlm = {},
                    onSelectTtsConversation = {},
                    onSelectTtsSingle = {},
                    onSelectExamFormat = {},
                    onToggleSolver = {},
                    onSelectTargetScore = {},
                    onClearCache = {},
                    onSave = {},
                    onSelectProvider = { selectedProvider = it }
                )
            }
        }
        composeTestRule.onNodeWithText("deepseek/deepseek-v4-flash-0731").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("qwen/qwen-audio-3.1-tts-flash")[0].performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("hexgrad/kokoro-82m")[0].performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Google AI Studio").performScrollTo().performClick()
        assertEquals(AiProvider.GEMINI_DIRECT, selectedProvider)
    }

    @Test
    fun listeningScreen_displaysGraphicTableWithoutLeakingPart1Text() {
        val part3Question = ExamQuestion(
            questionId = "q11",
            setGroupId = "p3_1",
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            part = HskPart.LISTENING_3,
            indexInUnit = 0,
            globalNumber = 11,
            hskLevel = HskLevel.LEVEL_3,
            topic = "会议室",
            prompt = "他们要预订哪个会议室？",
            options = listOf("第一会议室", "第二会议室", "第三会议室", "大厅").mapIndexed { i, t ->
                QuestionOption(('A' + i).toString(), t)
            },
            correctIndex = 2,
            explanationJa = "解説",
            graphicTable = GraphicTableData(
                title = "会议室状态",
                subtitle = "四层",
                headers = listOf("会议室", "座位数"),
                rows = listOf(listOf("第三会议室", "12"))
            )
        )
        val session = ExamSessionState(
            sessionId = "s1",
            title = "IP",
            mode = ExamMode.MOCK_EXAM,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
            stage = ExamStage.LISTENING_U1,
            listeningUnit1 = listOf(part3Question)
        )
        composeTestRule.setContent {
            HanyuMockTheme {
                ListeningExamScreen(
                    session = session,
                    audioState = AudioPlaybackUiState(isPlaying = true, currentLabel = "Part 3 · 会話問題"),
                    onSelectAnswer = { _, _ -> },
                    onNextStep = {},
                    onPauseClick = {}
                )
            }
        }
        composeTestRule.onNodeWithText("会议室状态").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1. 他们要预订哪个会议室？").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun generationLoadingScreen_waitsForStartButtonWhenReady() {
        var started = false
        composeTestRule.setContent {
            HanyuMockTheme {
                GenerationLoadingScreen(
                    progress = GenerationProgress("準備完了", "スタートボタンを押して開始してください", 100, readyForStart = true),
                    isReadyToStart = true,
                    errorMessage = null,
                    onStart = { started = true },
                    onRetry = {},
                    onCancel = {}
                )
            }
        }
        composeTestRule.onNodeWithText("テストの準備完了").assertIsDisplayed()
        composeTestRule.onNodeWithText("スタート").performClick()
        assertEquals(true, started)
    }

    @Test
    fun listeningScreen_part1_displaysFourPrintedOptionsAndRecordsSelection() {
        var selectedOption = -1
        val part1Question = ExamQuestion(
            questionId = "p1_1",
            setGroupId = "p1_1",
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            part = HskPart.LISTENING_1,
            indexInUnit = 0,
            globalNumber = 1,
            hskLevel = HskLevel.LEVEL_6,
            topic = "社会",
            prompt = "这段短文介绍了一种新的环保材料。",
            options = listOf("A", "B", "C", "D").map { QuestionOption(it, "选项 $it 内容") },
            correctIndex = 2,
            explanationJa = "解説"
        )
        val session = ExamSessionState(
            sessionId = "s_p1",
            title = "Part 1",
            mode = ExamMode.PART_PRACTICE,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
            stage = ExamStage.LISTENING_U1,
            listeningUnit1 = listOf(part1Question)
        )
        composeTestRule.setContent {
            HanyuMockTheme {
                ListeningExamScreen(
                    session = session,
                    audioState = AudioPlaybackUiState(isPlaying = true, currentLabel = "問題音声"),
                    onSelectAnswer = { _, idx -> selectedOption = idx },
                    onNextStep = {},
                    onPauseClick = {}
                )
            }
        }
        composeTestRule.onNodeWithText("1. 放送内容と一致する文を選びなさい").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("选项 C 内容").performScrollTo().performClick()
        assertEquals(2, selectedOption)
        assertEquals(0, composeTestRule.onAllNodesWithText("环保材料", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun readingAndResultScreens_displayTimerAndEstimatedScore() {
        val part5 = ExamQuestion(
            questionId = "r1",
            setGroupId = "p5_1",
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            part = HskPart.READING_1,
            indexInUnit = 0,
            globalNumber = 46,
            hskLevel = HskLevel.LEVEL_3,
            topic = "语法",
            prompt = "我们明天____开会。",
            options = listOf("一起", "一直", "一定", "一样").mapIndexed { i, t ->
                QuestionOption(('A' + i).toString(), t)
            },
            correctIndex = 0,
            explanationJa = "「一起」が自然。"
        )
        val readingSession = ExamSessionState(
            sessionId = "s2",
            title = "IP",
            mode = ExamMode.MOCK_EXAM,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
            stage = ExamStage.READING_U1,
            readingUnit1 = listOf(part5),
            readingRemainingSeconds = 1302
        )
        composeTestRule.setContent {
            HanyuMockTheme {
                ReadingExamScreen(
                    session = readingSession,
                    showQuestionGrid = false,
                    onSelectAnswer = { _, _ -> },
                    onToggleEliminate = { _, _ -> },
                    onToggleFlag = {},
                    onMoveIndex = {},
                    onOpenGrid = {},
                    onCloseGrid = {},
                    onSubmitUnit = {},
                    onPauseClick = {}
                )
            }
        }
        composeTestRule.onNodeWithText("21:42").assertIsDisplayed()
        composeTestRule.onNodeWithText("我们明天____开会。").assertIsDisplayed()
    }

    @Test
    fun resultScreen_displaysTotalScoreAndPartBreakdown() {
        val completed = ExamSessionState(
            sessionId = "s3",
            title = "HSK6",
            mode = ExamMode.MOCK_EXAM,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
            stage = ExamStage.COMPLETED,
            summary = EstimatedScoreSummary(
                totalScore = 205,
                bandLow = 195,
                bandHigh = 215,
                listeningScore = 65,
                readingScore = 60,
                writingScore = 80,
                writingTaskScores = listOf(78, 82),
                lUnit1Correct = 12,
                lUnit1Total = 16,
                lUnit2Correct = 14,
                lUnit2Total = 24,
                rUnit1Correct = 12,
                rUnit1Total = 20,
                rUnit2Correct = 12,
                rUnit2Total = 20,
                lLevel = HskLevel.LEVEL_6,
                rLevel = HskLevel.LEVEL_6,
                partStats = listOf(PartAccuracyStat(HskPart.LISTENING_1, 6, 8))
            )
        )
        composeTestRule.setContent {
            HanyuMockTheme {
                ExamResultScreen(session = completed, onOpenReview = {}, onGoHome = {})
            }
        }
        composeTestRule.onNodeWithText("205").assertIsDisplayed()
        composeTestRule.onNodeWithText("65 / 100").assertIsDisplayed()
        composeTestRule.onNodeWithText("60 / 100").assertIsDisplayed()
        composeTestRule.onNodeWithText("80 / 100").assertIsDisplayed()
    }
}
