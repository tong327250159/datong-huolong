package com.datong.huolong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 内置规则速查（只做展示，不参与判定）：三栏 = 规则流程 / 结算规则 / 牌型介绍。
 * 0.20.0：传入当前房间玩法 fastLevel（原规则 / 速升规则），只展示对应规则。
 * 0.23.0：改用自适应的 TableInfoDialog 外壳，去掉 AlertDialog + 固定 220dp 滚动区，
 * 横屏矮屏/分屏下标题、页签、正文与关闭键全部可见，正文可完整滚动。
 */
@Composable
fun RulesDialog(fastLevel: Boolean, onDismiss: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("规则流程", "结算规则", "牌型介绍")
    TableInfoDialog(
        title = "攉龙规则速查 · ${if (fastLevel) "速升规则" else "原规则"}",
        onDismiss = onDismiss,
        contentMaxHeight = 520.dp,
        maxDialogWidth = 520.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, label ->
                val active = tab == index
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) HuolongPalette.Panel else HuolongPalette.PanelSoft.copy(alpha = 0.6f))
                        .border(
                            1.dp,
                            if (active) HuolongPalette.GoldBright else HuolongPalette.PanelBorder.copy(alpha = 0.6f),
                            RoundedCornerShape(50),
                        )
                        .clickable { tab = index }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (active) HuolongPalette.GoldBright else HuolongPalette.Muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        when (tab) {
            0 -> {
                RuleItem(
                    "发牌与亮主（边发边亮）",
                    "第一局逐批发牌（每家每批 3 张），发牌过程中即可用大王亮主/反主：" +
                        "1 张大王亮主，2 张及以上反主；反主用最后一张大王的后一张非王牌定主花色。" +
                        "到点无人亮主则整副重发，最多 5 次后以底牌第一张非王的花色兜底。之后各局沿用主花色。",
                )
                RuleItem(
                    "跟牌",
                    "有首家花色必须跟同花色且张数相同；没有该花色可以毙（出主牌同张数）或垫任意副牌/主牌；" +
                        "对子可以拆成两张散牌跟。",
                )
                RuleItem(
                    "摘星 / 栽王（截王）",
                    "底牌可以埋大王，也可扣王：用手上的大王换底牌中同张数的非分牌（5/10/K 不退还，按从小到大退）。" +
                        "只要有人栽王（庄家埋王或玩家扣王），底牌立即对所有人公开，牌桌顶栏「看底」可查看。" +
                        "结算时每埋一张大王，升级方额外 +3 级（覆盖常规升级）。",
                )
                if (fastLevel) {
                    RuleItem(
                        "速升规则（打3 / 打J / 打A·三王）",
                        "① 打 3 必扣 3 个大王：庄家埋底最多埋 3 张分牌（给未埋的大王留足非分牌退回），" +
                            "持王者扣王阶段必须亲自点「全扣」、不能跳过，没点全扣牌局不会开始（在线玩家超时不会代扣；只有托管/离线才自动扣）；3 王入底且赢方应升级时，从 3 直接升到 J（升 8 级、积分 ±80），不再升到 Q。\n" +
                            "② 打 J 时，闲家最终 ≥120 分且赢下最后一轮、最后一手含 J（单/对/三张 J 均可）抠底成功 → 庄家继续坐庄，庄家级别回 3；" +
                            "打 A 时闲家最终 ≥120 分且最后一手含 A 抠底成功 → 庄家继续坐庄，庄家级别回 J（不算打过 A）。闲家 <120 分不触发回退。\n" +
                            "③ 打 J 或 A 时，底牌有 3 个大王且闲家 ≥120 分抠底成功 → 闲家方直接升到 J 并换闲家坐庄（优先于回退）；" +
                            "若闲家当前已达 J 以上，则不走回退、按摘星 3 王正常升级。",
                    )
                } else {
                    RuleItem(
                        "当前玩法：原规则",
                        "本房间由房主选择「原规则」：不启用速升规则——打 3 不强制扣 3 大王，打 J/A 被级牌抠底按常规结算（无回退、无三王直达）。" +
                            "房主可在等待页/整场结束后切换为「速升规则」，开局后锁定。",
                    )
                }
                RuleItem(
                    "机器人测试与托管",
                    "等待页房主点「机器人补位」一键补满空位；机器人自动准备、亮主、埋底、出牌" +
                        (if (fastLevel) "（速升规则下打 3 自动扣全部大王，其余级别跳过扣王）" else "（各阶段按原规则正常亮主/埋底/出牌，扣王阶段跳过）") +
                        "。真人超时 30 秒由服务端托管出牌，也可在牌桌顶栏手动点「托管 / 取消托管」；掉线可带 token 重连回原座位。发牌途中（约 9 秒逐批发牌）拿到大王就能立刻亮主，两张大王可反主；亮主窗口共 15 秒，到点无人亮主则重新发牌。",
                )
            }
            1 -> {
                RuleItem(
                    "过线与庄家",
                    "闲家 ≥120 分过线坐庄；<120 庄家方保底。\n" +
                        "· <120 且未抠底：庄家方升 1 级；\n" +
                        "· <120 且被抠底：庄家不升，闲家坐庄；\n" +
                        "· ≥120 未抠底：闲家坐庄不升；\n" +
                        "· ≥120 且抠底：闲家坐庄升 1 级。",
                )
                RuleItem(
                    "抠底",
                    "闲家赢下最后一轮 = 抠底，底牌分 ×2（无论几张牌抠底都只翻一倍）；" +
                        "0 分不算光头、无特殊规则。",
                )
                RuleItem(
                    "摘星升级",
                    "底牌每有 1 个大王，升级方额外 +3 级并覆盖常规升级。" +
                        "例：闲家 <120 且保底成功，底牌 1 个大王 → 庄家方升 3 级；" +
                        if (fastLevel) {
                            "速升规则下打 3 强制 3 大王在底，不再 +9 到 Q，改为赢方直接升到 J（3→J，升 8 级、积分 ±80）。"
                        } else {
                            "底牌 3 个大王 → 升 9 级（3→Q，本房间为原规则，不强制扣王）。"
                        },
                )
                if (fastLevel) {
                    RuleItem(
                        "速升回退（J / A，须闲家 ≥120）",
                        "打 J 时闲家最终 ≥120 分且用 J 抠底成功 → 庄家继续坐庄、庄家级别回 3；" +
                            "打 A 时闲家最终 ≥120 分且用 A 抠底成功 → 庄家继续坐庄、庄家级别回 J（不结束整场、不算打过 A）。\n" +
                            "触发条件：闲家得分 ≥120 + 闲家赢下最后一轮 + 最后一手含当前级牌（J 或 A）" +
                            "。闲家 <120 分不触发回退；回退局双方不升级、积分不变。",
                    )
                    RuleItem(
                        "速升直达（打 J/A 三王抠底）",
                        "速升规则下打 J 或 A 时，底牌有 3 个大王且闲家 ≥120 分抠底成功 → 闲家方直接升到 J" +
                            "（当前低于 J 时，升幅 = J 减当前级别，积分按实际升幅 ×10），并换闲家坐庄；此条优先于打 J/A 回退。" +
                            "若闲家当前已达 J 或以上，则按摘星 3 王正常升级（+9、封顶 A）。",
                    )
                }
            }
            else -> {
                RuleItem(
                    "基础牌型",
                    "三副牌 4 人，每人 39 张，底牌 6 张，总分 300 分（5=5、10=10、K=10）。" +
                        "单张、对子（两张同点同花色）、三张（三张同点同花色）；没有拖拉机、甩牌、炸弹。",
                )
                RuleItem(
                    "流星（同城游叫法）",
                    "「流星」就是同点同花色的两张或三张牌（对子 / 三张），并非额外牌型；" +
                        "本游戏界面统一显示「对子 / 三张」，规则页标注「流星」别名方便对照同城游。",
                )
                RuleItem(
                    "大小",
                    "主牌：大王 > 小王 > 主级牌 > 副级牌 > 主2 > 副2 > 主花色 A>K>…>3。\n" +
                        "副牌：A>K>Q>J>10>9>8>7>6>5>4>3（不含当局级牌）。同牌型主牌可毙副牌。",
                )
            }
        }
    }
}

@Composable
private fun RuleItem(title: String, body: String) {
    Text(
        text = title,
        modifier = Modifier.padding(top = 6.dp),
        color = HuolongPalette.Gold,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
    )
    Text(
        text = body,
        color = HuolongPalette.Cream,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    )
}