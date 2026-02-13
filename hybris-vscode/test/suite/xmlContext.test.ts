import { strict as assert } from 'node:assert';
import { describe, it } from 'node:test';
import { getXmlContext } from '../../src/util/xmlContext.js';

describe('getXmlContext', () => {
  // ── Type detection ────────────────────────────────────────────────────────

  it('detects type for code="Product"', () => {
    const line = '<itemtype code="Product" extends="GenericItem">';
    const idx = line.indexOf('Product');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  it('detects type for extends="GenericItem"', () => {
    const line = '<itemtype code="Product" extends="GenericItem">';
    const idx = line.indexOf('GenericItem');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'GenericItem' });
  });

  it('detects type for type="Product"', () => {
    const line = '<attribute qualifier="product" type="Product" />';
    const idx = line.indexOf('Product');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  it('detects type for source="Order"', () => {
    const line = '<relation code="Order2Product" source="Order" target="Product">';
    const idx = line.indexOf('Order"');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Order' });
  });

  it('detects type for target="Product"', () => {
    const line = '<relation code="Order2Product" source="Order" target="Product">';
    const idx = line.indexOf('target="Product"') + 'target="'.length;
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  it('detects type for itemtype="Product"', () => {
    const line = '<value code="active" itemtype="Product"/>';
    const idx = line.indexOf('Product');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  // ── Bean detection ────────────────────────────────────────────────────────

  it('detects bean for id="cartService"', () => {
    const line = '<bean id="cartService" class="com.example.CartService">';
    const idx = line.indexOf('cartService');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'bean', value: 'cartService' });
  });

  it('detects bean for ref="cartService"', () => {
    const line = '<property name="cart" ref="cartService" />';
    const idx = line.indexOf('cartService');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'bean', value: 'cartService' });
  });

  it('detects bean for parent="abstractService"', () => {
    const line = '<bean id="myService" parent="abstractService">';
    const idx = line.indexOf('abstractService');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'bean', value: 'abstractService' });
  });

  it('detects bean for alias="cartService"', () => {
    const line = '<alias alias="cartService" name="defaultCartService"/>';
    const idx = line.indexOf('cartService');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'bean', value: 'cartService' });
  });

  it('detects bean for bean="cartService"', () => {
    const line = '<constructor-arg bean="cartService"/>';
    const idx = line.indexOf('cartService');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'bean', value: 'cartService' });
  });

  // ── Null cases ────────────────────────────────────────────────────────────

  it('returns null when cursor is outside quotes', () => {
    const line = '<itemtype code="Product" extends="GenericItem">';
    const result = getXmlContext(line, 0);
    assert.strictEqual(result, null);
  });

  it('returns null for unknown attribute name', () => {
    const line = '<tag myattr="someValue" />';
    const idx = line.indexOf('someValue');
    const result = getXmlContext(line, idx);
    assert.strictEqual(result, null);
  });

  it('returns null for empty attribute value', () => {
    const line = '<itemtype code="" extends="GenericItem">';
    const idx = line.indexOf('""') + 1; // cursor between empty quotes
    const result = getXmlContext(line, idx);
    assert.strictEqual(result, null);
  });

  it('returns null for plain text without attributes', () => {
    const line = '  Some plain text line';
    const result = getXmlContext(line, 5);
    assert.strictEqual(result, null);
  });

  // ── Edge cases ────────────────────────────────────────────────────────────

  it('detects value when cursor is at start of value', () => {
    const line = '<itemtype code="Product">';
    const idx = line.indexOf('Product');
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  it('detects value when cursor is at end of value', () => {
    const line = '<itemtype code="Product">';
    const idx = line.indexOf('Product') + 'Product'.length;
    const result = getXmlContext(line, idx);
    assert.deepStrictEqual(result, { kind: 'type', value: 'Product' });
  });

  it('handles multiple attributes on the same line', () => {
    const line = '<bean id="myBean" parent="parentBean" class="com.example.Foo">';
    // cursor on "myBean"
    const idx1 = line.indexOf('myBean');
    assert.deepStrictEqual(getXmlContext(line, idx1), { kind: 'bean', value: 'myBean' });

    // cursor on "parentBean"
    const idx2 = line.indexOf('parentBean');
    assert.deepStrictEqual(getXmlContext(line, idx2), { kind: 'bean', value: 'parentBean' });

    // cursor on class value (unknown attr for bean/type detection)
    const idx3 = line.indexOf('com.example.Foo');
    assert.strictEqual(getXmlContext(line, idx3), null);
  });
});
