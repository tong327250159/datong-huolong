import type { Rank } from './cards';
import type { Ruleset } from './rules';
import { nextSeat, opposite, teamOf, type Seat, type TeamId } from './types';

export interface SettleInput {
  /** 闲家吃到的墩分（不含抠底） */
  xianTrickPoints: number;
  /** 最后一墩是否由闲家赢 */
  laodi: boolean;
  /** 底牌分（6 张底牌里 5/10/K 的分数） */
  bottomPoints: number;
  /** 底牌里的大王数（含埋底埋入的与扣王扣入的） */
  bigJokersInBottom: number;
  dealerSeat: Seat;
  /** 两队当前级别，索引 = 队号 */
  levels: [Rank, Rank];
  /** 最后一轮赢家打出的牌点数（用于 J/A 级牌抠底回退速升规则） */
  laodiWinningRanks?: readonly Rank[];
}

export type UpgradeReason = 'normal' | 'zhaixing' | 'none' | 'rollback' | 'fast';

export interface LevelRollback {
  /** 被回退的是庄家方 */
  team: TeamId;
  /** 回退前庄家打的级牌（J 或 A） */
  from: Rank;
  /** 回退后庄家重新打的级牌（3 或 J） */
  to: Rank;
  /** 闲家抠底所用的级牌（等于 from） */
  card: Rank;
}

/** 速升直达：打 3 三王入底 → 赢方直接升 J；打 J/A 三王抠底成功 → 闲家直接升 J */
export type FastPromotionTrigger = 'level3-jokers' | 'triple-joker-laodi';

export interface LevelPromotion {
  /** 直接升级的受益方 */
  team: TeamId;
  from: Rank;
  to: Rank;
  trigger: FastPromotionTrigger;
}

export interface SettleResult {
  dealerTeam: TeamId;
  xianTeam: TeamId;
  xianFinal: number;
  winnerTeam: TeamId;
  newDealerSeat: Seat;
  newDealerTeam: TeamId;
  upgradeLevels: number;
  upgradeReason: UpgradeReason;
  levels: [Rank, Rank];
  scoreChanges: [number, number];
  matchOver: boolean;
  matchWinner?: TeamId;
  /** 速升回退（庄家打 J 被闲家 J 抠底回 3 / 打 A 被闲家 A 抠底回 J） */
  levelRollback?: LevelRollback;
  /** 速升直达（打 3 三王入底 / 打 J 或 A 三王抠底成功 → 直接升 J） */
  fastPromotion?: LevelPromotion;
}

function advanceLevel(level: Rank, by: number, rules: Ruleset): Rank {
  const order = rules.levels.order;
  const index = order.indexOf(level);
  if (index < 0) throw new Error(`unknown level ${level}`);
  const target = Math.min(index + by, order.length - 1);
  return order[target] as Rank;
}

/**
 * 一局结算。核心判定（按权威规则文档）：
 * - 闲家总分（含抠底×2）≥120 → 闲家胜、换庄；否则庄家方胜、庄权留队；
 * - 抠底只影响"是否升级"，不影响庄权；
 * - 升级：赢方升 1 级；若底牌有 N 个大王，改为升 3N 级（覆盖，不累加）。
 *
 * 速升规则（rules.fastLevel.enabled === true 时生效，房主可选原规则关闭）：
 * - 打 3 三王入底且赢方应升级：赢方不按 +9 到 Q，而是直接升到 J（低于 J 时）；已达 J 以上仍按摘星 3N。
 * - 打 J/A 时底牌 3 王且闲家 ≥120 抠底成功：闲家方直接升到 J（低于 J 时，优先于回退）；已达 J 以上按摘星。
 * - 打 J 闲家用 J / 打 A 闲家用 A 抠底成功且闲家 ≥120：庄家同座继续坐庄，庄家级别回 3 / J，双方不升级积分不变。
 */
