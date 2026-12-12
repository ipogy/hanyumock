package com.hanyumock.hsk.data.remote.gemini

import com.hanyumock.hsk.domain.engine.PassageSetSpec
import com.hanyumock.hsk.domain.engine.TopicDiversityEngine
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.MandarinVoice

/**
 * Prompt templates for each HSK Level 6 part.
 *
 * The instructions encode item-writing patterns observed in official-style papers: what each part
 * measures, how the correct option paraphrases the source, and how distractors are built. No
 * official question text is reproduced.
 */
object GeminiPromptFactory {
    private const val CLICHE_GUARD =
        "不要反复使用「小明」「李华」「老师让学生交作业」「周末去公园」这类课本陈词；" +
            "请写真实的当代中国人、职业、地名与细节，允许出现具体机构、年份与数字（虚构但不违背常识）。"

    private const val DISTRACTOR_RULES =
        "干扰项必须只错一个维度，并保持句式与长度接近正确项：" +
            "①主语/动作执行者偷换 ②数量、时间或范围被改动 ③因果或先后顺序倒置 " +
            "④把文中否定的观点写成肯定（或反之） ⑤加入文中未提及的比较或评价 ⑥把局部细节扩大成整体结论。"

    private const val PARAPHRASE_RULE =
        "正确项要用同义改写或概括来表达原文，不允许整句照抄听力/阅读原文；" +
            "改写后仍必须能被原文唯一支持。禁止使用「都」「一定」「完全」「从来」等绝对化表述，除非原文明确如此。"

    private const val DIFFICULTY_RULE =
        "难度按 HSK 六级：允许出现书面语、四字成语、近义动词辨析与多层修饰；" +
            "但每句只能有一个理解难点，不要用生僻专名或方言阻碍理解。"

    val systemInstruction: String = """
        你是资深 HSK（汉语水平考试）六级命题专家，负责编写「HSK 六级 听读模拟」题目。
        要求：
        1. 只输出符合指定 JSON Schema 的严格 JSON，不要添加多余文字。
        2. 所有题干、选项、听力原文一律使用自然、规范的现代标准汉语（简体中文）。
        3. 每道题必须只有一个毫无歧义的正确选项，其余为看似合理但明确错误的干扰项。
        4. 所有日语译文和解析必须准确、自然、简洁，面向日本学习者。
        5. 不要在 text 字段内写「(A)」「A.」等选项前缀，选项顺序会在生成后被打乱。
        6. 在 explanationJa 中不要用「选项A」「B项」等字母指代，请直接引用该选项的实际中文词语。
        7. 拼音字段使用带声调的汉语拼音，如「nǐ hǎo」。
        8. 追求话题和场景的多样性。$CLICHE_GUARD
    """.trimIndent()

