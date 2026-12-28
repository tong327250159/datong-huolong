export type Seat = 0 | 1 | 2 | 3;
export type TeamId = 0 | 1;

/** 座位分队：0/2 一队，1/3 一队（左右方合作） */
export const TEAM_OF_SEAT: readonly TeamId[] = [0, 1, 0, 1];

export function teamOf(seat: Seat): TeamId {
  return TEAM_OF_SEAT[seat] === 1 ? 1 : 0;
}

export function opposite(seat: Seat): Seat {
  return ((seat + 2) % 4) as Seat;
}

export function nextSeat(seat: Seat): Seat {
  return ((seat + 1) % 4) as Seat;
}