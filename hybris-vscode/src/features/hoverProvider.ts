import * as vscode from 'vscode';
import type { HybrisIndexClient } from '../api/client.js';
import { getXmlContext } from '../util/xmlContext.js';
import { getImpexContext } from '../util/impexContext.js';

const DOCUMENT_SELECTOR: vscode.DocumentSelector = [
  { language: 'xml' },
  { language: 'impex' },
];

class HybrisHoverProvider implements vscode.HoverProvider {
  constructor(private readonly client: HybrisIndexClient) {}

  async provideHover(
    document: vscode.TextDocument,
    position: vscode.Position,
    _token: vscode.CancellationToken
  ): Promise<vscode.Hover | null> {
    const lineText = document.lineAt(position.line).text;
    const langId = document.languageId;

    let kind: 'type' | 'bean' | 'attribute' | undefined;
    let value: string | undefined;
    let typeName: string | undefined;

    if (langId === 'xml') {
      const ctx = getXmlContext(lineText, position.character);
      if (ctx) {
        kind = ctx.kind;
        value = ctx.value;
      }
    } else if (langId === 'impex') {
      const headerLine = findImpexHeader(document, position.line);
      const ctx = getImpexContext(lineText, position.character, headerLine);
      if (ctx) {
        kind = ctx.kind;
        if (ctx.kind === 'type') {
          value = ctx.typeName;
        } else {
          kind = 'attribute';
          typeName = ctx.typeName;
          value = ctx.attributeName;
        }
      }
    }

    if (!kind || !value) {
      return null;
    }

    try {
      if (kind === 'type' || (kind === 'attribute' && typeName)) {
        const typeCode = kind === 'type' ? value : typeName!;
        return await this.buildTypeHover(typeCode);
      } else if (kind === 'bean') {
        return await this.buildBeanHover(value);
      }
    } catch {
      // API call failed
    }

    return null;
  }

  private async buildTypeHover(code: string): Promise<vscode.Hover | null> {
    const [itemType, attrsResponse] = await Promise.all([
      this.client.getType(code),
      this.client.getTypeAttributes(code),
    ]);

    if (!itemType) {
      return null;
    }

    const md = new vscode.MarkdownString();
    md.appendMarkdown(`**ItemType: ${itemType.code}**\n\n`);

    if (itemType.extends_type) {
      md.appendMarkdown(`Extends: \`${itemType.extends_type}\`\n\n`);
    }

    md.appendMarkdown(`Extension: \`${itemType.extension_name}\`\n\n`);

    if (itemType.deployment_table) {
      md.appendMarkdown(`Table: \`${itemType.deployment_table}\`\n\n`);
    }

    if (itemType.description) {
      md.appendMarkdown(`${itemType.description}\n\n`);
    }

    if (attrsResponse?.attributes?.length) {
      const attrNames = attrsResponse.attributes.map(a => a.qualifier).join(', ');
      md.appendMarkdown(`**Attributes:** ${attrNames}\n`);
    }

    return new vscode.Hover(md);
  }

  private async buildBeanHover(id: string): Promise<vscode.Hover | null> {
    const bean = await this.client.getBean(id);
    if (!bean) {
      return null;
    }

    const md = new vscode.MarkdownString();
    md.appendMarkdown(`**Bean: ${bean.id}**\n\n`);

    if (bean.class_name) {
      md.appendMarkdown(`Class: \`${bean.class_name}\`\n\n`);
    }

    md.appendMarkdown(`Extension: \`${bean.extension_name}\`\n\n`);

    if (bean.scope) {
      md.appendMarkdown(`Scope: \`${bean.scope}\`\n\n`);
    }

    if (bean.parent_bean) {
      md.appendMarkdown(`Parent: \`${bean.parent_bean}\`\n\n`);
    }

    if (bean.properties?.length) {
      const propNames = bean.properties.map(p => p.property_name).join(', ');
      md.appendMarkdown(`**Properties:** ${propNames}\n`);
    }

    return new vscode.Hover(md);
  }
}

function findImpexHeader(document: vscode.TextDocument, currentLine: number): string | undefined {
  const headerPattern = /^\s*(INSERT_UPDATE|INSERT|UPDATE|REMOVE)\s+/i;
  for (let i = currentLine; i >= 0; i--) {
    const text = document.lineAt(i).text;
    if (headerPattern.test(text)) {
      return text;
    }
  }
  return undefined;
}

export function registerHoverProvider(
  context: vscode.ExtensionContext,
  client: HybrisIndexClient
): vscode.Disposable {
  const provider = vscode.languages.registerHoverProvider(
    DOCUMENT_SELECTOR,
    new HybrisHoverProvider(client)
  );
  context.subscriptions.push(provider);
  return provider;
}
