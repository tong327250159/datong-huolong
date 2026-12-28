import { randomBytes, scryptSync, timingSafeEqual } from 'node:crypto';

/** 去掉了 0/O/1/I 等易混字符，方便口头报房号 */
const ROOM_CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

const SCRYPT_KEYLEN = 32;

export function newToken(): string {
  return randomBytes(32).toString('hex');
}

export function newPlayerId(): string {
  return `p_${randomBytes(8).toString('hex')}`;
}

export function newConnectionId(): string {
  return `c_${randomBytes(6).toString('hex')}`;
}

export function hashPassword(password: string): string {
  const salt = randomBytes(16).toString('hex');
  const hash = scryptSync(password, salt, SCRYPT_KEYLEN).toString('hex');
  return `scrypt$${salt}$${hash}`;
}

export function verifyPassword(password: string, stored: string): boolean {
  const parts = stored.split('$');
  if (parts.length !== 3) return false;
  const [algo, salt, expectedHex] = parts;
  if (algo !== 'scrypt' || !salt || !expectedHex) return false;

  let expected: Buffer;
  try {
    expected = Buffer.from(expectedHex, 'hex');
  } catch {
    return false;
  }
  if (expected.length === 0) return false;

  const actual = scryptSync(password, salt, expected.length);
  if (actual.length !== expected.length) return false;
  return timingSafeEqual(actual, expected);
}

export function generateRoomCode(length: number): string {
  const size = Math.max(4, Math.min(8, length));
  const bytes = randomBytes(size);
  let code = '';
  for (let i = 0; i < size; i += 1) {
    const byte = bytes[i] ?? 0;
    code += ROOM_CODE_ALPHABET[byte % ROOM_CODE_ALPHABET.length];
  }
  return code;
}

export function isRoomCodeShaped(code: string): boolean {
  if (code.length < 4 || code.length > 8) return false;
  for (const ch of code) {
    if (!ROOM_CODE_ALPHABET.includes(ch)) return false;
  }
  return true;
}