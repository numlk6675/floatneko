import { randomUUID } from 'node:crypto';
import { mkdirSync } from 'node:fs';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { DEFAULT_BOT_NAME, type GatewayConfig } from './config.js';

export interface Chat {
  id: string;
  title: string;
  acpSessionId: string | null;
  cwd: string;
  model: string | null;
  thinkingLevel: string | null;
  mode: string | null;
  systemPrompt: string | null;
  createdAt: number;
  updatedAt: number;
  lastMessagePreview?: string;
}

export interface ChatMessage {
  id: string;
  chatId: string;
  role: 'user' | 'assistant';
  text: string;
  imageUrl: string | null;
  imagePath: string | null;
  attachmentName: string | null;
  attachmentMime: string | null;
  attachmentSize: number | null;
  replyToId: string | null;
  createdAt: number;
}

export interface DesktopEventRecord {
  id: string;
  conversationId: string | null;
  projectName: string;
  title: string;
  summary: string;
  status: 'done' | 'error';
  read: boolean;
  createdAt: number;
}

export interface TodoNoteRecord {
  id: string;
  text: string;
  done: boolean;
  sourceEventId: string | null;
  createdAt: number;
  updatedAt: number;
}

type ChatPatch = Partial<Pick<Chat, 'title' | 'cwd' | 'model' | 'thinkingLevel' | 'mode' | 'systemPrompt'>>;
type NewMessage = Pick<ChatMessage, 'chatId' | 'role' | 'text'> &
  Partial<Omit<ChatMessage, 'chatId' | 'role' | 'text'>>;

const chatColumns = 'id, title, acp_session_id AS acpSessionId, cwd, model, thinking_level AS thinkingLevel, mode, system_prompt AS systemPrompt, created_at AS createdAt, updated_at AS updatedAt';
const messageColumns = 'id, chat_id AS chatId, role, text, image_url AS imageUrl, image_path AS imagePath, attachment_name AS attachmentName, attachment_mime AS attachmentMime, attachment_size AS attachmentSize, reply_to_id AS replyToId, created_at AS createdAt';
const desktopEventColumns = 'id, conversation_id AS conversationId, project_name AS projectName, title, summary, status, read, created_at AS createdAt';
const todoColumns = 'id, text, done, source_event_id AS sourceEventId, created_at AS createdAt, updated_at AS updatedAt';

type DesktopEventRow = Omit<DesktopEventRecord, 'read'> & { read: number };
type TodoNoteRow = Omit<TodoNoteRecord, 'done'> & { done: number };

export class ChatStore {
  private readonly db: DatabaseSync;

