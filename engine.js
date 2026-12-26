/* ============================================================
 * 大同攉龙 引擎 v2 —— 严格对齐 rules.config.json v1.6.1
 *  - 3 副牌 162 张，每人 39 张，底牌 6 张，庄家收底后 45 张埋 6 张
 *  - 主牌 = 大王/小王/级牌/2/主花色（2 是常主）
 *  - 主牌 7 级权重：大王7 > 小王6 > 主级5 > 副级4 > 主2 3 > 副2 2 > 主花色1
 *  - 牌型：单张/对子(同点同花色)/三张(同点同花色)
 *  - 闲家 ≥120 分过线；抠底底牌分×2
 * ============================================================ */

const SUITS = ['S', 'H', 'D', 'C']; // 黑桃/红桃/方块/梅花
const SUIT_SYMBOL = { S: '♠', H: '♥', D: '♦', C: '♣' };
const SUIT_NAME = { S: '黑桃', H: '红桃', D: '方块', C: '梅花' };
// 12 级序列：3→4→5→6→7→8→9→10→J→Q→K→A
const LEVEL_ORDER = ['3','4','5','6','7','8','9','10','J','Q','K','A'];
// 副牌点数权重：3=0, 4=1, ..., A=11（与 Kotlin rankValue 一致）
const RANK_VALUE = { '3':0,'4':1,'5':2,'6':3,'7':4,'8':5,'9':6,'10':7,'J':8,'Q':9,'K':10,'A':11 };
const POINTS = { '5':5, '10':10, 'K':10 };
const XIAN_THRESHOLD = 120;
const BURY_COUNT = 6;
const MAX_PLAY = 3;
// 速升回退：打 J 被闲家 J 抠底 → 回 3；打 A 被闲家 A 抠底 → 回 J
const LEVEL_CARD_LAODI_ROLLBACK = { J: '3', A: 'J' };
// 打 3 三王入底直达目标
const LEVEL3_FAST_TARGET = 'J';

class Card {
  constructor(deck, suit, rank) {
    this.deck = deck;     // 0/1/2 三副
    this.suit = suit;     // S/H/D/C 或 'J'(王)
    this.rank = rank;     // '3'..'A' / 'BJ' / 'SJ'
    this.id = `${deck}-${suit}-${rank}-${Math.random().toString(36).slice(2,7)}`;
  }
  get isBigJoker() { return this.rank === 'BJ'; }
  get isSmallJoker() { return this.rank === 'SJ'; }
  get isJoker() { return this.isBigJoker || this.isSmallJoker; }
  toString() {
    if (this.isBigJoker) return '大王';
    if (this.isSmallJoker) return '小王';
    return SUIT_SYMBOL[this.suit] + this.rank;
  }
}

/** 构建 3 副牌 162 张 */
function buildDeck() {
  const deck = [];
  for (let d = 0; d < 3; d++) {
    for (const s of SUITS) {
      for (const r of ['3','4','5','6','7','8','9','10','J','Q','K','A','2']) {
        deck.push(new Card(d, s, r));
      }
    }
    deck.push(new Card(d, 'J', 'BJ'));
    deck.push(new Card(d, 'J', 'SJ'));
  }
  return deck;
}

function shuffle(deck) {
  for (let i = deck.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [deck[i], deck[j]] = [deck[j], deck[i]];
  }
  return deck;
}

/** 是否主牌：王/2/级牌/主花色 */
function isTrump(card, level, trumpSuit) {
  if (card.isBigJoker || card.isSmallJoker || card.rank === '2') return true;
  if (card.rank === level) return true;
  if (trumpSuit && card.suit === trumpSuit) return true;
  return false;
}

/** 主牌大类权重（7 级体系） */
function trumpClassWeight(card, level, trumpSuit) {
  const inSuit = trumpSuit && card.suit === trumpSuit;
  if (card.isBigJoker) return 7;
  if (card.isSmallJoker) return 6;
  if (card.rank === level) return inSuit ? 5 : 4;
  if (card.rank === '2') return inSuit ? 3 : 2;
  return 1; // 主花色普通牌
}

/** 主牌可比较值：weight*100 + 主花色牌的点数细分 */
function trumpValue(card, level, trumpSuit) {
  const w = trumpClassWeight(card, level, trumpSuit);
  const sub = w === 1 ? (RANK_VALUE[card.rank] || 0) : 0;
  return w * 100 + sub;
}

/** 牌型：1 单张；2 同面=对子；3 同面=三张；其余 MIXED */
function patternOf(cards) {
  if (cards.length === 1) return 'SINGLE';
  if (cards.length === 2 || cards.length === 3) {
    const first = cards[0];
    const same = cards.every(c => c.suit === first.suit && c.rank === first.rank);
    if (same) return cards.length === 2 ? 'PAIR' : 'TRIPLE';
  }
  return 'MIXED';
}

