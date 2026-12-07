const TRAILING_STICKER_RE = /(?:\r?\n|\s)*(\[表情[:：]\s*[^\]\r\n]{1,24}\])\s*$/;
const PARTIAL_SPECIAL_TAIL_RE = /(?:\r?\n|\s)*(\[(?:表(?:情(?:[:：][^\]\r\n]{0,24})?)?|文(?:件(?:[:：][^\]\r\n]{0,400})?)?|图(?:片(?:[:：][^\]\r\n]{0,400})?)?|附(?:件(?:[:：][^\]\r\n]{0,400})?)?|发(?:送(?:文(?:件(?:[:：][^\]\r\n]{0,400})?)?)?)?|file[:：][^\]\r\n]{0,400}|send_file[:：][^\]\r\n]{0,400})?)$/i;
const FILE_TAG_RE = /\[(?:文件|图片|附件|发送文件|file|send_file)[:：]\s*([^\]\r\n]{2,500}?)\s*\]/gi;
const STANDALONE_FILE_LINK_RE = /^[ \t]*\[[^\]\r\n]{1,160}\]\((file:\/\/\/[^\s)\r\n]{3,500})\)[ \t]*$/gim;
const CODE_FENCE_RE = /```/;
const STRUCTURED_MD_RE = /(?:^|\n)\s*(?:#{1,6}\s+|[-*+]\s+|\d+\.\s+|\|[^\n]+\|)/;
const SENTENCE_END_CHARS = new Set(['。', '！', '？', '!', '?', '～', '~', '…']);
const OPEN_QUOTES = new Set(['“', '「', '『', '(', '（', '[']);
const CLOSE_QUOTES = new Set(['”', '」', '』', ')', '）', ']']);

export function isStickerSegment(text: string): boolean {
  return /^\[表情[:：]\s*[^\]\r\n]{1,24}\]$/.test(text.trim());
}

export function looksStructuredOrLong(text: string, maxCasualLength = 360): boolean {
  if (text.length > maxCasualLength) return true;
  if (CODE_FENCE_RE.test(text)) return true;
  if (STRUCTURED_MD_RE.test(text)) return true;
  return false;
}

export function stripTrailingPeriod(text: string): string {
  const trimmed = text.trim();
  if (!trimmed || isStickerSegment(trimmed)) return trimmed;
  return trimmed.replace(/。+$/u, '').trimEnd();
}

/**
 * Splits a streaming buffer into:
 * - safeVisible: text safe to stream into the active bubble right now (hides incomplete `[表情:...` tail)
 * - completedBubble: if a natural casual sentence boundary was reached and ready to finalize as its own bubble
 * - remainder: text belonging to the next bubble after `completedBubble`
 */
export function findLiveSplitPoint(text: string): { head: string; tail: string } | null {
  let quoteDepth = 0;
  let lastGoodEnd = -1;
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (OPEN_QUOTES.has(ch)) {
      quoteDepth++;
      continue;
    }
    if (CLOSE_QUOTES.has(ch) && quoteDepth > 0) {
      quoteDepth--;
      continue;
    }
    if (quoteDepth > 0) continue;

    if (ch === '\n') {
      const candidate = text.slice(0, i).trim();
      if (candidate.length >= 6) {
        lastGoodEnd = i + 1;
        break;
      }
    }
    if (SENTENCE_END_CHARS.has(ch)) {
      let end = i + 1;
      while (end < text.length && (SENTENCE_END_CHARS.has(text[end]) || CLOSE_QUOTES.has(text[end]))) {
        end++;
      }
      const candidate = text.slice(0, end).trim();
      if (candidate.length >= 8 && end < text.length) {
        lastGoodEnd = end;
        break;
      }
    }
  }
  if (lastGoodEnd <= 0) return null;
  const head = text.slice(0, lastGoodEnd).trim();
  const tail = text.slice(lastGoodEnd).trimStart();
  if (!head || !tail) return null;
  return { head, tail };
}

export function extractFileTags(text: string): { cleanText: string; filePaths: string[] } {
  const filePaths: string[] = [];
  // Split around fenced code blocks so documentation examples inside ``` are never treated as file sends
  const parts = text.split(/(```[\s\S]*?```)/g);
  const rebuilt = parts.map((segment, index) => {
    if (index % 2 === 1) return segment;
    return segment
      .replace(FILE_TAG_RE, (_full, rawPath: string) => {
        const cleaned = rawPath.trim().replace(/^["'`]+|["'`]+$/g, '').trim();
        if (cleaned) filePaths.push(cleaned);
        return '';
      })
      .replace(STANDALONE_FILE_LINK_RE, (_full, fileUri: string) => {
        const cleaned = fileUri.trim();
        if (cleaned) filePaths.push(cleaned);
        return '';
      });
  }).join('');
  const cleanText = rebuilt
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
  return { cleanText, filePaths };
}

export function splitStickerTailForStream(text: string): {
  visible: string;
  sticker: string | null;
  filePaths: string[];
} {
  const extracted = extractFileTags(text);
  const working = extracted.cleanText;
  const fullMatch = working.match(TRAILING_STICKER_RE);
  if (fullMatch) {
    return {
      visible: working.slice(0, fullMatch.index),
      sticker: fullMatch[1].trim(),
      filePaths: extracted.filePaths,
    };
  }
  const partialMatch = working.match(PARTIAL_SPECIAL_TAIL_RE);
  if (partialMatch) {
    return {
      visible: working.slice(0, partialMatch.index),
      sticker: null,
      filePaths: extracted.filePaths,
    };
  }
  return { visible: working, sticker: null, filePaths: extracted.filePaths };
}

function splitParagraphIntoSentences(paragraph: string): string[] {
  const result: string[] = [];
  let buf = '';
  let quoteDepth = 0;

  for (let i = 0; i < paragraph.length; i++) {
    const ch = paragraph[i];
    buf += ch;
    if (OPEN_QUOTES.has(ch)) {
      quoteDepth++;
      continue;
    }
    if (CLOSE_QUOTES.has(ch) && quoteDepth > 0) {
      quoteDepth--;
      continue;
    }
    if (quoteDepth > 0) continue;

    if (SENTENCE_END_CHARS.has(ch)) {
      while (i + 1 < paragraph.length && SENTENCE_END_CHARS.has(paragraph[i + 1])) {
        i++;
        buf += paragraph[i];
      }
      while (i + 1 < paragraph.length && CLOSE_QUOTES.has(paragraph[i + 1])) {
        i++;
        buf += paragraph[i];
      }
      const part = buf.trim();
      if (part) result.push(part);
      buf = '';
    }
  }
  const rest = buf.trim();
  if (rest) result.push(rest);
  return result;
}

export function splitCasualSegments(raw: string, maxTextBubbles = 4): string[] {
  const trimmed = raw.trim();
  if (!trimmed) return [];

  let body = trimmed;
  let trailingSticker: string | null = null;
  const stickerMatch = trimmed.match(TRAILING_STICKER_RE);
  if (stickerMatch) {
    trailingSticker = stickerMatch[1].trim();
    body = trimmed.slice(0, stickerMatch.index).trim();
  }

  if (!body) {
    return trailingSticker ? [trailingSticker] : [];
  }

  if (looksStructuredOrLong(body)) {
    return trailingSticker ? [body, trailingSticker] : [body];
  }

  const rawPieces: string[] = [];
  for (const line of body.split(/\r?\n+/)) {
    const cleanLine = line.trim();
    if (!cleanLine) continue;
    rawPieces.push(...splitParagraphIntoSentences(cleanLine));
  }

  const merged: string[] = [];
  for (const piece of rawPieces) {
    const cleaned = stripTrailingPeriod(piece);
    if (!cleaned) continue;
    if (merged.length > 0 && cleaned.length <= 3 && !/[！？!?～~…]/.test(piece)) {
      merged[merged.length - 1] = `${merged[merged.length - 1]} ${cleaned}`;
    } else {
      merged.push(cleaned);
    }
  }

  const finalText: string[] = [];
  for (const item of merged) {
    if (finalText.length < maxTextBubbles) {
      finalText.push(item);
    } else {
      finalText[finalText.length - 1] = `${finalText[finalText.length - 1]}\n${item}`;
    }
  }

  if (trailingSticker) finalText.push(trailingSticker);
  return finalText.length ? finalText : [stripTrailingPeriod(trimmed)];
}
