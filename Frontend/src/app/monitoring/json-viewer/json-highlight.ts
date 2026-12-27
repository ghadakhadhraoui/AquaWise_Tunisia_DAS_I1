export type JsonTokenKind = 'key' | 'string' | 'number' | 'literal' | 'punct' | 'plain';

export interface JsonToken {
  readonly text: string;
  readonly kind: JsonTokenKind;
}

/** Strings (optionally followed by ':' → object key), literals, numbers and punctuation. */
const TOKEN =
  /("(?:\\.|[^"\\])*")(\s*:)?|\b(?:true|false|null)\b|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?|[{}[\],]/g;

/**
 * Splits pretty-printed JSON into coloured tokens. The template renders them as text nodes,
 * so no HTML is ever built from backend data (no innerHTML, no XSS risk).
 */
export function tokenizeJson(json: string): JsonToken[] {
  const tokens: JsonToken[] = [];
  let cursor = 0;
  for (const match of json.matchAll(TOKEN)) {
    const index = match.index ?? 0;
    if (index > cursor) tokens.push({ text: json.slice(cursor, index), kind: 'plain' });
    const [whole, quoted, colon] = match;
    if (quoted !== undefined) {
      tokens.push({ text: quoted, kind: colon ? 'key' : 'string' });
      if (colon) tokens.push({ text: colon, kind: 'punct' });
    } else if (/^[{}[\],]$/.test(whole)) {
      tokens.push({ text: whole, kind: 'punct' });
    } else if (/^(true|false|null)$/.test(whole)) {
      tokens.push({ text: whole, kind: 'literal' });
    } else {
      tokens.push({ text: whole, kind: 'number' });
    }
    cursor = index + whole.length;
  }
  if (cursor < json.length) tokens.push({ text: json.slice(cursor), kind: 'plain' });
  return tokens;
}

/** Pretty-prints a raw body if it is JSON; otherwise returns it unchanged. */
export function prettyJson(rawBody: string): { text: string; isJson: boolean } {
  try {
    return { text: JSON.stringify(JSON.parse(rawBody), null, 2), isJson: true };
  } catch {
    return { text: rawBody, isJson: false };
  }
}
