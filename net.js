/* ============================================================
 * 联网模块 v1 —— 基于 PeerJS P2P
 *  - 房主：创建房间号，发牌，广播状态
 *  - 客人：输入房间号加入，收手牌，广播出牌
 *  - 协议：JSON 消息 {type, ...}
 * ============================================================ */

const Net = {
  peer: null,
  roomId: null,
  isHost: false,
  connections: {},      // seat -> peer connection
  mySeat: 0,
  onMessage: null,      // 回调 (msg) => void
  onJoin: null,        // 回调 (seat) => void
  onLeave: null,       // 回调 (seat) => void

  /** 房主创建房间 */
  host() {
    return new Promise((resolve, reject) => {
      const roomId = 'hl-' + Math.random().toString(36).slice(2, 6);
      this.peer = new Peer(roomId);
      this.roomId = roomId;
      this.isHost = true;

      this.peer.on('open', (id) => {
        console.log('房主房间号:', id);
        resolve(id);
      });

      this.peer.on('connection', (conn) => {
        conn.on('open', () => {
          // 分配座位：房主=0，客人依次 1/2/3
          const seat = this._nextGuestSeat();
          this.connections[seat] = conn;
          conn.send({ type: 'WELCOME', seat });
          if (this.onJoin) this.onJoin(seat);
        });
        conn.on('data', (msg) => {
          if (this.onMessage) this.onMessage(msg);
        });
        conn.on('close', () => {
          const seat = this._findSeatByConn(conn);
          if (seat >= 0) {
            delete this.connections[seat];
            if (this.onLeave) this.onLeave(seat);
          }
        });
      });

      this.peer.on('error', (err) => reject(err));
    });
  },

  /** 客人加入房间 */
  join(roomId) {
    return new Promise((resolve, reject) => {
      this.peer = new Peer();
      this.isHost = false;

      this.peer.on('open', () => {
        const conn = this.peer.connect(roomId);
        conn.on('open', () => {
          this.connections[0] = conn; // 房主
          conn.on('data', (msg) => {
            if (msg.type === 'WELCOME') {
              this.mySeat = msg.seat;
              resolve(msg.seat);
            }
            if (this.onMessage) this.onMessage(msg);
          });
        });
        conn.on('error', (err) => reject(err));
        conn.on('close', () => {
          if (this.onLeave) this.onLeave(0);
        });
      });

      this.peer.on('error', (err) => reject(err));
    });
  },

  /** 广播给所有连接（房主用） */
  broadcast(msg) {
    for (const seat in this.connections) {
      try { this.connections[seat].send(msg); } catch (e) {}
    }
  },

  /** 发给房主（客人用） */
  sendToHost(msg) {
    if (this.connections[0]) {
      try { this.connections[0].send(msg); } catch (e) {}
    }
  },

  _nextGuestSeat() {
    for (let i = 1; i <= 3; i++) {
      if (!this.connections[i]) return i;
    }
    return -1;
  },

  _findSeatByConn(conn) {
    for (const seat in this.connections) {
      if (this.connections[seat] === conn) return parseInt(seat);
    }
    return -1;
  },

  playerCount() {
    return 1 + Object.keys(this.connections).length;
  },

  close() {
    if (this.peer) this.peer.destroy();
    this.peer = null;
    this.connections = {};
  }
};

if (typeof window !== 'undefined') window.Net = Net;
