/* ============================================================
 * AI v3 —— 对齐 CounterAI + beatRisk 概率估算
 *  - 首家：省牌 + 不拆对子/三张，挑独立小副牌
 *  - 队友领先：给队友垫分（K/10/5），不抢队友
 *  - 对手领先：能压则压（桌面分越多越舍得用主牌毙），否则垫小
 *  - beatRisk：估算"我这手牌领先时被压的概率"，概率高就不先出大牌
 * ============================================================ */

const AI = {

  _hintCost(card, level, trumpSuit) {
    const pt = Engine.POINTS[card.rank] || 0;
    if (Engine.isTrump(card, level, trumpSuit)) {
      return 1000 + Engine.trumpClassWeight(card, level, trumpSuit) * 100 + pt * 10;
    }
    return (Engine.RANK_VALUE[card.rank] ?? 0) + pt * 6;
  },

  costOf(cards, level, trumpSuit) {
    return cards.reduce((s, c) => s + this._hintCost(c, level, trumpSuit), 0);
  },

  /** 拆对子/三张的惩罚 */
  _splitPenalty(picked, hand) {
    let p = 0;
    const faces = [...new Set(picked.map(c => c.suit + '_' + c.rank))];
    for (const f of faces) {
      const inHand = hand.filter(c => c.suit + '_' + c.rank === f).length;
      const playing = picked.filter(c => c.suit + '_' + c.rank === f).length;
      if (inHand >= 2 && playing < inHand) p += inHand >= 3 ? 6 : 4;
    }
    return p;
  },

  /** 生成所有合法出牌候选 */
  suggestPlays(hand, leadSuit, leadCount, level, trumpSuit) {
    if (!hand.length) return [];
    const results = [];

    if (leadSuit == null || leadCount == null) {
      hand.forEach(c => results.push([c]));
      const groups = {};
      hand.forEach(c => {
        const k = c.suit + '_' + c.rank;
        if (!groups[k]) groups[k] = [];
        groups[k].push(c);
      });
      for (const k in groups) {
        const g = groups[k];
        if (g.length >= 2) results.push(g.slice(0, 2));
        if (g.length >= 3) results.push(g.slice(0, 3));
      }
    } else if (leadCount >= 1 && leadCount <= Engine.MAX_PLAY) {
      const isTrumpLead = leadSuit === 'TRUMP';
      const pool = hand.filter(c => {
        if (isTrumpLead) return Engine.isTrump(c, level, trumpSuit);
        return !Engine.isTrump(c, level, trumpSuit) && c.suit === leadSuit;
      });
      if (pool.length >= leadCount) {
        pool.sort((a, b) => this._hintCost(a, level, trumpSuit) - this._hintCost(b, level, trumpSuit));
        results.push(pool.slice(0, leadCount));
      } else if (pool.length > 0) {
        const poolIds = new Set(pool.map(c => c.id));
        const rest = hand.filter(c => !poolIds.has(c.id));
        rest.sort((a, b) => this._hintCost(a, level, trumpSuit) - this._hintCost(b, level, trumpSuit));
        const need = leadCount - pool.length;
        if (rest.length >= need) results.push([...pool, ...rest.slice(0, need)]);
      } else {
        const sorted = [...hand].sort((a, b) => this._hintCost(a, level, trumpSuit) - this._hintCost(b, level, trumpSuit));
        results.push(sorted.slice(0, leadCount));
      }
    }
    return results;
  },

  /** 首家出牌：省牌 + 不拆对子 + beatRisk 低 */
  lead(hand, level, trumpSuit, seenCounts = null, opponentSlots = 0) {
    const cands = this.suggestPlays(hand, null, null, level, trumpSuit);
    if (!cands.length) return [hand[0]];

    cands.sort((a, b) => {
      const ca = this._splitPenalty(a, hand) + this.costOf(a, level, trumpSuit) - this._beatBonus(a, level, trumpSuit, seenCounts, opponentSlots);
      const cb = this._splitPenalty(b, hand) + this.costOf(b, level, trumpSuit) - this._beatBonus(b, level, trumpSuit, seenCounts, opponentSlots);
      return ca - cb;
    });
    return cands[0];
  },

  /** 跟牌 */
  follow(hand, lead, level, trumpSuit, ctx = {}) {
    const leadSuit = lead.leadSuit;
    const leadCount = lead.cards.length;
    const isPartnerWin = ctx.isPartnerWin || false;
    const tablePoints = ctx.tablePoints || 0;

    const cands = this.suggestPlays(hand, leadSuit, leadCount, level, trumpSuit);
    if (!cands.length) return hand.slice(0, leadCount || 1);

    const scored = cands.map(cards => {
      const pattern = Engine.patternOf(cards);
      const cost = this.costOf(cards, level, trumpSuit);
      const myKey = Engine.trickKeyOf(cards, leadSuit, level, trumpSuit);
      const winKey = lead.winningKey || null;
      const winPattern = lead.winningPattern || null;
      const beats = winKey && winPattern && pattern === winPattern && Engine.beatsKey(myKey, winKey);
      const ruff = beats && myKey.tier === 2 && (winKey.tier || 2) < 2;
      const pts = Engine.scoreOf(cards);

      let score;
      if (isPartnerWin && !beats) {
        score = 500 + pts * 50 - cost;
      } else if (isPartnerWin) {
        score = -1000 - cost;
      } else if (beats) {
        score = 900 + tablePoints * 35 - cost;
      } else {
        score = 300 - cost;
      }
      return { cards, score };
    });

    scored.sort((a, b) => b.score - a.score);
    return scored[0].cards;
  },

  /** beatRisk 奖励：被压概率越低，越值得先出（这里简化：概率低加分） */
  _beatBonus(cards, level, trumpSuit, seenCounts, opponentSlots) {
    if (!seenCounts || !opponentSlots) return 0;
    const risk = this.beatRisk(cards, level, trumpSuit, seenCounts, opponentSlots);
    return (1 - risk) * 50;
  },

  /**
   * 估算这手牌领先时被压的概率（简化版）
   *  - 同花色更大牌 + 断门毙牌概率
   */
  beatRisk(cards, level, trumpSuit, seenCounts, opponentSlots) {
    if (!cards.length || !opponentSlots) return 0;
    const first = cards[0];
    const leadSuit = Engine.isTrump(first, level, trumpSuit) ? 'TRUMP' : first.suit;
    const myKey = Engine.trickKeyOf(cards, leadSuit, level, trumpSuit);
    if (myKey.tier === 0) return 0;

    let sameThreat = 0, ruffThreat = 0, remainingLeadSuit = 0;

    for (const suit of Engine.SUITS) {
      for (const rank of ['3','4','5','6','7','8','9','10','J','Q','K','A','2']) {
        const remain = Engine.remaining(seenCounts, suit, rank);
        if (remain <= 0) continue;
        const rep = new Engine.Card(0, suit, rank);
        const trump = Engine.isTrump(rep, level, trumpSuit);
        const canForm = cards.length === 1 || remain >= cards.length;
        if (leadSuit !== 'TRUMP' && !trump && suit === leadSuit) remainingLeadSuit += remain;
        if (leadSuit === 'TRUMP') {
          if (trump && canForm && Engine.trumpValue(rep, level, trumpSuit) > myKey.value) sameThreat += remain;
        } else if (myKey.tier === 2) {
          if (trump && canForm && Engine.trumpValue(rep, level, trumpSuit) > myKey.value) sameThreat += remain;
        } else if (!trump) {
          if (suit === leadSuit && canForm && (Engine.RANK_VALUE[rank] ?? 0) > myKey.value) sameThreat += remain;
        } else if (canForm) {
          ruffThreat += remain;
        }
      }
    }

    const unseen = Math.max(1, 162 - Object.values(seenCounts).reduce((a, b) => a + b, 0));
    const pSame = this._probAtLeast(sameThreat, opponentSlots, unseen);
    let pRuff = 0;
    if (leadSuit !== 'TRUMP' && myKey.tier === 1 && ruffThreat > 0) {
      const pHasRuff = this._probAtLeast(ruffThreat, opponentSlots, unseen);
      const density = remainingLeadSuit / unseen;
      const voidChance = Math.min(1, Math.pow(1 - density, Math.max(1, opponentSlots)) * 1.5);
      pRuff = pHasRuff * voidChance;
    }
    return Math.min(1, 1 - (1 - pSame) * (1 - pRuff));
  },

  _probAtLeast(h, slots, unseen) {
    if (h <= 0 || slots <= 0 || unseen <= 0) return 0;
    const hh = Math.min(h, unseen);
    const n = Math.min(slots, unseen);
    let pNone = 1;
    for (let i = 0; i < n; i++) {
      const num = unseen - hh - i;
      if (num <= 0) return 1;
      pNone *= num / (unseen - i);
    }
    return Math.min(1, 1 - pNone);
  },

  shouldDeclare(hand) {
    const bjs = hand.filter(c => c.isBigJoker);
    if (bjs.length === 0) return null;
    const pts = Engine.scoreOf(hand);
    if (bjs.length >= 1 && pts >= 20) return bjs;
    return null;
  },

  bury(hand, level, trumpSuit) {
    const scoreCards = hand.filter(c => Engine.POINTS[c.rank]);
    const side = hand.filter(c => !Engine.isTrump(c, level, trumpSuit));
    side.sort((a, b) => (Engine.RANK_VALUE[a.rank] ?? 0) - (Engine.RANK_VALUE[b.rank] ?? 0));
    const toBury = [];
    for (const c of scoreCards) {
      if (toBury.length >= 3) break;
      toBury.push(c);
    }
    for (const c of side) {
      if (toBury.length >= Engine.BURY_COUNT) break;
      if (!toBury.includes(c)) toBury.push(c);
    }
    while (toBury.length < Engine.BURY_COUNT) {
      const c = side.find(x => !toBury.includes(x));
      if (!c) break;
      toBury.push(c);
    }
    return toBury.slice(0, Engine.BURY_COUNT);
  },

  kouwang(hand, level) {
    const bjs = hand.filter(c => c.isBigJoker);
    if (level === '3') return bjs;
    return bjs;
  }
};

if (typeof window !== 'undefined') window.AI = AI;