  constructor(config: Pick<GatewayConfig, 'dataDir' | 'defaultCwd'> & { botName?: string }) {
    mkdirSync(config.dataDir, { recursive: true, mode: 0o700 });
    this.db = new DatabaseSync(path.join(config.dataDir, 'chat.db'));
    try {
      this.db.exec(
        'PRAGMA busy_timeout = 5000; PRAGMA journal_mode = WAL; PRAGMA foreign_keys = ON;',
      );
      this.db.exec(
        `CREATE TABLE IF NOT EXISTS chats (
          id TEXT PRIMARY KEY, title TEXT NOT NULL, acp_session_id TEXT, cwd TEXT NOT NULL,
          model TEXT, thinking_level TEXT, mode TEXT, system_prompt TEXT, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS messages (
          id TEXT PRIMARY KEY, chat_id TEXT NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
          role TEXT NOT NULL, text TEXT NOT NULL, image_url TEXT, image_path TEXT,
          attachment_name TEXT, attachment_mime TEXT, attachment_size INTEGER,
          reply_to_id TEXT, created_at INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS messages_by_chat_date ON messages(chat_id, created_at);
        CREATE TABLE IF NOT EXISTS desktop_events (
          id TEXT PRIMARY KEY,
          conversation_id TEXT,
          project_name TEXT NOT NULL,
          title TEXT NOT NULL,
          summary TEXT NOT NULL,
          status TEXT NOT NULL DEFAULT 'done',
          read INTEGER NOT NULL DEFAULT 0,
          created_at INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_desktop_events_created ON desktop_events(created_at DESC);
        CREATE TABLE IF NOT EXISTS todo_notes (
          id TEXT PRIMARY KEY,
          text TEXT NOT NULL,
          done INTEGER NOT NULL DEFAULT 0,
          source_event_id TEXT,
          created_at INTEGER NOT NULL,
          updated_at INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_todo_notes_order ON todo_notes(done ASC, updated_at DESC);`,
      );
      const existingChatCols = new Set(
        (this.db.prepare('PRAGMA table_info(chats)').all() as Array<{ name: string }>).map((col) => col.name),
      );
      if (!existingChatCols.has('system_prompt')) this.db.exec('ALTER TABLE chats ADD COLUMN system_prompt TEXT;');
      if (!existingChatCols.has('mode')) this.db.exec('ALTER TABLE chats ADD COLUMN mode TEXT;');
      const existingCols = new Set(
        (this.db.prepare('PRAGMA table_info(messages)').all() as Array<{ name: string }>).map((col) => col.name),
      );
      if (!existingCols.has('attachment_name')) this.db.exec('ALTER TABLE messages ADD COLUMN attachment_name TEXT;');
      if (!existingCols.has('attachment_mime')) this.db.exec('ALTER TABLE messages ADD COLUMN attachment_mime TEXT;');
      if (!existingCols.has('attachment_size')) this.db.exec('ALTER TABLE messages ADD COLUMN attachment_size INTEGER;');
      const now = Date.now();
      this.db.prepare(
        `INSERT INTO chats (id, title, cwd, created_at, updated_at)
         SELECT 'default', ?, ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM chats)`,
      ).run(config.botName ?? DEFAULT_BOT_NAME, config.defaultCwd, now, now);
    } catch (error) {
      this.db.close();
      throw error;
    }
  }

  listChats(): Chat[] {
    return this.db.prepare(
      `SELECT ${chatColumns}, COALESCE((
        SELECT CASE WHEN text <> '' THEN substr(text, 1, 160)
                    WHEN attachment_mime = 'image/gif' THEN '[GIF]'
                    WHEN attachment_mime IS NOT NULL AND attachment_mime NOT LIKE 'image/%' THEN '[文件] ' || COALESCE(attachment_name, '附件')
                    WHEN image_url IS NOT NULL THEN '[图片]' ELSE '' END
        FROM messages WHERE chat_id = chats.id ORDER BY created_at DESC, rowid DESC LIMIT 1
      ), '') AS lastMessagePreview
      FROM chats ORDER BY updated_at DESC, rowid DESC`,
    ).all() as unknown as Chat[];
  }

  getChat(id: string): Chat | undefined {
    return this.db.prepare(`SELECT ${chatColumns} FROM chats WHERE id = ?`).get(id) as Chat | undefined;
  }

  createChat(input: ChatPatch & Pick<Chat, 'cwd'>): Chat {
    const now = Date.now();
    return this.db.prepare(
      `INSERT INTO chats (id, title, cwd, model, thinking_level, mode, system_prompt, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING ${chatColumns}`,
    ).get(randomUUID(), input.title ?? '新对话', input.cwd, input.model ?? null, input.thinkingLevel ?? null,
      input.mode ?? null, input.systemPrompt ?? null, now, now) as unknown as Chat;
  }

  updateChat(id: string, patch: ChatPatch): Chat | undefined {
    const columns = {
      title: 'title',
      cwd: 'cwd',
      model: 'model',
      thinkingLevel: 'thinking_level',
      mode: 'mode',
      systemPrompt: 'system_prompt',
    } as const;
    const keys = (Object.keys(columns) as Array<keyof ChatPatch>).filter((key) => patch[key] !== undefined);
    if (!keys.length) return this.getChat(id);
    const assignments = keys.map((key) => columns[key] + ' = ?');
    const values: Array<string | null> = keys.map((key) => patch[key] ?? null);
    if (patch.cwd !== undefined && patch.systemPrompt !== undefined) {
      assignments.push(
        "acp_session_id = CASE WHEN cwd = ? AND COALESCE(system_prompt, '') = COALESCE(?, '') THEN acp_session_id ELSE NULL END",
      );
      values.push(patch.cwd, patch.systemPrompt ?? null);
    } else if (patch.cwd !== undefined) {
      assignments.push('acp_session_id = CASE WHEN cwd = ? THEN acp_session_id ELSE NULL END');
      values.push(patch.cwd);
    } else if (patch.systemPrompt !== undefined) {
      assignments.push(
        "acp_session_id = CASE WHEN COALESCE(system_prompt, '') = COALESCE(?, '') THEN acp_session_id ELSE NULL END",
      );
      values.push(patch.systemPrompt ?? null);
    }
    return this.db.prepare(
      `UPDATE chats SET ${assignments.join(', ')}, updated_at = ? WHERE id = ? RETURNING ${chatColumns}`,
    ).get(...values, Date.now(), id) as Chat | undefined;
  }

