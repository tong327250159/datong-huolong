import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Rank, Suit } from './cards';

export interface PointsRules {
  bottomMultiplier: number;
  scorePerLevel: number;
  totalPoints: number;
}

export interface LevelRules {
  order: Rank[];
  start: Rank;
  aceWin: 'reach' | 'beat';
  clampAtAce: boolean;
}

export interface DeclareRules {
  onlyFirstRound: boolean;
  dealWindowMs: number;
  counterRequiresStrictlyMore: boolean;
  counterTakesDealer: boolean;
  trumpFromNextNonJokerAfterDeclaredCard: boolean;
  /** 反主时用哪张大王定位主花色：'lastDealtBigJoker' = 发牌顺序里最后一张（2026-12-16 确认）；'lastSubmitted' 仅作兼容保留 */
  trumpAnchorForCounter?: 'lastDealtBigJoker' | 'lastSubmitted';
  declaredButNoCardAfter: 'bottom' | 'redeal';
  noDeclarePolicy: 'redeal' | 'bottom';
  maxRedealAttempts: number;
}

export interface ZhaixingRules {
  enabled: boolean;
  buryCountsAsZhaixing: boolean;
  notifyOnBury: boolean;
  kouwangWindowMs: number;
  timeoutMeansDecline: boolean;
  maxBigJokersPerPlayer: number;
  returnRankAsc: string[];
  returnSuitTiebreakAsc: Suit[];
  returnExcludeBigJoker: boolean;
  /** 摘星换牌只换非分牌（5/10/K 不得作为退还牌） */
  returnExcludePointCards?: boolean;
  /** 有人摘星（大王入底）时底牌对所有人可见 */
  revealBottomOnZhaixing?: boolean;
  levelsPerBigJoker: number;
  overrideNormalUpgrade: boolean;
}

export interface PlayRules {
  mustFollowSuit: boolean;
  mustMatchCardCount: boolean;
  mustMatchPatternToBeat: boolean;
  partialFollowMustExhaustSuit: boolean;
  ruffRequiresExactCount: boolean;
  discardMayUseTrump: boolean;
  dealerLeadsFirst: boolean;
}

export interface SettleRules {
  xianThreshold: number;
  laodiAffects: 'upgradeOnly' | 'dealerSeat';
  dealerSeatOnTeamWin: 'opposite' | 'same';
  dealerSeatOnXianWin: 'next' | 'same';
  bald: { enabled: boolean; levels: number };
}

/**
 * 速升规则（2026-12-20 新增，configVersion 1.6.0 修订；房主在房间内自选原规则/速升规则）：
 * - forceAllBigJokersAtLevel：打到该级牌时，3 个大王必须全部扣入底牌（庄家埋 + 其余持有者强制扣）；
 *   forceAllBigJokersTargetLevel：打 3 三王入底且赢方应升级时，不按 3N 级算，而是让赢方直接升到该级别（J）；
 *   赢方当前级别已不低于目标级别时，仍沿用摘星 3N 级（封顶 A）。
 * - levelCardLaodiRollback：当前级牌为键时，闲家 ≥120 分赢下最后一轮且最后一手含该级牌（J 或 A）抠底成功，
 *   庄家继续坐庄并把庄家级别回退到映射值（J→3，A→J）。
 * - tripleJokerLaodiPromote：当前级牌属于 levels（J/A）且底牌有 3 个大王、闲家 ≥120 分抠底成功时，
 *   闲家方直接升到 target（J，若闲家当前级别低于 J）；此条优先于回退；闲家已达 J 以上按摘星正常升级。
 */
export type RuleMode = 'standard' | 'fast';

export interface TripleJokerLaodiPromoteRule {
  levels: Rank[];
  target: Rank;
}

export interface FastLevelRules {
  enabled: boolean;
  forceAllBigJokersAtLevel?: Rank;
  forceAllBigJokersTargetLevel?: Rank;
  levelCardLaodiRollback?: Partial<Record<Rank, Rank>>;
  tripleJokerLaodiPromote?: TripleJokerLaodiPromoteRule;
}

/** 按房间选择的玩法模式复制一份规则：standard = 关闭全部速升规则；fast = 启用配置里的速升规则 */
export function withRuleMode(rules: Ruleset, mode: RuleMode): Ruleset {
  if (!rules.fastLevel) return rules;
  return {
    ...rules,
    fastLevel: {
      ...rules.fastLevel,
      enabled: mode === 'fast',
    },
  };
}

export interface Ruleset {
  ruleset: string;
  configVersion: string;
  table: {
    players: number;
    decks: number;
    handSize: number;
    bottomSize: number;
    dealerBurySize: number;
    teamOfSeat: number[];
    nextSeatStep: number;
  };
  points: PointsRules;
  levels: LevelRules;
  trump: {
    permanentRanks: string[];
    classOrderHighToLow: string[];
    suitOrderDesc: Suit[];
  };
  declare: DeclareRules;
  zhaixing: ZhaixingRules;
  play: PlayRules;
  settle: SettleRules;
  fastLevel?: FastLevelRules;
  timers: Record<string, unknown>;
  room: Record<string, unknown>;
}

let cached: Ruleset | undefined;

export function loadRuleset(explicitPath?: string): Ruleset {
  if (!explicitPath && cached) return cached;

  const path = explicitPath ?? process.env.RULES_PATH ?? join(__dirname, '../../config/rules.config.json');
  const raw = readFileSync(path, 'utf8');
  const parsed = JSON.parse(raw) as Ruleset;

  if (!explicitPath) cached = parsed;
  return parsed;
}

export function getRules(): Ruleset {
  return loadRuleset();
}

/** 测试用：切换规则文件后清缓存 */
export function resetRulesCache(): void {
  cached = undefined;
}