import { strict as assert } from 'node:assert';
import { describe, it } from 'node:test';
import { getImpexContext } from '../../src/util/impexContext.js';

describe('getImpexContext', () => {
  // ── Header line: type detection ───────────────────────────────────────────

  it('detects type on INSERT_UPDATE header', () => {
    const line = 'INSERT_UPDATE Product;code[unique=true];name';
    const idx = line.indexOf('Product');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Product' });
  });

  it('detects type on INSERT header', () => {
    const line = 'INSERT Category;code;name';
    const idx = line.indexOf('Category');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Category' });
  });

  it('detects type on UPDATE header', () => {
    const line = 'UPDATE Product;code;name';
    const idx = line.indexOf('Product');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Product' });
  });

  it('detects type on REMOVE header', () => {
    const line = 'REMOVE Product;code';
    const idx = line.indexOf('Product');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Product' });
  });

  // ── Header line: attribute detection ──────────────────────────────────────

  it('detects attribute "code" on header line', () => {
    const line = 'INSERT_UPDATE Product;code[unique=true];name';
    const idx = line.indexOf('code');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, {
      kind: 'attribute',
      typeName: 'Product',
      attributeName: 'code',
    });
  });

  it('detects attribute "name" on header line', () => {
    const line = 'INSERT_UPDATE Product;code[unique=true];name';
    const idx = line.indexOf('name');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, {
      kind: 'attribute',
      typeName: 'Product',
      attributeName: 'name',
    });
  });

  it('strips modifiers from attribute name', () => {
    const line = 'INSERT_UPDATE Product;code[unique=true];catalogVersion(catalog(id),version)';
    const idx = line.indexOf('catalogVersion');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, {
      kind: 'attribute',
      typeName: 'Product',
      attributeName: 'catalogVersion',
    });
  });

  // ── Comment lines ─────────────────────────────────────────────────────────

  it('returns null for comment line', () => {
    const line = '# This is a comment';
    const result = getImpexContext(line, 5);
    assert.strictEqual(result, null);
  });

  it('returns null for indented comment line', () => {
    const line = '  # Indented comment';
    const result = getImpexContext(line, 5);
    assert.strictEqual(result, null);
  });

  // ── Data lines with header ────────────────────────────────────────────────

  it('detects attribute context on data line', () => {
    const header = 'INSERT_UPDATE Product;code[unique=true];name';
    const line = ';myProduct;My Product Name';
    // cursor on "myProduct" which is in the code column (segment 1)
    const idx = line.indexOf('myProduct');
    const result = getImpexContext(line, idx, header);
    assert.deepStrictEqual(result, {
      kind: 'attribute',
      typeName: 'Product',
      attributeName: 'code',
    });
  });

  it('detects name column on data line', () => {
    const header = 'INSERT_UPDATE Product;code[unique=true];name';
    const line = ';myProduct;My Product Name';
    const idx = line.indexOf('My Product');
    const result = getImpexContext(line, idx, header);
    assert.deepStrictEqual(result, {
      kind: 'attribute',
      typeName: 'Product',
      attributeName: 'name',
    });
  });

  // ── Data lines without header ─────────────────────────────────────────────

  it('returns null for data line without header', () => {
    const line = ';myProduct;My Product Name';
    const result = getImpexContext(line, 5);
    assert.strictEqual(result, null);
  });

  // ── Edge cases ────────────────────────────────────────────────────────────

  it('returns null for empty line', () => {
    const result = getImpexContext('', 0);
    assert.strictEqual(result, null);
  });

  it('handles case-insensitive keywords', () => {
    const line = 'insert_update Product;code';
    const idx = line.indexOf('Product');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Product' });
  });

  it('handles header with no attributes', () => {
    const line = 'INSERT Product';
    const idx = line.indexOf('Product');
    const result = getImpexContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', typeName: 'Product' });
  });
});
