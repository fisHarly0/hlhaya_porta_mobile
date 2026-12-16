package com.hlhaya.porta.ui.chat

import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

/**
 * Dynamic, Claude-style home greeting selector grounded in the device's real local clock.
 * Covers all 24 hours with zero gaps, blends weekday / project / user awareness,
 * and remembers recent picks so consecutive visits never feel stale.
 */
object HomeGreetings {
    private const val RECENT_LIMIT = 8
    private val recent = ArrayDeque<String>()

    fun next(
        defaultGreeting: String,
        projectName: String = "",
        displayName: String = "",
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
    ): String {
        val hour = now.hour // 0..23
        val day = now.dayOfWeek
        val cleanName = displayName.trim().takeIf { it.isNotEmpty() && it.length <= 18 }
        val cleanProject = projectName.trim().takeIf { it.isNotEmpty() && it.length <= 24 }

        val timePool = buildList {
            when (hour) {
                in 0..4 -> {
                    add("夜深了，还在忙什么？")
                    add("凌晨了，手头有什么还没收尾？")
                    add("这么晚了，想理点什么思路？")
                    add("深夜安静，想聊点什么？")
                    add("还没睡吗，有什么我可以帮你的？")
                    cleanName?.let { add("夜深了，$it，还在忙什么？") }
                }
                in 5..8 -> {
                    add("早安，今天打算从哪开始？")
                    add("清晨好，新的一天想先推进什么？")
                    add("起得挺早，今天有什么计划？")
                    add("早上好，先理一理今天的安排？")
                    add("早安，有什么灵感趁热记下来？")
                    cleanName?.let { add("早安，$it，今天从哪件事开始？") }
                }
                in 9..11 -> {
                    add("上午好，手头在推进什么？")
                    add("上午状态正好，想先攻克哪件事？")
                    add("早上好，今天第一件要紧事是什么？")
                    add("上午好，有什么问题需要一起拆解？")
                    add("新的一天，想先从哪块切入？")
                    cleanName?.let { add("上午好，$it，手头在忙什么？") }
                }
                in 12..13 -> {
                    add("中午好，顺便理一理思路吗？")
                    add("午间好，有什么想法想先记下？")
                    add("中午好，下午打算先忙哪件事？")
                    add("午休间隙，想随便聊点什么？")
                    add("中午好，有需要我帮忙整理的吗？")
                    cleanName?.let { add("中午好，$it，下午打算推进什么？") }
                }
                in 14..17 -> {
                    add("下午好，手头在忙什么？")
                    add("午后好，有哪些事想顺一遍？")
                    add("下午好，需要一起看看什么内容？")
                    add("午后节奏正好，想先处理哪项？")
                    add("下午好，有什么卡壳的地方吗？")
                    cleanName?.let { add("下午好，$it，手头在推进什么？") }
                }
                in 18..20 -> {
                    add("晚上好，今天过得怎么样？")
                    add("傍晚好，今天收尾还顺利吗？")
                    add("晚上好，想复盘一下还是开新话题？")
                    add("忙完一天了吗，晚上想聊点什么？")
                    add("晚上好，有什么想法想慢慢展开？")
                    cleanName?.let { add("晚上好，$it，今天过得怎么样？") }
                }
                else -> { // 21..23
                    add("晚间好，睡前想理点什么思路？")
                    add("晚上好，今天还有什么念头没落地？")
                    add("夜色渐深，想轻松聊点什么？")
                    add("晚间安静下来了，有什么想探讨的？")
                    add("快休息了吗，需要我帮你整理点什么？")
                    cleanName?.let { add("晚间好，$it，想聊点什么？") }
                }
            }

            if (day == DayOfWeek.MONDAY && hour in 5..11) {
                add("周一早安，这周想先拿下哪件事？")
                add("新的一周开始了，打算从哪切入？")
            } else if (day == DayOfWeek.FRIDAY && hour in 14..21) {
                add("周五了，收个尾还是聊聊新点子？")
                add("快周末了，今天最后想搞定什么？")
            } else if ((day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) && hour in 8..21) {
                add("周末好，今天想研究点有意思的？")
                add("难得周末，随便聊点什么都可以")
            }
        }

        val contextPool = buildList {
            add(defaultGreeting)
            add("有什么想法想一起理一理？")
            add("最近在琢磨什么有意思的事？")
            add("想从哪个问题切入？")
            add("脑子里刚闪过什么念头？")
            add("今天打算推进哪一小步？")
            add("有什么我可以替你分担的？")
            add("把想法丢过来，我们一起拆解")
            cleanName?.let { add("欢迎回来，$it，想聊点什么？") }
            cleanProject?.let {
                add("继续推进「$it」吗？")
                add("关于「$it」，下一步想看什么？")
            }
        }

        // Strongly prefer time-accurate greetings (70%) so the user always feels live clock awareness,
        // while mixing in calm Claude-style universal/project prompts (30%) for rich variety.
        val preferTime = Random.nextFloat() < 0.70f
        val primary = if (preferTime) timePool else contextPool
        val secondary = if (preferTime) contextPool else timePool

        val pick = synchronized(recent) {
            val freshPrimary = primary.filterNot { it in recent }
            val chosen = when {
                freshPrimary.isNotEmpty() -> freshPrimary[Random.nextInt(freshPrimary.size)]
                else -> {
                    val freshSecondary = secondary.filterNot { it in recent }
                    if (freshSecondary.isNotEmpty()) {
                        freshSecondary[Random.nextInt(freshSecondary.size)]
                    } else {
                        primary[Random.nextInt(primary.size)]
                    }
                }
            }
            recent.addLast(chosen)
            while (recent.size > RECENT_LIMIT) recent.removeFirst()
            chosen
        }
        return pick
    }
}
