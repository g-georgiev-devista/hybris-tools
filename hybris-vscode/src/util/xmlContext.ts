export interface XmlContext {
  kind: 'type' | 'bean';
  value: string;
}

const TYPE_ATTRIBUTES = new Set([
  'code', 'extends', 'type', 'source', 'target', 'itemtype',
]);

const BEAN_ATTRIBUTES = new Set([
  'id', 'ref', 'parent', 'alias', 'bean',
]);

// Regex matches attrName="value" pairs; we iterate all matches on the line
const ATTR_PATTERN = /(\w+)\s*=\s*"([^"]*)"/g;

/**
 * Extract the attribute value at the given position in a line of XML.
 * Returns XmlContext if cursor is on a recognized attribute value, null otherwise.
 */
export function getXmlContext(lineText: string, characterIndex: number): XmlContext | null {
  ATTR_PATTERN.lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = ATTR_PATTERN.exec(lineText)) !== null) {
    const attrName = match[1];
    const attrValue = match[2];

    // The value starts after attrName="  →  index of the opening quote + 1
    const valueStart = match.index + match[0].indexOf('"') + 1;
    const valueEnd = valueStart + attrValue.length;

    if (characterIndex >= valueStart && characterIndex <= valueEnd) {
      if (attrValue.length === 0) {
        return null;
      }

      if (TYPE_ATTRIBUTES.has(attrName)) {
        return { kind: 'type', value: attrValue };
      }
      if (BEAN_ATTRIBUTES.has(attrName)) {
        return { kind: 'bean', value: attrValue };
      }

      // Attribute name not recognized
      return null;
    }
  }

  return null;
}