  deleteChat(id: string): boolean {
    return this.transaction(() => {
      const deleted = this.db.prepare(
        'DELETE FROM chats WHERE id = ? AND EXISTS (SELECT 1 FROM chats WHERE id <> ?)',
      ).run(id, id);
      if (deleted.changes === 0) return false;
      this.db.prepare('DELETE FROM messages WHERE chat_id = ?').run(id);
      return true;
    });
  }

  listMessages(chatId: string, limit = 150): ChatMessage[] {
    const safeLimit = Number.isSafeInteger(limit) && limit > 0 ? Math.min(limit, 1000) : 150;
    return (this.db.prepare(
      `SELECT ${messageColumns} FROM messages WHERE chat_id = ?
       ORDER BY created_at DESC, rowid DESC LIMIT ?`,
    ).all(chatId, safeLimit) as unknown as ChatMessage[]).reverse();
  }

  getMessage(id: string): ChatMessage | undefined {
    return this.db.prepare(`SELECT ${messageColumns} FROM messages WHERE id = ?`).get(id) as ChatMessage | undefined;
  }

  attachToMessage(id: string, attachment: {
    imageUrl: string;
    imagePath: string;
    attachmentName: string;
    attachmentMime: string;
    attachmentSize: number;
  }): ChatMessage | undefined {
    return this.db.prepare(
      `UPDATE messages
       SET image_url = ?, image_path = ?, attachment_name = ?, attachment_mime = ?, attachment_size = ?
       WHERE id = ? AND image_url IS NULL RETURNING ${messageColumns}`,
    ).get(
      attachment.imageUrl,
      attachment.imagePath,
      attachment.attachmentName,
      attachment.attachmentMime,
      attachment.attachmentSize,
      id,
    ) as ChatMessage | undefined;
  }

  addMessage(input: NewMessage): ChatMessage {
    return this.transaction(() => {
      const createdAt = input.createdAt ?? Date.now();
      const updated = this.db.prepare(
        'UPDATE chats SET updated_at = max(updated_at, ?) WHERE id = ?',
      ).run(createdAt, input.chatId);
      if (updated.changes === 0) throw new Error('Chat does not exist.');
      return this.db.prepare(
        `INSERT INTO messages (id, chat_id, role, text, image_url, image_path, attachment_name, attachment_mime, attachment_size, reply_to_id, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING ${messageColumns}`,
      ).get(
        input.id ?? randomUUID(),
        input.chatId,
        input.role,
        input.text,
        input.imageUrl ?? null,
        input.imagePath ?? null,
        input.attachmentName ?? null,
        input.attachmentMime ?? null,
        input.attachmentSize ?? null,
        input.replyToId ?? null,
        createdAt,
      ) as unknown as ChatMessage;
    });
  }

  clearMessages(chatId: string): void {
    this.db.prepare('DELETE FROM messages WHERE chat_id = ?').run(chatId);
  }

  setAcpSessionId(chatId: string, sessionId: string | null): void {
    this.db.prepare('UPDATE chats SET acp_session_id = ? WHERE id = ?').run(sessionId, chatId);
  }

  resetChat(chatId: string, clearHistory: boolean): void {
    this.transaction(() => {
      this.setAcpSessionId(chatId, null);
      if (clearHistory) this.clearMessages(chatId);
      this.db.prepare('UPDATE chats SET updated_at = ? WHERE id = ?').run(Date.now(), chatId);
    });
  }

