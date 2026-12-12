package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.MandarinVoice
import kotlin.random.Random

/** Chinese-life micro-scenarios, grammar focuses, document formats, and cliché guards. */
object TopicDiversityEngine {
    private val concreteScenarios = listOf(
        "社区菜市场里顾客询问蔬菜价格并讨价还价",
        "大学生在图书馆预约小组讨论室",
        "快递员打电话通知收件人下楼取包裹",
        "公司同事商量周末团建去哪里",
        "餐厅服务员向客人推荐今日特色菜",
        "房东带租客看一套两居室公寓",
        "医院挂号处病人询问专家门诊时间",
        "地铁站里乘客向工作人员问换乘路线",
        "健身房前台介绍月卡和私教课程",
        "银行柜台办理定期存款和手机银行",
        "火车站售票窗口改签高铁车票",
        "手机店店员演示新款手机拍照功能",
        "咖啡店里朋友讨论下周旅行计划",
        "学校家长会老师反馈孩子学习情况",
        "外卖骑手联系顾客确认送餐地址",
        "便利店顾客退换过期的牛奶",
        "公司会议室里主管安排季度项目分工",
        "旅行社顾问介绍云南五日游行程",
        "小区物业通知业主停水检修时间",
        "理发店顾客描述想要的发型",
        "电影院售票员推荐正在上映的喜剧片",
        "网上购物客服处理尺码不合适的退货",
        "驾校教练提醒学员科目二考试注意事项",
        "博物馆讲解员介绍青铜器展览",
        "机场值机柜台询问行李托运规定",
        "超市收银员提醒顾客会员积分活动",
        "公司前台接待来访客户并联系负责人",
        "邻居商量楼道公共区域清洁轮值",
        "诊所护士提醒病人按时服药",
        "茶馆老板介绍新到的龙井茶",
        "共享单车用户反映扫码失败",
        "招聘会上求职者询问岗位要求",
        "快递驿站工作人员寻找滞留包裹",
        "餐厅客人投诉上菜太慢",
        "房东和租客协商维修空调",
        "同学之间借笔记并约定复习时间",
        "社区志愿者招募垃圾分类指导员",
        "酒店前台办理提前入住",
        "花店顾客订制生日花束",
        "办公室同事讨论会议室投影仪故障"
    )

    private val dialogueInteractionAngles = listOf(
        "WH 疑问句，需要根据回答判断具体时间、地点或人物",
        "是非疑问句，回答带有委婉的否定或补充说明",
        "选择疑问句，回答选择其中一项并说明理由",
        "间接请求（请问 / 能不能 / 麻烦你），回答表示同意或改约",
        "数字、价格或时间信息，需要辨别相近的干扰项",
        "方向、位置描述，需要判断说话人最终要去哪里",
        "建议或邀请，回答表示接受、拒绝或另提方案",
        "陈述句后的自然回应，需要理解说话人的言外之意"
    )

    private val readingFillCategories = listOf(
        "MEASURE_WORD",
        "ASPECT_PARTICLE",
        "COMPLEMENT",
        "BA_CONSTRUCTION",
        "BEI_CONSTRUCTION",
        "CONJUNCTION",
        "ADVERB",
        "PREPOSITION",
        "WORD_ORDER",
        "SYNONYM",
        "ANTONYM",
        "IDIOM"
    )

    private val passageDocumentFormats = listOf(
        "NOTICE",
        "EMAIL",
        "CHAT_THREAD",
        "ARTICLE",
        "ADVERTISEMENT",
        "SCHEDULE_OR_TABLE",
        "MENU_OR_RECEIPT",
        "WEBPAGE"
    )

    fun pickDomains(count: Int, avoidTopics: List<String>, random: Random = Random.Default): List<String> {
        val avoidLower = avoidTopics.map { it.lowercase() }
        val fresh = concreteScenarios.filterNot { scenario ->
            val words = scenario.split(' ', '、', '，', '。').filter { it.length >= MIN_MATCH_WORD_LEN }
            avoidLower.any { prev -> words.count { w -> prev.contains(w) } >= 2 }
        }
        val pool = (if (fresh.size >= count) fresh else concreteScenarios).shuffled(random)
        return List(count) { idx -> pool[idx % pool.size] }
    }

    fun pickDialogueInteractions(count: Int, random: Random = Random.Default): List<String> {
        val shuffled = dialogueInteractionAngles.shuffled(random)
        return List(count) { idx -> shuffled[idx % shuffled.size] }
    }

    fun pickReadingFillCategories(count: Int, random: Random = Random.Default): List<String> {
        val shuffled = readingFillCategories.shuffled(random)
        return List(count) { idx -> shuffled[idx % shuffled.size] }
    }

    fun pickPassageFormat(index: Int, random: Random = Random.Default): String =
        passageDocumentFormats[(index + random.nextInt(passageDocumentFormats.size)) % passageDocumentFormats.size]

    fun balancedVoices(count: Int, random: Random = Random.Default): List<MandarinVoice> {
        val base = MandarinVoice.entries.shuffled(random)
        return List(count) { idx -> base[idx % base.size] }
    }

    fun freshSeedTag(random: Random = Random.Default): Int = random.nextInt(MIN_SEED, MAX_SEED)

    private const val MIN_MATCH_WORD_LEN = 2
    private const val MIN_SEED = 100_000
    private const val MAX_SEED = 999_999
}
