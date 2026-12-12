package com.hanyumock.hsk.ui.exam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanyumock.hsk.R
import com.hanyumock.hsk.domain.model.EstimatedScoreSummary
import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.ui.components.AccuracyProgressRow
import com.hanyumock.hsk.ui.components.HanyuMockTopBar
import com.hanyumock.hsk.ui.components.StatusPill
import com.hanyumock.hsk.ui.components.TopBarIconButton
import com.hanyumock.hsk.ui.theme.AppColors
import com.hanyumock.hsk.ui.theme.TabularNumberStyle

private object ResultThresholds {
    const val AMBER_PERCENT = 75
}

@Composable
internal fun ExamResultScreen(session: ExamSessionState, onOpenReview: () -> Unit, onGoHome: () -> Unit) {
    val summary = session.summary ?: return
    val wrongCount = (summary.totalQuestions - summary.totalCorrect).coerceAtLeast(0)
    val accPct = if (summary.totalQuestions == 0) {
        0.0
    } else {
        (summary.totalCorrect * 100.0) / summary.totalQuestions
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        containerColor = AppColors.Background,
        topBar = {
            HanyuMockTopBar(
                title = "模試結果サマリー",
                subtitle = "${session.title} · ${summary.totalQuestions}問 完了",
                actions = {
                    TopBarIconButton(
                        icon = Icons.Default.Home,
                        contentDescription = stringResource(R.string.cd_home),
                        onClick = onGoHome
                    )
                }
            )
        },
        bottomBar = { ResultReviewBottomBar(wrongCount = wrongCount, onOpenReview = onOpenReview) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OverallScoreHeroCard(summary = summary, accPct = accPct)
            SectionScoreBreakdownRow(summary = summary)
            WritingScoreCard(summary = summary)
            PartAccuracyBreakdownCard(summary = summary)
        }
    }
}