/** 一副牌在本墩的可比 tier：2=主牌, 1=首家花色副牌, 0=不参与比大小 */
function trickKeyOf(cards, leadSuit, level, trumpSuit) {
  if (!cards.length) return { tier: 0, value: 0 };
  const allTrump = cards.every(c => isTrump(c, level, trumpSuit));
  if (leadSuit === 'TRUMP') {
    return allTrump ? { tier: 2, value: trumpValue(cards[0], level, trumpSuit) } : { tier: 0, value: 0 };
  }
  if (allTrump) return { tier: 2, value: trumpValue(cards[0], level, trumpSuit) };
  const sameAsLead = cards.every(c => !isTrump(c, level, trumpSuit) && c.suit === leadSuit);
  if (sameAsLead) return { tier: 1, value: RANK_VALUE[cards[0].rank] || 0 };
  return { tier: 0, value: 0 };
}

function beatsKey(a, b) {
  return a.tier > b.tier || (a.tier === b.tier && a.value > b.value);
}

/** 跟牌合法性：返回 null=合法，否则返回原因 */
function playHint(hand, selected, leadSuit, leadCount, level, trumpSuit) {
  if (!selected.length) return '请先选牌';
  if (selected.length > MAX_PLAY) return `一次最多出 ${MAX_PLAY} 张`;

  // 首家
  if (leadSuit == null || leadCount == null) {
    if (patternOf(selected) === 'MIXED') return '首家只能出单张、对子或三张（同点同花色）';
    return null;
  }
  if (selected.length !== leadCount) return `需出 ${leadCount} 张，已选 ${selected.length} 张`;

  // 首家出主牌
  if (leadSuit === 'TRUMP') {
    const trumpInHand = hand.filter(c => isTrump(c, level, trumpSuit)).length;
    const trumpChosen = selected.filter(c => isTrump(c, level, trumpSuit)).length;
    if (trumpInHand >= leadCount) {
      if (trumpChosen !== selected.length) return '首家出的是主牌，有主牌必须跟主牌';
      return null;
    }
    if (trumpChosen !== trumpInHand) return `主牌不够 ${leadCount} 张：需把手上 ${trumpInHand} 张主牌全出，再补其他牌`;
    return null;
  }

  // 首家出某副花色
  const suitInHand = hand.filter(c => !isTrump(c, level, trumpSuit) && c.suit === leadSuit).length;
  const suitChosen = selected.filter(c => !isTrump(c, level, trumpSuit) && c.suit === leadSuit).length;
  if (suitInHand >= leadCount) {
    if (suitChosen !== selected.length) return `首家出的是${SUIT_NAME[leadSuit]}，有${SUIT_NAME[leadSuit]}必须跟${SUIT_NAME[leadSuit]}`;
    return null;
  }
  if (suitInHand > 0) {
    if (suitChosen !== suitInHand) return `${SUIT_NAME[leadSuit]}不够 ${leadCount} 张：需先出掉手里 ${suitInHand} 张${SUIT_NAME[leadSuit]}，再补其他牌`;
    return null;
  }
  // 断门：可毙、可垫副、可垫主
  return null;
}

/** 计算一手牌分数 */
function scoreOf(cards) {
  return cards.reduce((s, c) => s + (POINTS[c.rank] || 0), 0);
}

/** 排序手牌：主牌在前按 trumpValue 降序，副牌按花色分组再按 RANK_VALUE 降序 */
function sortHand(hand, level, trumpSuit) {
  const trump = hand.filter(c => isTrump(c, level, trumpSuit)).sort((a, b) => trumpValue(b, level, trumpSuit) - trumpValue(a, level, trumpSuit));
  const side = hand.filter(c => !isTrump(c, level, trumpSuit));
  side.sort((a, b) => {
    const sa = SUITS.indexOf(a.suit), sb = SUITS.indexOf(b.suit);
    if (sa !== sb) return sa - sb;
    return (RANK_VALUE[b.rank] || 0) - (RANK_VALUE[a.rank] || 0);
  });
  return [...trump, ...side];
}

const Engine = {
  SUITS, SUIT_SYMBOL, SUIT_NAME, LEVEL_ORDER, RANK_VALUE, POINTS,
  XIAN_THRESHOLD, BURY_COUNT, MAX_PLAY, LEVEL_CARD_LAODI_ROLLBACK, LEVEL3_FAST_TARGET,
  Card, buildDeck, shuffle, isTrump, trumpClassWeight, trumpValue,
  patternOf, trickKeyOf, beatsKey, playHint, scoreOf, sortHand,
  /** 记牌器：计算某点数某花色还剩几张（3 副牌 = 3 张） */
  remaining(seenCounts, suit, rank) {
    const k = `${suit}:${rank}`;
    const seen = seenCounts[k] || 0;
    return Math.max(0, 3 - seen);
  }
};

if (typeof window !== 'undefined') window.Engine = Engine;
