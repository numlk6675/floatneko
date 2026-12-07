import { timingSafeEqual } from 'node:crypto';
import type { ChatMessage } from './store.js';

export class GatewayError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

export function checkToken(candidate: string | undefined | null, token: string): boolean {
  if (!candidate || !token) return false;
  const supplied = Buffer.from(candidate);
  const expected = Buffer.from(token);
  return supplied.length === expected.length && timingSafeEqual(supplied, expected);
}

export function bodyObject(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) {
    throw new GatewayError(400, '请求内容必须是 JSON 对象');
  }
  return value as Record<string, unknown>;
}

export function optionalString(value: unknown, field: string, maxLength: number): string | undefined {
  if (value === undefined) return undefined;
  if (typeof value !== 'string' || !value.trim() || value.length > maxLength || value.includes('\0')) {
    throw new GatewayError(400, '无效的字段 ' + field);
  }
  return value.trim();
}

export function publicMessage(message: ChatMessage): Omit<ChatMessage, 'imagePath'> {
  const { id, chatId, role, text, imageUrl, attachmentName, attachmentMime, attachmentSize, replyToId, createdAt } = message;
  return { id, chatId, role, text, imageUrl, attachmentName, attachmentMime, attachmentSize, replyToId, createdAt };
}