export function settleRound(input: SettleInput, rules: Ruleset): SettleResult {
  const dealerTeam = teamOf(input.dealerSeat);
  const xianTeam: TeamId = dealerTeam === 0 ? 1 : 0;

  const xianFinal =
    input.xianTrickPoints + (input.laodi ? input.bottomPoints * rules.points.bottomMultiplier : 0);
  const xianWin = xianFinal >= rules.settle.xianThreshold;
  const winnerTeam: TeamId = xianWin ? xianTeam : dealerTeam;

  const roundLevel = input.levels[dealerTeam];
  const jokers = input.bigJokersInBottom;
  const laodiRanks = input.laodiWinningRanks ?? [];
  const fast = rules.fastLevel;
  const fastEnabled = fast?.enabled === true;
  const order = rules.levels.order;

  /** 生成一条直接升级结果：仅当受益方当前级别低于目标级别时生效 */
  const buildFastPromotion = (
    team: TeamId,
    target: Rank | undefined,
    trigger: FastPromotionTrigger,
  ): SettleResult | undefined => {
    if (!target) return undefined;
    const from = input.levels[team];
    const fromIndex = order.indexOf(from);
    const targetIndex = order.indexOf(target);
    if (fromIndex < 0 || targetIndex < 0 || fromIndex >= targetIndex) return undefined;
    const upgradeLevels = targetIndex - fromIndex;
    const levels: [Rank, Rank] = [input.levels[0], input.levels[1]];
    levels[team] = target;
    const delta = upgradeLevels * rules.points.scorePerLevel;
    const scoreChanges: [number, number] = team === 0 ? [delta, -delta] : [-delta, delta];
    return {
      dealerTeam,
      xianTeam,
      xianFinal,
      winnerTeam,
      newDealerSeat: xianWin ? nextSeat(input.dealerSeat) : opposite(input.dealerSeat),
      newDealerTeam: teamOf(xianWin ? nextSeat(input.dealerSeat) : opposite(input.dealerSeat)),
      upgradeLevels,
      upgradeReason: 'fast',
      levels,
      scoreChanges,
      matchOver: false,
      fastPromotion: { team, from, to: target, trigger },
    };
  };

  // 1) 速升·打 J/A 三王抠底：底牌 3 个大王 + 闲家 ≥120 抠底成功 → 闲家方直接升到 J。
  //    若闲家级别已不低于 J，本次不走回退，下面按摘星 3N 级正常结算。
  const tripleLaodiPromote =
    fastEnabled &&
    input.laodi &&
    xianWin &&
    jokers >= rules.table.decks &&
    !!fast?.tripleJokerLaodiPromote &&
    fast.tripleJokerLaodiPromote.levels.includes(roundLevel);
  if (tripleLaodiPromote) {
    const promoted = buildFastPromotion(
      xianTeam,
      fast?.tripleJokerLaodiPromote?.target,
      'triple-joker-laodi',
    );
    if (promoted) return promoted;
  }

  // 2) 速升回退：闲家必须 ≥120 分且用当前级牌（J/A）抠底成功 → 庄家继续坐庄，庄家级别回 3/J。
  const rollbackTo =
    fastEnabled && fast?.levelCardLaodiRollback ? fast.levelCardLaodiRollback[roundLevel] : undefined;
  if (
    input.laodi &&
    xianWin &&
    !tripleLaodiPromote &&
    rollbackTo !== undefined &&
    laodiRanks.includes(roundLevel)
  ) {
    const rollbackLevels: [Rank, Rank] = [input.levels[0], input.levels[1]];
    rollbackLevels[dealerTeam] = rollbackTo;
    return {
      dealerTeam,
      xianTeam,
      xianFinal,
      winnerTeam,
      newDealerSeat: input.dealerSeat,
      newDealerTeam: dealerTeam,
      upgradeLevels: 0,
      upgradeReason: 'rollback',
      levels: rollbackLevels,
      scoreChanges: [0, 0],
      matchOver: false,
      levelRollback: { team: dealerTeam, from: roundLevel, to: rollbackTo, card: roundLevel },
    };
  }

  let upgradeLevels = 0;
  let upgradeReason: UpgradeReason = 'none';

  const earnsZhaixingUpgrade = (!xianWin && !input.laodi) || (xianWin && input.laodi);

  // 3) 速升·打 3 三王入底：赢方应升级且底牌 3 个大王 → 不按 +9 到 Q，而是直接升到 J。
  if (
    fastEnabled &&
    earnsZhaixingUpgrade &&
    roundLevel === fast?.forceAllBigJokersAtLevel &&
    jokers >= rules.table.decks
  ) {
    const promoted = buildFastPromotion(
      winnerTeam,
      fast?.forceAllBigJokersTargetLevel,
      'level3-jokers',
    );
    if (promoted) return promoted;
  }

  if (!xianWin) {
    // 庄家方赢：只有守住且没被抠底才升级
    if (!input.laodi) {
      if (jokers > 0) {
        upgradeLevels = jokers * rules.zhaixing.levelsPerBigJoker;
        upgradeReason = 'zhaixing';
      } else {
        upgradeLevels = 1;
        upgradeReason = 'normal';
      }
    }
  } else if (input.laodi) {
    // 闲家赢且抠底才升级
    if (jokers > 0) {
      upgradeLevels = jokers * rules.zhaixing.levelsPerBigJoker;
      upgradeReason = 'zhaixing';
    } else {
      upgradeLevels = 1;
      upgradeReason = 'normal';
    }
  }

  // 光头：权威文档未收录，默认关闭
  if (
    rules.settle.bald.enabled &&
    !xianWin &&
    !input.laodi &&
    input.xianTrickPoints === 0 &&
    jokers === 0
  ) {
    upgradeLevels = rules.settle.bald.levels;
    upgradeReason = 'normal';
  }

  const newDealerSeat: Seat = xianWin
    ? rules.settle.dealerSeatOnXianWin === 'next'
      ? nextSeat(input.dealerSeat)
      : input.dealerSeat
    : rules.settle.dealerSeatOnTeamWin === 'opposite'
      ? opposite(input.dealerSeat)
      : input.dealerSeat;

  const wasAtAce = input.levels[winnerTeam] === 'A';
  const levels: [Rank, Rank] = [input.levels[0], input.levels[1]];
  if (upgradeLevels > 0) {
    levels[winnerTeam] = advanceLevel(levels[winnerTeam], upgradeLevels, rules);
  }

  const delta = upgradeLevels * rules.points.scorePerLevel;
  const negative = delta === 0 ? 0 : -delta;
  const scoreChanges: [number, number] = [0, 0];
  if (winnerTeam === 0) {
    scoreChanges[0] = delta;
    scoreChanges[1] = negative;
  } else {
    scoreChanges[0] = negative;
    scoreChanges[1] = delta;
  }

  return {
    dealerTeam,
    xianTeam,
    xianFinal,
    winnerTeam,
    newDealerSeat,
    newDealerTeam: teamOf(newDealerSeat),
    upgradeLevels,
    upgradeReason,
    levels,
    scoreChanges,
    // 必须在 A 级赢下本局才算"打过 A"
    matchOver: wasAtAce,
    matchWinner: wasAtAce ? winnerTeam : undefined,
  };
}