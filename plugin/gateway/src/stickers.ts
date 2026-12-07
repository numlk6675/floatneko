import { lstatSync, readdirSync } from 'node:fs';
import path from 'node:path';

export interface Sticker {
  id: string;
  index: number;
  name: string;
  group: 'classic' | 'extra';
  filename: string;
  url: string;
}

export class StickerCatalog {
  private readonly byFilename = new Map<string, Sticker>();
  private directory = '';

  constructor(directory: string) {
    this.reload(directory);
  }

  reload(directory: string): void {
    const resolved = directory ? path.resolve(directory) : '';
    if (resolved === this.directory && this.byFilename.size > 0) return;
    this.byFilename.clear();
    this.directory = resolved;
    if (!this.directory) return;
    try {
      for (const entry of readdirSync(this.directory, { withFileTypes: true })) {
        const match = /^(\d{2})-(.+)\.(?:png|jpg|jpeg|webp|gif)$/iu.exec(entry.name);
        if (!entry.isFile() || !match || !this.isSafeFilename(entry.name)) continue;
        const index = Number(match[1]);
        if (index < 1 || index > 99) continue;
        this.byFilename.set(entry.name, {
          id: match[1],
          index,
          name: match[2],
          group: index <= 24 ? 'classic' : 'extra',
          filename: entry.name,
          url: '/api/stickers/' + encodeURIComponent(entry.name),
        });
      }
    } catch (error) {
      if ((error as NodeJS.ErrnoException).code !== 'ENOENT') throw error;
    }
  }

  list(): Sticker[] {
    return Array.from(this.byFilename.values(), (sticker) => ({ ...sticker }))
      .sort((a, b) => a.index - b.index || a.filename.localeCompare(b.filename));
  }

  resolve(filename: string): string | null {
    if (!this.directory || !this.isSafeFilename(filename) || !this.byFilename.has(filename)) return null;
    const absolute = path.join(this.directory, filename);
    return lstatSync(absolute, { throwIfNoEntry: false })?.isFile() ? absolute : null;
  }

  private isSafeFilename(filename: string): boolean {
    return !filename.includes('..') && !/[/\\:\0]/u.test(filename);
  }
}
