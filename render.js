/* ============================================================
 * 渲染模块：把游戏状态画到 DOM 上
 * ============================================================ */

const Render = {

  /** 创建一张牌的 DOM */
  cardEl(card, opts = {}) {
    const el = document.createElement('div');
    const isRed = card.isBigJoker || card.suit === 'H' || card.suit === 'D';
    el.className = 'card ' + (isRed ? 'red' : 'black');
    if (opts.back) {
      el.className = 'card back';
      el.dataset.cardId = card.id;
      return el;
    }
    el.dataset.cardId = card.id;
    if (card.isBigJoker) {
      el.innerHTML = '<div class="corner"><div class="rank">王</div></div><div class="big-joker">大王</div>';
    } else if (card.isSmallJoker) {
      el.innerHTML = '<div class="corner"><div class="rank">王</div></div><div class="small-joker">小王</div>';
    } else {
      const sym = Engine.SUIT_SYMBOL[card.suit];
      el.innerHTML = `<div class="corner"><div class="rank">${card.rank}</div><div class="suit">${sym}</div></div><div class="center-suit">${sym}</div>`;
    }
    if (opts.selected) el.classList.add('selected');
    if (opts.playing) el.classList.add('playing');
    return el;
  },

  /** 渲染自家手牌 */
  renderHand(hand, selectedIds = []) {
    const area = document.getElementById('handArea');
    area.innerHTML = '';
    hand.forEach(card => {
      const el = this.cardEl(card, { selected: selectedIds.includes(card.id) });
      el.addEventListener('click', () => App.toggleSelect(card.id));
      area.appendChild(el);
    });
  },

  /** 渲染某座位的出牌 */
  renderPlayed(seatIdx, cards) {
    const area = document.getElementById(`played${this._seatName(seatIdx)}`);
    area.innerHTML = '';
    cards.forEach(card => {
      area.appendChild(this.cardEl(card, { playing: true }));
    });
  },

  _seatName(idx) {
    // 座位 0=我(Bottom/Me) 1=右家(Right) 2=对家(Top) 3=左家(Left)
    return ['Me', 'Right', 'Top', 'Left'][idx];
  },

  /** 渲染底牌 */
  renderBottom(cards, revealed) {
    const area = document.getElementById('bottomCards');
    area.innerHTML = '';
    cards.forEach(card => {
      area.appendChild(this.cardEl(card, { back: !revealed }));
    });
  },

  /** 渲染座位信息 */
  renderSeat(seatIdx, name, count, isDealer=false, isTurn=false) {
    const prefix = this._seatName(seatIdx);
    document.getElementById(`name${prefix}`).textContent = name;
    document.getElementById(`stats${prefix}`).textContent = `剩 ${count} 张${isDealer ? ' · 庄' : ''}`;
    document.getElementById(`seat${prefix}`).classList.toggle('turning', isTurn);
  },

  /** 中央消息 */
  message(text) {
    document.getElementById('centerMessage').textContent = text;
  },

  /** 提示栏 */
  hint(text) {
    document.getElementById('hintBar').textContent = text;
  },

  /** 顶部状态 */
  renderTop(levelRank, trumpSuit, scoreZhuang, scoreXian) {
    document.getElementById('levelBadge').textContent = `打 ${levelRank}`;
    document.getElementById('trumpSuit').textContent = trumpSuit ? `主：${Engine.SUIT_NAME[trumpSuit]}` : '主：未定';
    document.getElementById('scoreZhuang').textContent = scoreZhuang;
    document.getElementById('scoreXian').textContent = scoreXian;
  },

  /** 主操作按钮 */
  setMainAction(label, onClick, opts = {}) {
    const box = document.getElementById('mainActions');
    box.innerHTML = '';
    const btn = document.createElement('button');
    btn.className = 'act-btn primary big' + (opts.ghost ? ' ghost' : '');
    btn.textContent = label;
    btn.disabled = !!opts.disabled;
    btn.addEventListener('click', onClick);
    box.appendChild(btn);
  },

  /** Toast */
  toast(text, ms = 2000) {
    const t = document.getElementById('toast');
    t.textContent = text;
    t.classList.remove('hidden');
    clearTimeout(this._toastTimer);
    this._toastTimer = setTimeout(() => t.classList.add('hidden'), ms);
  },

  /** 弹窗 */
  modal(title, bodyHtml, actions = []) {
    document.getElementById('modalTitle').textContent = title;
    document.getElementById('modalBody').innerHTML = bodyHtml;
    const abox = document.getElementById('modalActions');
    abox.innerHTML = '';
    actions.forEach(a => {
      const btn = document.createElement('button');
      btn.className = 'act-btn';
      btn.textContent = a.label;
      btn.addEventListener('click', () => {
        if (a.onClick) a.onClick();
        document.getElementById('modalMask').classList.add('hidden');
      });
      abox.appendChild(btn);
    });
    document.getElementById('modalMask').classList.remove('hidden');
  }
};

if (typeof window !== 'undefined') window.Render = Render;