@Composable
private fun ResultReviewBottomBar(wrongCount: Int, onOpenReview: () -> Unit) {
    Surface(color = AppColors.Surface) {
        Column {
            HorizontalDivider(color = AppColors.Border)
            Button(
                onClick = onOpenReview,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary)
            ) {
                Icon(ImageVector.vectorResource(com.hanyumock.hsk.R.drawable.ic_menu_book), contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("解説・復習モードへ進む（誤答 ${wrongCount}問）", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OverallScoreHeroCard(summary: EstimatedScoreSummary, accPct: Double) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(AppColors.PrimaryDark, AppColors.PrimaryDeep)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("推定総合スコア / 300", fontSize = 13.sp, color = Color(0xFFCBD5E1), fontWeight = FontWeight.SemiBold)
                StatusPill(
                    text = if (summary.passed) {
                        "合格ライン 180 以上"
                    } else {
                        "合格ラインまで ${(summary.passLine - summary.totalScore).coerceAtLeast(
                            0
                        )} 点"
                    },
                    containerColor = if (summary.passed) Color(0xFF065F46) else Color(0xFF7C2D12),
                    contentColor = Color(0xFFECFDF5)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${summary.totalScore}",
                    fontSize = 36.sp,
                    color = AppColors.OnPrimary,
                    style = TabularNumberStyle
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "推定レンジ ${summary.bandLow}–${summary.bandHigh}",
                        fontSize = 12.sp,
                        color = Color(0xFF93C5FD),
                        style = TabularNumberStyle
                    )
                    Text(
                        text = "正答 ${summary.totalCorrect} / ${summary.totalQuestions}問 (${"%.1f".format(accPct)}%)",
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0),
                        style = TabularNumberStyle
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionScoreBreakdownRow(summary: EstimatedScoreSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionScoreCard(
            title = "Listening",
            score = summary.listeningScore,
            u1Correct = summary.lUnit1Correct,
            u1Total = summary.lUnit1Total,
            u2Correct = summary.lUnit2Correct,
            u2Total = summary.lUnit2Total,
            tierLevel = summary.lLevel.level,
            accentColor = AppColors.Teal,
            modifier = Modifier.weight(1f)
        )
        SectionScoreCard(
            title = "Reading",
            score = summary.readingScore,
            u1Correct = summary.rUnit1Correct,
            u1Total = summary.rUnit1Total,
            u2Correct = summary.rUnit2Correct,
            u2Total = summary.rUnit2Total,
            tierLevel = summary.rLevel.level,
            accentColor = AppColors.Primary,
            modifier = Modifier.weight(1f)
        )
        WritingSummaryScoreCard(summary = summary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun WritingSummaryScoreCard(summary: EstimatedScoreSummary, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Writing", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Violet)
            Text(
                "${summary.writingScore} / 100",
                fontSize = 18.sp,
                color = AppColors.TextPrimary,
                style = TabularNumberStyle
            )
            Text(
                text = if (summary.writingTaskScores.isEmpty()) "未採点" else "AI採点",
                fontSize = 12.sp,
                color = AppColors.TextSecondary,
                style = TabularNumberStyle
            )
            Text(
                text = if (summary.writingTaskScores.isEmpty()) {
                    "書写なし"
                } else {
                    summary.writingTaskScores.mapIndexed { idx, s -> "第${81 + idx}問 $s" }.joinToString(" · ")
                },
                fontSize = 11.sp,
                color = AppColors.TextMuted,
                style = TabularNumberStyle
            )
        }
    }
}

@Composable
private fun WritingScoreCard(summary: EstimatedScoreSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.VioletBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("书写（作文）の AI 採点", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
            if (summary.writingTaskScores.isEmpty()) {
                Text(
                    "書写の採点結果がありません。復習画面から再採点できます。",
                    fontSize = 12.sp,
                    color = AppColors.TextMuted
                )
            } else {
                summary.writingTaskScores.forEachIndexed { idx, score ->
                    Text(
                        "第${81 + idx}問: $score / 100",
                        fontSize = 12.sp,
                        color = AppColors.Violet,
                        style = TabularNumberStyle
                    )
                }
                summary.writingFeedbackJa.forEach { feedback ->
                    Text(feedback, fontSize = 12.sp, lineHeight = 18.sp, color = AppColors.TextSecondary)
                }
            }
            Text(
                "CTI は HSK 3.0 の合格点を公表していないため、180点は HSK 2.0 の 60% 基準を参考値として表示しています。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = AppColors.TextMuted
            )
        }
    }
}

@Composable
private fun PartAccuracyBreakdownCard(summary: EstimatedScoreSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "パート別正答率（計 ${summary.totalCorrect} / ${summary.totalQuestions}問）",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            summary.partStats.forEach { stat ->
                val isListening = stat.part.section == ExamSection.LISTENING
                val barColor = when {
                    isListening && stat.accuracyPercent < ResultThresholds.AMBER_PERCENT -> AppColors.Amber
                    isListening -> AppColors.Teal
                    else -> AppColors.Primary
                }
                AccuracyProgressRow(
                    partLabel = stat.part.labelJa,
                    detailText = "${stat.correctCount} / ${stat.totalCount}",
                    percent = stat.accuracyPercent,
                    barColor = barColor
                )
            }
        }
    }
}

@Composable
private fun SectionScoreCard(
    title: String,
    score: Int,
    u1Correct: Int,
    u1Total: Int,
    u2Correct: Int,
    u2Total: Int,
    tierLevel: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val totalCorrect = u1Correct + u2Correct
    val totalQuestions = u1Total + u2Total
    val pct = if (totalQuestions == 0) 0.0 else (totalCorrect * 100.0) / totalQuestions
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
            Text("$score / 100", fontSize = 18.sp, color = AppColors.TextPrimary, style = TabularNumberStyle)
            Text(
                text = "$totalCorrect/${totalQuestions}問 · ${"%.1f".format(pct)}%",
                fontSize = 12.sp,
                color = AppColors.TextSecondary,
                style = TabularNumberStyle
            )
            Text(
                text = if (u2Total > 0) "前半 ${u1Correct}問 · 後半 ${u2Correct}問 (Lv.$tierLevel)" else "パート演習",
                fontSize = 12.sp,
                color = AppColors.TextMuted,
                style = TabularNumberStyle
            )
        }
    }
}