  addDesktopEvent(input: {
    conversationId?: string | null;
    projectName?: string;
    title?: string;
    summary: string;
    status?: 'done' | 'error';
  }): DesktopEventRecord {
    const event: DesktopEventRecord = {
      id: 'de_' + randomUUID().replace(/-/g, '').slice(0, 16),
      conversationId: input.conversationId ?? null,
      projectName: (input.projectName?.trim() || 'Antigravity').slice(0, 80),
      title: (input.title ?? '').slice(0, 120),
      summary: input.summary.slice(0, 500),
      status: input.status === 'error' ? 'error' : 'done',
      read: false,
      createdAt: Date.now(),
    };
    this.transaction(() => {
      this.db.prepare(
        `INSERT INTO desktop_events (id, conversation_id, project_name, title, summary, status, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      ).run(event.id, event.conversationId, event.projectName, event.title, event.summary, event.status, event.createdAt);
      this.db.exec(
        `DELETE FROM desktop_events WHERE id NOT IN (
           SELECT id FROM desktop_events ORDER BY created_at DESC, rowid DESC LIMIT 100
         )`,
      );
    });
    return event;
  }

  listDesktopEvents(limit = 60): DesktopEventRecord[] {
    const rows = this.db.prepare(
      `SELECT ${desktopEventColumns} FROM desktop_events ORDER BY created_at DESC, rowid DESC LIMIT ?`,
    ).all(limit) as unknown as DesktopEventRow[];
    return rows.map((row) => ({ ...row, read: Boolean(row.read) }));
  }

  getUnreadDesktopEventCount(): number {
    const row = this.db.prepare('SELECT COUNT(*) AS count FROM desktop_events WHERE read = 0').get();
    return Number(row?.count ?? 0);
  }

  markAllDesktopEventsRead(): void {
    this.db.prepare('UPDATE desktop_events SET read = 1 WHERE read = 0').run();
  }

  deleteDesktopEvent(id: string): boolean {
    return this.db.prepare('DELETE FROM desktop_events WHERE id = ?').run(id).changes !== 0;
  }

  clearDesktopEvents(): void {
    this.db.prepare('DELETE FROM desktop_events').run();
  }

  listTodos(limit = 200): TodoNoteRecord[] {
    const rows = this.db.prepare(
      `SELECT ${todoColumns} FROM todo_notes ORDER BY done ASC, updated_at DESC, rowid DESC LIMIT ?`,
    ).all(limit) as unknown as TodoNoteRow[];
    return rows.map((row) => ({ ...row, done: Boolean(row.done) }));
  }

  addTodo(input: { text: string; sourceEventId?: string | null }): TodoNoteRecord {
    const now = Date.now();
    const todo: TodoNoteRecord = {
      id: 'todo_' + randomUUID().replace(/-/g, '').slice(0, 16),
      text: input.text.trim().slice(0, 500),
      done: false,
      sourceEventId: input.sourceEventId ?? null,
      createdAt: now,
      updatedAt: now,
    };
    this.db.prepare(
      `INSERT INTO todo_notes (id, text, source_event_id, created_at, updated_at) VALUES (?, ?, ?, ?, ?)`,
    ).run(todo.id, todo.text, todo.sourceEventId, todo.createdAt, todo.updatedAt);
    return todo;
  }

  updateTodo(id: string, patch: { text?: string; done?: boolean }): TodoNoteRecord | null {
    const row = this.db.prepare(
      `UPDATE todo_notes SET text = COALESCE(?, text), done = COALESCE(?, done), updated_at = ?
       WHERE id = ? RETURNING ${todoColumns}`,
    ).get(patch.text?.trim().slice(0, 500) ?? null, patch.done === undefined ? null : Number(patch.done),
      Date.now(), id) as TodoNoteRow | undefined;
    return row ? { ...row, done: Boolean(row.done) } : null;
  }

  deleteTodo(id: string): boolean {
    return this.db.prepare('DELETE FROM todo_notes WHERE id = ?').run(id).changes !== 0;
  }

  close(): void {
    this.db.close();
  }

  private transaction<T>(work: () => T): T {
    this.db.exec('BEGIN IMMEDIATE');
    try {
      const result = work();
      this.db.exec('COMMIT');
      return result;
    } catch (error) {
      this.db.exec('ROLLBACK');
      throw error;
    }
  }
}
