import * as vscode from 'vscode';
import type { HybrisIndexClient } from '../api/client.js';
import { getXmlContext } from '../util/xmlContext.js';
import { getImpexContext } from '../util/impexContext.js';

const DOCUMENT_SELECTOR: vscode.DocumentSelector = [
  { language: 'xml' },
  { language: 'impex' },
];

class HybrisDefinitionProvider implements vscode.DefinitionProvider {
  constructor(private readonly client: HybrisIndexClient) {}

  async provideDefinition(
    document: vscode.TextDocument,
    position: vscode.Position,
    _token: vscode.CancellationToken
  ): Promise<vscode.Location | null> {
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
      if (kind === 'type') {
        return await this.resolveTypeLocation(value);
      } else if (kind === 'bean') {
        return await this.resolveBeanLocation(value);
      } else if (kind === 'attribute' && typeName) {
        return await this.resolveTypeLocation(typeName);
      }
    } catch {
      // API call failed (type/bean not found)
    }

    return null;
  }

  private async resolveTypeLocation(code: string): Promise<vscode.Location | null> {
    const itemType = await this.client.getType(code);
    if (!itemType) {
      return null;
    }

    // Try to find the items.xml source file via extension info
    try {
      const ext = await this.client.getExtension(itemType.extension_name);
      if (ext?.directory) {
        const itemsXmlPath = `${ext.directory}/resources/${ext.name}-items.xml`;
        const uri = vscode.Uri.file(itemsXmlPath);
        return new vscode.Location(uri, new vscode.Position(0, 0));
      }
    } catch {
      // Extension lookup failed
    }

    return null;
  }

  private async resolveBeanLocation(id: string): Promise<vscode.Location | null> {
    const bean = await this.client.getBean(id);
    if (!bean?.source_file) {
      return null;
    }

    const uri = vscode.Uri.file(bean.source_file);
    return new vscode.Location(uri, new vscode.Position(0, 0));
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

export function registerDefinitionProvider(
  context: vscode.ExtensionContext,
  client: HybrisIndexClient
): vscode.Disposable {
  const provider = vscode.languages.registerDefinitionProvider(
    DOCUMENT_SELECTOR,
    new HybrisDefinitionProvider(client)
  );
  context.subscriptions.push(provider);
  return provider;
}