    // ---------------------------------------------------------------------
    // Listening Part 1 — 内容一致（陈述文4択）
    // ---------------------------------------------------------------------
    fun listeningDialoguePrompt(
        count: Int,
        level: HskLevel,
        isPartOne: Boolean,
        voices: List<MandarinVoice>,
        avoidTopics: List<String>
    ): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        val domains = TopicDiversityEngine.pickDomains(count, avoidTopics)
        val partLabel = if (isPartOne) {
            "听力第一部分（听短文，选出与内容一致的一项）"
        } else {
            "听力问答"
        }
        return """
            生成 $count 道 HSK 3.0 六级 $partLabel 题目，每题 4 个选项 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            话题依次为：${domains.joinToString(" | ")}。
            说话人音色轮换：${voices.joinToString { it.code }}。
            避免重复：${formatAvoidList(avoidTopics)}。

            语料要求：
            - prompt 是一段 80〜130 字的短文，介绍一个真实的社会现象、生活变化、研究发现或地方做法。
            - 结构：第一句点明话题；中间给 2〜3 个具体信息（人物、数字、做法、原因）；最后一句给结论或态度。
            - 不要写成问答对话，也不要出现「请选择」之类的题干。
            - prompt 中不得出现「男：」「女：」等说话人标签（会被直接朗读）。
            - 语料中必须有一个可被同义改写的关键句，作为正确答案的依据。

            选项要求（4 个陈述句，贴在试卷上，不朗读）：
            - 正确项：对关键句的同义改写（概括或换词），语义与原文完全一致。
            - 3 个干扰项按以下方式各取一种：改一个数字/时间；换掉动作执行者；把原因和结果对调；加入原文没有的比较。
            - 四个选项长度接近，均为完整陈述句，不使用问句。
            - $DISTRACTOR_RULES
            - $PARAPHRASE_RULE

            explanationJa 必须指出正确项对应原文的哪一句，以及一个典型干扰项错在哪里。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Listening Part 3 — 采访（3.0）/ 长对话
    // ---------------------------------------------------------------------
    fun conversationSetPrompt(
        level: HskLevel,
        domain: String,
        voices: List<MandarinVoice>,
        includeGraphic: Boolean,
        avoidTopics: List<String>,
        questionCount: Int = 4
    ): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 1 组 HSK 六级「听力采访」题组 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            访谈主题：$domain。
            说话人：主持人 + 嘉宾两人，身份、性别与音色明显不同（${voices.joinToString(" / ") { it.code }}）。

            结构要求：
            - 8〜12 个问答轮次，主持人负责推进话题，嘉宾承担 70% 以上的信息量。
            - 访谈顺序：身份/缘起 → 具体做法或困难 → 一个转折或纠正 → 观点/建议/下一步。
            - 嘉宾要说出 1 处「很多人以为……但我认为……」式的纠正，用于设计观点题。
            - 主持人可以提出一个带预设的追问，答案在嘉宾的否定或补充里。
            - turns[].text 只能是发言内容本身。不得包含「主持人：」「嘉宾：」等说话人标签或姓名（会被直接朗读）。

            设问要求（共 $questionCount 题，题目顺序与录音顺序一致）：
            - 题 1：嘉宾为什么做这件事 / 缘起（REASON）。
            - 题 2：具体做法、困难或判断标准（DETAIL）。
            - 题 3：嘉宾的观点或对某种说法的纠正（ATTITUDE）。
            - 题 4：下一步计划、建议，或「关于嘉宾可以知道什么」（INFERENCE / NEXT_ACTION）。
            - questionCategory 严格按上述顺序填写，不得全部使用 DETAIL。
            - 设问只问嘉宾的话，不问主持人的介绍；答案必须落在嘉宾的回答里。
            - 每个选项 6〜12 字，正确项为同义概括，干扰项分别取自：主持人的话、嘉宾提到又否定的看法、常识但文中没说的内容。
            - $DISTRACTOR_RULES
            - $PARAPHRASE_RULE

            hasGraphic 必须为 $includeGraphic。
            ${if (includeGraphic) {
            "附带一个 3〜5 行表格（时刻、价格、地点等），并让其中 1 题必须结合表格才能作答。"
        } else {
            "graphic 设为 null。"
        }}
            evidenceQuote 必须是访谈原文的完整子串。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Listening Part 2 — 长文（说明・叙述）
    // ---------------------------------------------------------------------
    fun monologueSetPrompt(
        level: HskLevel,
        domain: String,
        voice: MandarinVoice,
        includeGraphic: Boolean,
        avoidTopics: List<String>,
        questionCount: Int = 4
    ): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 1 组 HSK 六级「听力第二部分（长文）」题组 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            内容主题：$domain。 说话人音色：${voice.code}。

            语料要求：
            - 4〜8 个连贯段落，总长 400〜600 字，一人讲述，语体为说明或叙述。
            - 开头 1 句点题，中间给出 2〜4 个具体事例或数据，结尾给出总结或评价。
            - 必须包含 1 个「举例说明」的段落，用于设计「举这个例子是想说明什么」。
            - 允许出现 2〜3 个数字（年份、数量、比例），但只有一个与设问相关。
            - speechCategory 从 VOICEMAIL / ANNOUNCEMENT / BROADCAST / TOUR_GUIDE / MEETING_EXCERPT / TALK 中选择。

            设问要求（共 $questionCount 题，按录音顺序）：
            - MAIN_TOPIC：这段话主要讲什么 / 说话人的主要目的是什么。
            - DETAIL：某个数字、条件或做法的具体内容。
            - EXAMPLE_PURPOSE：文中举某个例子是想说明什么。
            - ATTITUDE 或 INFERENCE：说话人对某现象的态度，或由结尾可推出什么。
            - questionCategory 按上述四类分布，不得重复同一类。
            - 正确项必须同义改写，不得照抄原句；干扰项按「改数字、换对象、因果倒置、加入未提及信息」构造。
            - $DISTRACTOR_RULES
            - $PARAPHRASE_RULE

            hasGraphic 必须为 $includeGraphic。
            ${if (includeGraphic) {
            "附带一个 3〜5 行表格，并让其中 1 题必须结合表格才能作答。"
        } else {
            "graphic 设为 null。"
        }}
            evidenceQuote 必须是原文的完整子串。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Reading Part 1 — 词语填空
    // ---------------------------------------------------------------------
    fun readingFillPrompt(
        count: Int,
        level: HskLevel,
        grammarCategories: List<String>,
        domains: List<String>,
        avoidTopics: List<String> = emptyList()
    ): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 $count 道 HSK 六级「阅读·词语填空」题目 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            每题场景：${domains.joinToString(" | ")}。
            考查点依次为：${grammarCategories.joinToString(" | ")}。

            题目要求：
            - sentenceWithBlank 是 25〜45 字的完整语境（一个句子或两个短分句），空栏统一写作「____」。
            - 空栏处只能填一个词（2〜4 字），填入后句子必须语法正确、语义自然。
            - 4 个选项必须词性相同、字数接近，且都能与空栏前的成分搭配，靠语义或固定搭配区分。
            - 正确项与干扰项构成以下关系之一：近义动词语义轻重不同；动宾搭配只有一个成立；关联词搭配错误；量词/介词误用；成语褒贬色彩不符。
            - 干扰项不得是生僻词，必须是六级学习者见过的常见词。
            - $DISTRACTOR_RULES

            translationJa 是整句的自然日语翻译；explanationJa 说明正确项为何成立、最像的干扰项为何不成立；
            distractorNotesJa 用一句话点出主要干扰项的搭配问题。
            grammarCategory 从 ${grammarCategories.joinToString(" / ")} 中取值。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Reading Part 2 — 句子填空（共通6択・5空欄）
    // ---------------------------------------------------------------------
    fun sentenceFillSetPrompt(level: HskLevel, domain: String, avoidTopics: List<String>): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 1 组 HSK 六级「阅读·句子填空」题组 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            话题：$domain。

            篇章要求：
            - 一篇 350〜550 字的连贯短文，主题可以是人物故事、地方变化、职场观察或科普说明。
            - 文中用 [1][2][3][4][5] 标出 5 个空位，每个空位恰好一个标记。
            - 5 个空位必须依赖「代词指代、话题承接、逻辑连接、时间顺序」中的一种线索才能唯一确定。

            选项要求（6 个候选句，A〜F）：
            - 5 个句子分别对应 5 个空位，1 个句子是多余的。
            - 多余项必须语法通顺、与全文主题相关，但放入任何空位都会破坏衔接（例如指代对象不存在、逻辑转折不成立）。
            - 6 个选项长度接近（15〜30 字），句式相似，避免通过长度或标点猜答案。
            - 不得把正确答案写成原文已有的整句。

            answers 要求：
            - markerNumber 为 1〜5，correctOptionIndex 指向 options 的下标，5 个答案互不重复。
            - explanationJa 说明该空位的衔接线索（指代/转折/时间/因果），并指出多余项为何放不进去。

            vocabulary 给出 3〜6 个六级词汇。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Reading Part 3 — 長文読解
    // ---------------------------------------------------------------------
    fun readingPassagePrompt(
        spec: PassageSetSpec,
        level: HskLevel,
        domain: String,
        avoidTopics: List<String>,
        preferredDocFormat: String = TopicDiversityEngine.pickPassageFormat(0)
    ): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 1 组 HSK 六级「阅读·长文読解」题组 [Variation #$seed]。
            passageSetType：${spec.passageSetType}（${spec.passageCount} 篇材料，${spec.questionCount} 道题）。
            目标水平：${level.title}（${level.bandLabel}）。
            场景：$domain。 主要材料类型：$preferredDocFormat。

            篇章要求：
            - 每篇 350〜600 字，写成真实的报道、说明或评论，有具体人物、地点、数字与引语。
            - 开头点出现象或问题，中间给出做法、数据或不同人的看法，结尾给出结果或评价。
            - 允许 1 处「有人说……但实际情况是……」的转折，用于设计推断题。
            - 不要写成教科书式的说明文，避免通篇定义与罗列。

            设问要求：
            - 题目顺序与文章顺序一致。
            - 每篇的四题覆盖：DETAIL（细节）、INFERENCE（可推出什么）、MAIN_TOPIC/ATTITUDE（主旨或态度）、以及 1 道「关于……可以知道什么」的综合题。
            - 正确项必须同义改写原文，不得整句照抄。
            - 干扰项按以下方式构造：绝对化（都/一定/完全）、因果倒置、把他人观点写成作者观点、加入文中未提及的比较。
            - $DISTRACTOR_RULES
            - $PARAPHRASE_RULE
            ${if (spec.passageCount >= 2) {
            "至少 1 道题需要综合两篇材料的信息（跨材料题），并用 evidenceDocIndex 标明依据文档。"
        } else {
            "evidenceDocIndex 固定为 0。"
        }}
            evidenceQuote 必须是原文的完整子串。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Reading Part 1 (HSK 2.0) — 病句
    // ---------------------------------------------------------------------
    fun readingErrorBatchPrompt(count: Int, level: HskLevel, domains: List<String>, avoidTopics: List<String>): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        return """
            生成 $count 道 HSK 2.0 六级「阅读第一部分（病句）」题目 [Variation #$seed]。
            目标水平：${level.title}（${level.bandLabel}）。
            场景参考：${domains.joinToString(" | ")}。

            题型要求：
            - 每题给 4 个相互独立的句子（options），其中恰好 1 句有语病，另外 3 句必须完全正确。
            - 正确句也要写得较长、较复杂（25〜45 字），不能让考生只凭「最短或最简单」就排除。
            - 错误句只能有 1 处错误，不能同时出现两种问题。

            病句类型按官方真题的比例分配（$count 题的整体分布）：
            - 词语使用不当（近义词、关联词、介词误用）：约 2 成
            - 成分冗余（语义重复、约……左右、程度词叠加）：约 2 成
            - 成分缺失（通过/经过……使……导致缺主语、缺谓语或宾语）：约 2 成
            - 语序不当（状语位置、多层定语顺序、时间状语在地点状语前）：约 2 成
            - 搭配不当（动宾、主谓、修饰语与中心语）：约 1 成
            - 句式杂糅、逻辑不通、指代不明：合计约 1 成
            - 前几题用 20〜30 字的短句，后几题逐渐加长到 40〜50 字，整体由易到难。

            字段要求：
            - correctIndex 指向有语病的那一句。
            - errorType 用简短中文标注类型（如「成分残缺」「语序不当」）。
            - correctedSentence 给出只改一处后的正确句子。
            - explanationJa 用日语说明病因，并指出是哪一处搭配/成分/语序出了问题。

            避免重复话题：${formatAvoidList(avoidTopics)}。
            $DIFFICULTY_RULE
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Writing — HSK 3.0 第81・82問
    // ---------------------------------------------------------------------
    fun writingTaskSetPrompt(avoidTopics: List<String>): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        val domains = TopicDiversityEngine.pickDomains(2, avoidTopics)
        return """
            生成 HSK 3.0 六级「书写」部分的 2 道题 [Variation #$seed]。
            场景参考：${domains.joinToString(" / ")}。

            第 81 题（PRACTICAL_TEXT）：
            - 设定一个真实的职场、校园或社区场景，要求写一则通知、邮件、留言或申请。
            - promptZh 必须交代：写给谁、为什么写、必须包含哪些信息。
            - requirements 列出 3〜4 条具体条件（对象、时间地点、必须说明的事项、语气）。
            - minChars = 150。
            - referenceAnswer 是一篇 180〜250 字、格式正确、语气得体的范文。

            第 82 题（OPINION_ESSAY）：
            - 给出一个有讨论空间的社会、学习或职场话题，正反两方都能成立。
            - promptZh 要求表明立场并用理由和例子支撑。
            - requirements 列出 3〜4 条（明确观点、2 个以上理由、结合具体例子、不要写成两方各说一半）。
            - minChars = 300。
            - referenceAnswer 是 350〜450 字的范文：开头表明立场，中间两段各一个理由和例子，结尾重申观点。

            两题的 keyPoints 写出阅卷时会关注的结构与内容要点。
            避免重复话题：${formatAvoidList(avoidTopics)}。
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Writing — HSK 2.0 缩写
    // ---------------------------------------------------------------------
    fun writingSummaryTaskPrompt(avoidTopics: List<String>): String {
        val seed = TopicDiversityEngine.freshSeedTag()
        val domain = TopicDiversityEngine.pickDomains(1, avoidTopics).first()
        return """
            生成 1 道 HSK 2.0 六级「书写（缩写）」题 [Variation #$seed]。
            题材：$domain。

            原文要求：
            - sourceText 是一篇 600〜900 字的叙事性中文文章，包含明确的人物、时间、起因、经过、转折和结果。
            - 事件要有具体细节（数字、地点、对话），但不要出现真实机构或真实人物姓名。
            - 文章结尾要有一个可以概括的主题或结果，便于考生缩写。

            其他字段：
            - sourceTranslationJa 是该文章的自然日语译文。
            - promptJa 是面向日本学习者的日语指示：10 分钟默读后原文收回，不能做笔记；35 分钟内写约 400 字的缩写，自拟标题，只复述内容，不加入自己的观点。
            - keyPoints 列出缩写必须保留的 5〜6 个要素（人物、起因、关键转折、结果、主题）。
            - referenceAnswer 是一篇约 400 字、保留上述要素、不含评论的缩写范文。

            避免重复话题：${formatAvoidList(avoidTopics)}。
            $CLICHE_GUARD
        """.trimIndent()
    }

    // ---------------------------------------------------------------------
    // Writing grading
    // ---------------------------------------------------------------------
    fun writingGradePrompt(taskTitleZh: String, requirements: List<String>, minChars: Int, answer: String): String = """
        你是 HSK 六级书写科目的阅卷官。请按下面的评分量表给考生作文打分（0〜100），并给出日语反馈。

        题目：$taskTitleZh
        要求：${requirements.joinToString(" / ")}
        最低字数：$minChars 字

        评分量表（合计 100 分）：
        1. 内容完成度（40 分）：是否回应题目全部要求，是否包含所有必写信息；缺一项扣 8〜12 分。
        2. 结构与衔接（20 分）：分段是否合理，连接词与指代是否自然，是否有开头和结尾。
        3. 语法与词汇（30 分）：语法错误每处扣 3〜5 分；词汇单一或搭配错误酌情扣分；出现六级水平的成语或书面表达可加分。
        4. 字数与格式（10 分）：明显不足最低字数扣 5〜10 分；通知/邮件缺少称呼或落款扣 3〜5 分。

        判定规则：
        - 只给整数分，不要给区间。
        - 如果作文完全跑题或几乎为空，分数应在 20 分以下。
        - 不要因为观点与你不一致而扣分，只看语言与任务完成度。

        输出要求：
        - feedbackJa：3〜5 句日语总评，先肯定，再指出最影响分数的问题。
        - strengthsJa：1〜3 条具体的优点（引用考生原句）。
        - improvementsJa：1〜4 条可操作的改进建议（引用考生原句并说明怎么改）。
        - correctedText：修改后的中文全文（保留考生原意，只改语言错误）。
        - modelAnswer：一篇符合题目要求的高分范文。

        考生作文：
        $answer
    """.trimIndent()

    fun solverValidationPrompt(question: ExamQuestion): String {
        val passageContext = if (question.passages.isNotEmpty()) {
            question.passages.joinToString("\n\n") { "${it.docLabel}\n${it.bodyText}" }
        } else if (question.listeningTurns.isNotEmpty()) {
            question.listeningTurns.joinToString("\n") { "${it.speakerId}: ${it.text}" }
        } else {
            ""
        }
        val choicesText = question.options.mapIndexed { idx, opt ->
            "[$idx] (${opt.label}) ${opt.text}"
        }.joinToString("\n")

        return """
            独立解答下面这道 HSK 题，不要参考任何提示。判断是否只有一个选项明确正确。
            材料：
            $passageContext

            题目：${question.prompt}
            选项：
            $choicesText
        """.trimIndent()
    }

    private fun formatAvoidList(avoidTopics: List<String>): String =
        avoidTopics.take(MAX_AVOID_ITEMS).ifEmpty { listOf("（无）") }.joinToString(" | ")

    private const val MAX_AVOID_ITEMS = 12
}
