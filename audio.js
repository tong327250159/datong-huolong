/* ============================================================
 * 语音播报
 * 复用原 APK 的 wav 资源：assets/voice/{cf,cm,df,dm}/
 *  c=女, d=男; f=?, m=?（按原文件沿用）
 * 命名：p/s/t + 点数（p2..pA, s2..sA, t2..tA）= 三种花色的点数播报
 *       bj=bury埋底, declare=亮主, follow=跟牌, kill=毙牌, kouwang=扣王
 *       liu=垫牌, lose=输, win=赢, turn=轮到, play_start=开局
 *       pbj=大王, pjq=?, psj=小王, low1/low2=低分提示
 * ============================================================ */

const Voice = {
  enabled: true,
  voiceSet: 'cm', // 默认女声
  audioCache: {},

  /** 设置声线 */
  setVoiceSet(set) { this.voiceSet = set; },

  /** 播放 wav */
  play(name) {
    if (!this.enabled) return;
    try {
      const path = `assets/voice/${this.voiceSet}/${name}.wav`;
      if (!this.audioCache[path]) {
        this.audioCache[path] = new Audio(path);
      }
      const a = this.audioCache[path];
      a.currentTime = 0;
      a.volume = 0.8;
      a.play().catch(() => {});
    } catch (e) {}
  },

  /** 报牌：根据牌播放对应语音 */
  playCard(card) {
    if (card.isBigJoker) { this.play('pbj'); return; }
    if (card.isSmallJoker) { this.play('psj'); return; }
    // 花色前缀：S=t(黑桃) H=s(红桃) D=p(方块) C=p(梅花)
    const suitPrefix = { S: 't', H: 's', D: 'p', C: 'p' }[card.suit] || 'p';
    let name;
    if (card.rank === 'J') name = 'pj';
    else if (card.rank === 'Q') name = 'pq';
    else if (card.rank === 'K') name = 'pk';
    else if (card.rank === 'A') name = 'pa';
    else name = suitPrefix + card.rank; // 3..10
    this.play(name);
  },

  /** 轮到你 */
  yourTurn() { this.play('turn'); },
  /** 亮主 */
  declare() { this.play('declare'); },
  /** 埋底 */
  bury() { this.play('bury'); },
  /** 跟牌 */
  follow() { this.play('follow'); },
  /** 毙牌 */
  kill() { this.play('kill'); },
  /** 垫牌 */
  liu() { this.play('liu'); },
  /** 扣王 */
  kouwang() { this.play('kouwang'); },
  /** 赢 */
  win() { this.play('win'); },
  /** 输 */
  lose() { this.play('lose'); },
  /** 开局 */
  playStart() { this.play('play_start'); }
};

if (typeof window !== 'undefined') window.Voice = Voice;
