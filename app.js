/* ============================================================
 * 主应用 v2 —— 严格对齐真实流程
 * 阶段：DEALING → DECLARE → BURY → KOUWANG → PLAYING → SETTLING
 * 座位 0=我(下) 1=右家 2=对家(上) 3=左家；0/2 一队，1/3 一队
 * ============================================================ */

const App = {
  state: {
    levelIdx: 0,                          // 当前打第几级（3/J/Q/K/A 中的哪个位置）
    level: '3',                          // 当前级牌
    trumpSuit: null,                     // 主花色
    dealerSeat: 0,                       // 庄家座位
    hands: [[], [], [], []],             // 四家手牌
    bottom: [],                          // 底牌 6 张
    bottomRevealed: false,
    selected: [],
    phase: 'IDLE',
    turnSeat: 0,
    currentTrick: [],                    // 本回合已出 [{seat, cards}]
    leadSuit: null,                      // 本回合首家花色（'TRUMP' 或 S/H/D/C）
    leadCount: 0,
    trickIndex: 0,
    xianTotal: 0,                       // 闲家累计得分
    zhuangTotal: 0,
    bottomPoints: 0,
    bottomJokers: 0,                     // 底牌大王数（摘星）
    lastTrickWinner: -1,
    scores: [0, 0],                      // 两队积分
    levels: ['3','3'],                    // 两队级别
    ruleMode: 'fast',                    // standard / fast
    redealAttempts: 0,
    seenCounts: {},                     // 已露面的牌计数："S:A" -> 数量
    allPlayed: []                       // 本局所有出过的牌
  },

  init() {
    this.bindUI();
    Render.renderTop('3', null, 0, 0);
    Render.message('点击「开始对局」');
  },

  bindUI() {
    document.getElementById('btnStart').addEventListener('click', () => this.newGame());
    document.getElementById('btnHint').addEventListener('click', () => this.hint());
    document.getElementById('btnSort').addEventListener('click', () => this.sortHand());
    document.getElementById('btnHelp').addEventListener('click', () => this.showRules());
    document.getElementById('btnOnline').addEventListener('click', () => this.showOnlineMenu());
    document.getElementById('btnOrientation').addEventListener('click', (e) => {
      const isLandscape = document.body.classList.toggle('landscape');
      e.target.textContent = isLandscape ? '竖屏' : '横屏';
    });
    document.getElementById('btnVoice').addEventListener('click', (e) => {
      Voice.enabled = !Voice.enabled;
      e.target.textContent = Voice.enabled ? '语音开' : '语音关';
    });
  },

  /** 联机菜单 */
  showOnlineMenu() {
    Render.modal('联机对战', `
      <p style="margin-bottom:8px">和朋友一起玩：创建房间或输入房间号加入</p>
      <p style="font-size:11px;color:#888;margin-bottom:12px">联机模式下，AI 位置由真人玩家补位，人不够的位置自动由 AI 替补</p>
    `, [
      { label: '创建房间（我当房主）', onClick: () => this.hostRoom() },
      { label: '输入房间号加入', onClick: () => {
        const roomId = prompt('请输入 4 位房间号（如 ab12）:');
        if (roomId) this.joinRoom(roomId.trim().toLowerCase());
      } },
      { label: '取消' }
    ]);
  },

  /** 房主创建房间 */
  async hostRoom() {
    try {
      const roomId = await Net.host();
      Render.modal('房间已创建', `
        <p style="font-size:14px;margin-bottom:8px">你的房间号：<b style="color:#d43f3a;font-size:18px">${roomId}</b></p>
        <p style="font-size:12px;color:#666">把这个房间号发给朋友，让他们点"联机→输入房间号加入"</p>
        <p style="font-size:12px;color:#666;margin-top:6px">当前在线：${Net.playerCount()}/4 人</p>
        <p style="font-size:11px;color:#888;margin-top:10px">人齐后点"开始对局"（人不够的位置由 AI 替补）</p>
      `, [
        { label: '开始对局', onClick: () => { this.onlineMode = true; this.newGame(); } },
        { label: '关闭' }
      ]);
    } catch (err) {
      Render.toast('创建房间失败：' + err.message);
    }
  },

  /** 客人加入房间 */
  async joinRoom(roomId) {
    try {
      const seat = await Net.join(roomId);
      Render.toast(`已加入房间，你是座位 ${seat}（${['我','右家','对家','左家'][seat]}）`);
      // 客人等待房主发牌
      Net.onMessage = (msg) => this.handleNetMessage(msg);
    } catch (err) {
      Render.toast('加入失败：' + err.message);
    }
  },

  /** 处理网络消息 */
  handleNetMessage(msg) {
    const s = this.state;
    switch (msg.type) {
      case 'DEAL':
        // 房主广播发牌结果
        s.hands = msg.hands;
        s.bottom = msg.bottom;
        s.dealerSeat = msg.dealerSeat;
        s.trumpSuit = msg.trumpSuit;
        s.level = msg.level;
        s.phase = 'PLAYING';
        Render.renderHand(s.hands[Net.mySeat], s.selected);
        Render.renderTop(s.level, s.trumpSuit, 0, 0);
        break;
      case 'PLAY':
        // 其他玩家出牌
        this.submitPlay(msg.seat, msg.cards);
        break;
      case 'TRICK_END':
        s.currentTrick = [];
        s.turnSeat = msg.winner;
        break;
    }
  },

  /** 开新局 */
  newGame() {
    const s = this.state;
    s.level = s.levels[s.dealerSeat % 2];
    s.trumpSuit = null;
    s.bottom = [];
    s.bottomRevealed = false;
    s.selected = [];
    s.currentTrick = [];
    s.leadSuit = null;
    s.leadCount = 0;
    s.xianTotal = 0;
    s.zhuangTotal = 0;
    s.bottomPoints = 0;
    s.bottomJokers = 0;
    s.trickIndex = 0;
    s.seenCounts = {};
    s.allPlayed = [];

    // 发牌：3 副 162 张，每人 39 张，底牌 6 张
    let deck = Engine.shuffle(Engine.buildDeck());
    for (let i = 0; i < 4; i++) s.hands[i] = deck.slice(i * 39, i * 39 + 39);
    s.bottom = deck.slice(156, 162);

    s.phase = 'DEALING';
    Render.message('发牌中…');

    for (let i = 0; i < 4; i++) {
      Render.renderSeat(i, ['我', '右家', '对家', '左家'][i], 39, i === s.dealerSeat, false);
    }
    Render.renderHand(s.hands[0], s.selected);
    Render.renderBottom(s.bottom, false);

    setTimeout(() => this.runDeclarePhase(), 800);
  },

  /** 亮主阶段 */
  runDeclarePhase() {
    const s = this.state;
    s.phase = 'DECLARE';

    // 检查四家是否有大王可亮（简化：按顺序，第一家有大王就亮）
    let declared = false;
    for (let i = 0; i < 4; i++) {
      const bjs = s.hands[i].filter(c => c.isBigJoker);
      if (bjs.length > 0) {
        // 主花色 = 该大王在发牌顺序中"下一张非王牌"的花色
        // 简化：取该玩家手牌中最多的副牌花色
        const suitCount = {};
        s.hands[i].forEach(c => {
          if (!c.isJoker && c.rank !== '2' && c.rank !== s.level) {
            suitCount[c.suit] = (suitCount[c.suit] || 0) + 1;
          }
        });
        let maxSuit = 'S', max = 0;
        for (const k in suitCount) if (suitCount[k] > max) { max = suitCount[k]; maxSuit = k; }
        s.trumpSuit = maxSuit;
        s.dealerSeat = i;
        declared = true;
        Render.message(`${['我','右家','对家','左家'][i]} 亮主！主花色：${Engine.SUIT_NAME[maxSuit]}`);
        Voice.declare();
        break;
      }
    }

    if (!declared) {
      // 无人亮主：底牌第一张非王牌定主
      const c = s.bottom.find(x => !x.isJoker);
      s.trumpSuit = c ? c.suit : 'S';
      Render.message(`无人亮主，底牌定主：${Engine.SUIT_NAME[s.trumpSuit]}`);
    }

    // 重新排序
    for (let i = 0; i < 4; i++) {
      s.hands[i] = Engine.sortHand(s.hands[i], s.level, s.trumpSuit);
    }
    Render.renderHand(s.hands[0], s.selected);
    Render.renderTop(s.level, s.trumpSuit, s.zhuangTotal, s.xianTotal);

    setTimeout(() => this.runBuryPhase(), 1200);
  },

  /** 埋底阶段 */
  runBuryPhase() {
    const s = this.state;
    s.phase = 'BURY';
    Render.message('庄家埋底中…');
    Voice.bury();

    // 正确流程：庄家先拿回底牌 6 张（39→45），再选 6 张埋回（45→39）
    s.hands[s.dealerSeat] = [...s.hands[s.dealerSeat], ...s.bottom];
    const buryCards = AI.bury(s.hands[s.dealerSeat], s.level, s.trumpSuit);
    buryCards.forEach(c => {
      s.hands[s.dealerSeat] = s.hands[s.dealerSeat].filter(x => x.id !== c.id);
    });
    // 底牌 = 庄家重新埋的 6 张（不是原来的6+埋的6）
    s.bottom = buryCards.slice(0, Engine.BURY_COUNT);
    s.bottomPoints = Engine.scoreOf(s.bottom);
    s.bottomJokers = s.bottom.filter(c => c.isBigJoker).length;
    if (s.bottomJokers > 0) {
      s.bottomRevealed = true;
      Render.toast(`庄家埋了 ${s.bottomJokers} 个大王，底牌公开！`);
    }

    Render.renderSeat(s.dealerSeat, ['我','右家','对家','左家'][s.dealerSeat], s.hands[s.dealerSeat].length, true, false);
    Render.renderBottom(s.bottom, s.bottomRevealed);

    setTimeout(() => this.runKouwangPhase(), 1000);
  },

  /** 扣王阶段（摘星） */
  runKouwangPhase() {
    const s = this.state;
    s.phase = 'KOUWANG';
    Render.message('扣王（摘星）阶段…');

    // 四家依次扣王
    for (let i = 0; i < 4; i++) {
      const kou = AI.kouwang(s.hands[i], s.level);
      if (kou.length > 0) {
        kou.forEach(c => {
          s.hands[i] = s.hands[i].filter(x => x.id !== c.id);
        });
        // 系统自动退还同张数最小非分牌
        const returnable = s.bottom
          .filter(c => !c.isBigJoker && !Engine.POINTS[c.rank])
          .sort((a, b) => (Engine.RANK_VALUE[a.rank] ?? 0) - (Engine.RANK_VALUE[b.rank] ?? 0));
        for (let j = 0; j < kou.length && j < returnable.length; j++) {
          const ret = returnable[j];
          s.bottom = s.bottom.filter(x => x.id !== ret.id);
          s.hands[i].push(ret);
        }
        s.bottom = [...s.bottom, ...kou];
        s.bottomJokers = s.bottom.filter(c => c.isBigJoker).length;
        s.bottomPoints = Engine.scoreOf(s.bottom);
        s.bottomRevealed = true;
        Render.toast(`${['我','右家','对家','左家'][i]} 扣了 ${kou.length} 个大王`);
      }
    }

    // 重新排序
    for (let i = 0; i < 4; i++) {
      s.hands[i] = Engine.sortHand(s.hands[i], s.level, s.trumpSuit);
    }
    Render.renderHand(s.hands[0], s.selected);
    Render.renderBottom(s.bottom, s.bottomRevealed);

    // 庄家首攻
    s.turnSeat = s.dealerSeat;
    s.phase = 'PLAYING';
    Render.message('开始出牌！');
    Voice.playStart();

    setTimeout(() => this.runTurn(), 800);
  },

  /** 执行一个出牌回合 */
  runTurn() {
    const s = this.state;
    if (s.phase !== 'PLAYING') return;

    // 检查是否有人出完
    const emptySeat = s.hands.findIndex(h => h.length === 0);
    if (emptySeat !== -1) {
      setTimeout(() => this.endRound(emptySeat), 600);
      return;
    }

    Render.renderSeat(s.turnSeat, ['我','右家','对家','左家'][s.turnSeat], s.hands[s.turnSeat].length, s.turnSeat === s.dealerSeat, true);

    if (s.turnSeat === 0) {
      Render.message('轮到你出牌');
      Voice.yourTurn();
      Render.setMainAction('出牌', () => this.playMyCards());
    } else {
      Render.setMainAction('AI 出牌中…', () => {}, { disabled: true });
      setTimeout(() => {
        let cards;
        if (s.currentTrick.length === 0) {
          cards = AI.lead(s.hands[s.turnSeat], s.level, s.trumpSuit);
        } else {
          const lead = this._leadInfo();
          const partner = (s.dealerSeat + 2) % 4;
          const isPartnerWin = s.currentTrick.length > 0 && s.currentTrick[0].seat === partner;
          const deskScore = Engine.scoreOf(s.currentTrick.flatMap(t => t.cards));
          cards = AI.follow(s.hands[s.turnSeat], lead, s.level, s.trumpSuit, { isPartnerWin, tablePoints: deskScore });
        }
        this.submitPlay(s.turnSeat, cards);
      }, 900);
    }
  },

  _leadInfo() {
    const s = this.state;
    if (!s.currentTrick.length) return null;
    const lead = s.currentTrick[0];
    const first = lead.cards[0];
    return {
      cards: lead.cards,
      leadSuit: Engine.isTrump(first, s.level, s.trumpSuit) ? 'TRUMP' : first.suit,
      winningKey: Engine.trickKeyOf(lead.cards, Engine.isTrump(first, s.level, s.trumpSuit) ? 'TRUMP' : first.suit, s.level, s.trumpSuit),
      winningPattern: Engine.patternOf(lead.cards)
    };
  },

  playMyCards() {
    const s = this.state;
    if (s.selected.length === 0) { Render.toast('请先选牌'); return; }
    const cards = s.hands[0].filter(c => s.selected.includes(c.id));
    const leadSuit = s.currentTrick.length === 0 ? null : this._leadInfo().leadSuit;
    const leadCount = s.currentTrick.length === 0 ? null : s.currentTrick[0].cards.length;
    const hint = Engine.playHint(s.hands[0], cards, leadSuit, leadCount, s.level, s.trumpSuit);
    if (hint) { Render.toast(hint); return; }
    this.submitPlay(0, cards);
  },

  submitPlay(seat, cards) {
    const s = this.state;
    s.hands[seat] = s.hands[seat].filter(c => !cards.some(x => x.id === c.id));
    s.currentTrick.push({ seat, cards });
    // 更新记牌器
    cards.forEach(c => {
      s.allPlayed.push(c);
      if (!c.isJoker) {
        const k = `${c.suit}:${c.rank}`;
        s.seenCounts[k] = (s.seenCounts[k] || 0) + 1;
      }
    });
    this.renderCounter();

    if (s.currentTrick.length === 1) {
      const first = cards[0];
      s.leadSuit = Engine.isTrump(first, s.level, s.trumpSuit) ? 'TRUMP' : first.suit;
      s.leadCount = cards.length;
    }

    Render.renderPlayed(seat, cards);
    cards.forEach(c => Voice.playCard(c));

    if (s.currentTrick.length === 4) {
      setTimeout(() => this.resolveTrick(), 600);
    } else {
      s.turnSeat = (seat + 1) % 4;
      Render.renderSeat(seat, ['我','右家','对家','左家'][seat], s.hands[seat].length, seat === s.dealerSeat, false);
      setTimeout(() => this.runTurn(), 500);
    }
  },

  resolveTrick() {
    const s = this.state;
    // 找最大
    let winner = s.currentTrick[0];
    for (let i = 1; i < 4; i++) {
      const keyA = Engine.trickKeyOf(s.currentTrick[i].cards, s.leadSuit, s.level, s.trumpSuit);
      const keyB = Engine.trickKeyOf(winner.cards, s.leadSuit, s.level, s.trumpSuit);
      if (Engine.beatsKey(keyA, keyB)) winner = s.currentTrick[i];
    }
    // 收分
    const trickCards = s.currentTrick.flatMap(t => t.cards);
    const score = Engine.scoreOf(trickCards);
    const winnerIsZhuang = winner.seat === s.dealerSeat || winner.seat === (s.dealerSeat + 2) % 4;
    if (winnerIsZhuang) s.zhuangTotal += score;
    else s.xianTotal += score;

    Render.toast(`${['我','右家','对家','左家'][winner.seat]} 赢下本墩${score ? ` +${score}分` : ''}`);

    s.lastTrickWinner = winner.seat;
    for (let i = 0; i < 4; i++) Render.renderPlayed(i, []);
    s.currentTrick = [];
    s.turnSeat = winner.seat;
    s.trickIndex++;

    const emptySeat = s.hands.findIndex(h => h.length === 0);
    if (emptySeat !== -1) {
      setTimeout(() => this.endRound(emptySeat), 800);
      return;
    }
    setTimeout(() => this.runTurn(), 800);
  },

  endRound(emptySeat) {
    const s = this.state;
    s.phase = 'SETTLING';

    // 抠底判定：最后一墩由闲家赢
    const winnerIsXian = s.lastTrickWinner !== s.dealerSeat && s.lastTrickWinner !== (s.dealerSeat + 2) % 4;
    const laodi = winnerIsXian;
    let xianFinal = s.xianTotal;
    if (laodi) xianFinal += s.bottomPoints * 2;

    // 最后一手（闲家抠底那一手）是否含当前级牌
    const lastTrickCards = s.currentTrick.flatMap(t => t.cards);
    const lastHandHasLevel = laodi && lastTrickCards.some(c => c.rank === s.level);

    // 结算
    let result, upgradeLevels = 0, upgradeReason = 'none', nextDeatler = s.dealerSeat;
    const zhuangTeam = s.dealerSeat % 2;
    const xianTeam = 1 - zhuangTeam;

    // ===== 速升回退判定（优先于常规升级）=====
    let rollbackApplied = null;
    if (s.ruleMode === 'fast' && (s.level === 'J' || s.level === 'A') && laodi && xianFinal >= Engine.XIAN_THRESHOLD && lastHandHasLevel) {
      // 打 J/A 被闲家级牌抠底且过线 → 庄家回退
      const target = Engine.LEVEL_CARD_LAODI_ROLLBACK[s.level];
      // 但若底牌 3 王 + 闲家过线抠底 → 优先按"三王直达 J"
      if (!(s.bottomJokers === 3)) {
        s.levels[zhuangTeam] = target;
        rollbackApplied = { from: s.level, to: target };
        result = `速升回退！庄家打 ${s.level} 被闲家抠底，级别回 ${target}`;
        nextDeatler = s.dealerSeat; // 庄家同座继续坐庄
        upgradeReason = 'rollback';
        Render.modal('本局结算', `
          <h4 style="color:#d43f3a">${result}</h4>
          <p>闲家得分：${xianFinal}（含抠底×2）</p>
          <p>双方不升级、积分不变</p>
          <p>庄家级别回 ${target}，继续坐庄</p>
        `, [{ label: '继续', onClick: () => { s.level = s.levels[s.dealerSeat % 2]; this.newGame(); } }]);
        Voice.lose();
        return;
      }
    }

    // ===== 常规结算 =====
    if (xianFinal < Engine.XIAN_THRESHOLD) {
      // 庄家方胜
      result = `庄家方胜！闲家得分 ${xianFinal}`;
      nextDeatler = (s.dealerSeat + 2) % 4; // 换盟友坐庄
      if (!laodi) {
        upgradeLevels = s.bottomJokers > 0 ? s.bottomJokers * 3 : 1;
        upgradeReason = s.bottomJokers > 0 ? 'zhaixing' : 'normal';
      }
    } else {
      // 闲家胜
      result = `闲家胜！闲家得分 ${xianFinal}`;
      nextDeatler = (s.dealerSeat + 1) % 4; // 闲家下家坐庄
      if (laodi) {
        upgradeLevels = s.bottomJokers > 0 ? s.bottomJokers * 3 : 1;
        upgradeReason = s.bottomJokers > 0 ? 'zhaixing' : 'normal';
      }
    }

    // 速升规则：打 3 三王入底 → 直接升 J
    if (s.ruleMode === 'fast' && s.level === '3' && s.bottomJokers === 3 && upgradeLevels > 0) {
      const curIdx = Engine.LEVEL_ORDER.indexOf(s.level);
      const jIdx = Engine.LEVEL_ORDER.indexOf(Engine.LEVEL3_FAST_TARGET);
      upgradeLevels = jIdx - curIdx;
      upgradeReason = 'fast';
      result += '（速升·打3三王直达J）';
    }

    // 速升规则：打 J/A 底牌 3 王 + 闲家过线抠底 → 闲家直接升 J（优先于回退）
    if (s.ruleMode === 'fast' && (s.level === 'J' || s.level === 'A') && s.bottomJokers === 3 && laodi && xianFinal >= Engine.XIAN_THRESHOLD) {
      const winTeam = xianTeam;
      const curIdx = Engine.LEVEL_ORDER.indexOf(s.levels[winTeam]);
      const jIdx = Engine.LEVEL_ORDER.indexOf('J');
      if (curIdx < jIdx) {
        upgradeLevels = jIdx - curIdx;
        upgradeReason = 'fast';
        result += '（三王抠底·闲家直达J）';
      }
    }

    // 应用升级
    if (upgradeLevels > 0) {
      const winTeam = xianFinal < Engine.XIAN_THRESHOLD ? zhuangTeam : xianTeam;
      const curIdx = Engine.LEVEL_ORDER.indexOf(s.levels[winTeam]);
      const newIdx = Math.min(curIdx + upgradeLevels, Engine.LEVEL_ORDER.length - 1);
      s.levels[winTeam] = Engine.LEVEL_ORDER[newIdx];
      s.scores[winTeam] += upgradeLevels * 10;
      s.scores[1 - winTeam] -= upgradeLevels * 10;
    }

    // 打过 A 判定（庄家方在 A 级赢下本局）
    const matchOver = s.levels[zhuangTeam] === 'A' && xianFinal < Engine.XIAN_THRESHOLD;

    Render.modal('本局结算', `
      <h4>${result}</h4>
      <p>闲家得分：${s.xianTotal}${laodi ? ` + 抠底${s.bottomPoints * 2}` : ''} = ${xianFinal}</p>
      <p>底牌分：${s.bottomPoints}${laodi ? '（×2）' : ''}，底牌大王：${s.bottomJokers} 个</p>
      <p>升级：${upgradeLevels} 级（${upgradeReason}）</p>
      <p>我方级别：${s.levels[0]}，对方级别：${s.levels[1]}</p>
      <p>积分：我方 ${s.scores[0]}，对方 ${s.scores[1]}</p>
      ${matchOver ? '<p style="color:red;font-weight:bold">打过 A，整场结束！</p>' : ''}
    `, [{ label: '再来一局', onClick: () => { s.dealerSeat = nextDeatler; s.level = s.levels[s.dealerSeat % 2]; this.newGame(); } }]);

    if (xianFinal >= Engine.XIAN_THRESHOLD) Voice.lose(); else Voice.win();
  },

  toggleSelect(cardId) {
    const s = this.state;
    if (s.phase !== 'PLAYING' || s.turnSeat !== 0) return;
    const idx = s.selected.indexOf(cardId);
    if (idx >= 0) s.selected.splice(idx, 1);
    else s.selected.push(cardId);
    Render.renderHand(s.hands[0], s.selected);
  },

  hint() {
    const s = this.state;
    if (s.phase !== 'PLAYING' || s.turnSeat !== 0) return;
    let cards;
    if (s.currentTrick.length === 0) {
      cards = AI.lead(s.hands[0], s.level, s.trumpSuit);
    } else {
      const lead = this._leadInfo();
      cards = AI.follow(s.hands[0], lead, s.level, s.trumpSuit, { isPartnerWin: false, tablePoints: 0 });
    }
    s.selected = cards.map(c => c.id);
    Render.renderHand(s.hands[0], s.selected);
    Render.hint('已为你选好牌');
  },

  sortHand() {
    const s = this.state;
    s.hands[0] = Engine.sortHand(s.hands[0], s.level, s.trumpSuit);
    Render.renderHand(s.hands[0], s.selected);
  },

  showRules() {
    Render.modal('攉龙规则速查', `
      <h4>基本配置</h4>
      <p>4 人 3 副牌 162 张，每人 39 张，底牌 6 张。0/2 一队，1/3 一队。</p>
      <h4>主牌</h4>
      <p>大王 > 小王 > 主级牌 > 副级牌 > 主2 > 副2 > 主花色牌（2 是常主）。</p>
      <h4>牌型</h4>
      <p>单张 / 对子（同点同花色两张）/ 三张（同点同花色三张）。</p>
      <h4>跟牌</h4>
      <p>首家花色必须跟同花色同张数；没有该花色可毙（主牌）或垫牌。</p>
      <h4>计分</h4>
      <p>5=5 分，10=10 分，K=10 分，全场 300 分。闲家 ≥120 分过线闲家胜。</p>
      <h4>抠底</h4>
      <p>闲家赢下最后一轮，底牌分 ×2。</p>
      <h4>升级</h4>
      <p>级别序列 3→4→…→K→A。打过 A 才算赢。底牌有 N 个大王，赢方升 3N 级。</p>
      <h4>速升回退</h4>
      <p>打 J/A 被闲家级牌抠底且过线 → 庄家级别回退（J→3，A→J）。</p>
    `, [{ label: '知道了' }]);
  },

  /** 渲染记牌器 */
  renderCounter() {
    const s = this.state;
    const box = document.getElementById('counterStrip');
    if (!s.allPlayed.length) { box.classList.add('hidden'); return; }
    box.classList.remove('hidden');

    const ranks = ['3','4','5','6','7','8','9','10','J','Q','K','A','2'];
    let html = '<div class="cs-row"><span class="cs-label">点数</span>';
    ranks.forEach(r => {
      html += `<span class="cs-cell">${r}</span>`;
    });
    html += '</div>';

    Engine.SUITS.forEach(suit => {
      html += `<div class="cs-row"><span class="cs-label">${Engine.SUIT_SYMBOL[suit]}</span>`;
      ranks.forEach(r => {
        const remain = Engine.remaining(s.seenCounts, suit, r);
        html += `<span class="cs-cell ${remain === 0 ? 'zero' : ''}">${remain}</span>`;
      });
      html += '</div>';
    });

    box.innerHTML = html;
  }
};

window.addEventListener('DOMContentLoaded', () => App.init());
