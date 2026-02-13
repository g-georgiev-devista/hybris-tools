export interface ImpexContext {
  kind: 'type' | 'attribute';
  typeName: string;
  attributeName?: string;
}

const HEADER_KEYWORD = /^(INSERT_UPDATE|INSERT|UPDATE|REMOVE)\s+/i;

/**
 * Detect type/attribute context at cursor position in an ImpEx line.
 *
 * @param lineText       The current line text
 * @param characterIndex The cursor column (0-based)
 * @param headerLine     For data lines, the corresponding header line (optional)
 */
export function getImpexContext(
  lineText: string,
  characterIndex: number,
  headerLine?: string
): ImpexContext | null {
  const trimmed = lineText.trimStart();

  // Skip comment lines
  if (trimmed.startsWith('#')) {
    return null;
  }

  // Check if this is a header line
  const headerMatch = trimmed.match(HEADER_KEYWORD);
  if (headerMatch) {
    return parseHeaderContext(trimmed, characterIndex - (lineText.length - trimmed.length), headerMatch);
  }

  // Data line: starts with ; or whitespace followed by ;
  // We need the headerLine to determine context
  if (headerLine) {
    return parseDataLineContext(lineText, characterIndex, headerLine);
  }

  return null;
}

function parseHeaderContext(
  line: string,
  charIndex: number,
  headerMatch: RegExpMatchArray
): ImpexContext | null {
  const keywordLength = headerMatch[0].length;

  // Split the rest by semicolons to get [typeName, attr1, attr2, ...]
  const rest = line.substring(keywordLength);
  const segments = rest.split(';');
  const typeCode = segments[0].trim();

  if (!typeCode) {
    return null;
  }

  // Check if cursor is on the type code
  // Type code region: from keywordLength to keywordLength + segments[0].length
  const typeStart = keywordLength;
  const typeEnd = keywordLength + segments[0].length;

  if (charIndex >= typeStart && charIndex <= typeEnd) {
    return { kind: 'type', typeName: typeCode };
  }

  // Check if cursor is on an attribute
  let offset = keywordLength + segments[0].length;
  for (let i = 1; i < segments.length; i++) {
    offset += 1; // skip the semicolon
    const segStart = offset;
    const segEnd = offset + segments[i].length;

    if (charIndex >= segStart && charIndex <= segEnd) {
      // Extract attribute name without modifiers like [unique=true]
      const raw = segments[i].trim();
      const attrName = raw.replace(/\[.*$/, '').replace(/\(.*$/, '').trim();
      if (!attrName) {
        return null;
      }
      return { kind: 'attribute', typeName: typeCode, attributeName: attrName };
    }

    offset += segments[i].length;
  }

  return null;
}

function parseDataLineContext(
  lineText: string,
  characterIndex: number,
  headerLine: string
): ImpexContext | null {
  const headerMatch = headerLine.trimStart().match(HEADER_KEYWORD);
  if (!headerMatch) {
    return null;
  }

  const keywordLength = headerMatch[0].length;
  const headerRest = headerLine.trimStart().substring(keywordLength);
  const headerSegments = headerRest.split(';');
  const typeCode = headerSegments[0].trim();

  if (!typeCode) {
    return null;
  }

  // Data lines: split by semicolons
  const dataSegments = lineText.split(';');

  // Find which segment the cursor falls in
  let offset = 0;
  for (let i = 0; i < dataSegments.length; i++) {
    const segStart = offset;
    const segEnd = offset + dataSegments[i].length;

    if (characterIndex >= segStart && characterIndex <= segEnd) {
      // Segment 0 is empty/prefix for data lines, maps to type column
      if (i === 0) {
        return { kind: 'type', typeName: typeCode };
      }
      // i maps to headerSegments[i] which is an attribute
      if (i < headerSegments.length) {
        const raw = headerSegments[i].trim();
        const attrName = raw.replace(/\[.*$/, '').replace(/\(.*$/, '').trim();
        if (attrName) {
          return { kind: 'attribute', typeName: typeCode, attributeName: attrName };
        }
      }
      return null;
    }

    offset += dataSegments[i].length + 1; // +1 for the semicolon
  }

  return null;
}
