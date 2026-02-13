import * as vscode from 'vscode';
import { HybrisIndexClient } from '../api/client.js';
import type { SearchResult, FileSearchResult } from '../api/types.js';

interface SearchQuickPickItem extends vscode.QuickPickItem {
  _searchResult?: SearchResult;
  _fileResult?: FileSearchResult;
}

export function registerSearchAnywhere(
  context: vscode.ExtensionContext,
  client: HybrisIndexClient,
): vscode.Disposable {
  const outputChannel = vscode.window.createOutputChannel('Hybris Search');
  context.subscriptions.push(outputChannel);

  const disposable = vscode.commands.registerCommand('hybris.searchAnywhere', async () => {
    const quickPick = vscode.window.createQuickPick<SearchQuickPickItem>();
    quickPick.placeholder = 'Search types, beans, enums, bean definitions, and file content...';
    quickPick.matchOnDescription = false;
    quickPick.matchOnDetail = false;

    // Regex toggle button
    const regexOnIcon: vscode.QuickInputButton = {
      iconPath: new vscode.ThemeIcon('regex'),
      tooltip: 'Regex enabled (click to disable)',
    };
    const regexOffIcon: vscode.QuickInputButton = {
      iconPath: new vscode.ThemeIcon('regex'),
      tooltip: 'Regex disabled (click to enable)',
    };
    let regexEnabled = false;
    quickPick.buttons = [regexOffIcon];

    quickPick.onDidTriggerButton(() => {
      regexEnabled = !regexEnabled;
      quickPick.buttons = [regexEnabled ? regexOnIcon : regexOffIcon];
      // Re-trigger search with current query
      if (quickPick.value.trim().length >= 2) {
        performSearch(quickPick.value.trim());
      }
    });

    // Debounced search
    let debounceTimer: ReturnType<typeof setTimeout> | undefined;
    let ignoreValueChange = false;

    async function performSearch(query: string): Promise<void> {
      quickPick.busy = true;
      try {
        const [searchResponse, findResponse] = await Promise.all([
          client.search(query),
          client.find(query, undefined, undefined, 20, regexEnabled),
        ]);

        const items: SearchQuickPickItem[] = [];

        // Group search results by type
        const grouped = new Map<string, SearchResult[]>();
        for (const result of searchResponse.results) {
          const group = grouped.get(result.type) || [];
          group.push(result);
          grouped.set(result.type, group);
        }

        const groupLabels: Record<string, string> = {
          item_type: 'Types',
          enum_type: 'Enums',
          spring_bean: 'Beans',
          bean_definition: 'Bean Definitions',
        };

        const groupIcons: Record<string, string> = {
          item_type: 'symbol-class',
          enum_type: 'symbol-enum',
          spring_bean: 'symbol-method',
          bean_definition: 'symbol-interface',
        };

        for (const [type, results] of grouped) {
          const label = groupLabels[type] || type;
          items.push({ label, kind: vscode.QuickPickItemKind.Separator });

          for (const r of results) {
            const icon = groupIcons[type] || 'symbol-class';
            items.push({
              label: `$(${icon}) ${r.name}`,
              description: r.extension_name,
              detail: formatDetail(r),
              alwaysShow: true,
              _searchResult: r,
            });
          }
        }

        // File content results
        if (findResponse.results.length > 0) {
          items.push({ label: 'File Content', kind: vscode.QuickPickItemKind.Separator });

          for (const r of findResponse.results) {
            const firstMatch = r.matches[0];
            items.push({
              label: `$(file-code) ${r.relative_path}`,
              description: r.extension_name,
              detail: firstMatch?.line_content
                ? `Line ${firstMatch.line_number}: ${firstMatch.line_content.trim()}`
                : undefined,
              alwaysShow: true,
              _fileResult: r,
            });
          }
        }

        // Clear the QuickPick value before setting items so VS Code's
        // built-in filter doesn't hide results, then restore it.
        ignoreValueChange = true;
        const savedValue = quickPick.value;
        quickPick.value = '';
        quickPick.items = items;
        quickPick.value = savedValue;
        ignoreValueChange = false;
      } catch (err) {
        vscode.window.showErrorMessage(
          `Hybris search failed: ${err instanceof Error ? err.message : String(err)}`,
        );
      } finally {
        quickPick.busy = false;
      }
    }

    quickPick.onDidChangeValue((value) => {
      if (ignoreValueChange) return;
      if (debounceTimer) clearTimeout(debounceTimer);
      const query = value.trim();
      if (query.length < 2) {
        quickPick.items = [];
        return;
      }
      debounceTimer = setTimeout(() => performSearch(query), 300);
    });

    quickPick.onDidAccept(async () => {
      const selected = quickPick.selectedItems[0];
      if (!selected) return;

      quickPick.hide();

      if (selected._fileResult) {
        const result = selected._fileResult;
        try {
          const doc = await vscode.workspace.openTextDocument(
            vscode.Uri.file(result.file_path),
          );
          const editor = await vscode.window.showTextDocument(doc);
          if (result.matches.length > 0) {
            const line = Math.max(0, result.matches[0].line_number - 1);
            const range = new vscode.Range(line, 0, line, 0);
            editor.selection = new vscode.Selection(range.start, range.start);
            editor.revealRange(range, vscode.TextEditorRevealType.InCenter);
          }
        } catch (err) {
          vscode.window.showErrorMessage(
            `Failed to open file: ${err instanceof Error ? err.message : String(err)}`,
          );
        }
      } else if (selected._searchResult) {
        const r = selected._searchResult;
        outputChannel.clear();
        outputChannel.appendLine(`=== ${r.name} ===`);
        outputChannel.appendLine(`Type: ${r.type}`);
        outputChannel.appendLine(`Extension: ${r.extension_name}`);
        if (r.description) outputChannel.appendLine(`Description: ${r.description}`);
        if (r.details) {
          outputChannel.appendLine('');
          for (const [key, value] of Object.entries(r.details)) {
            outputChannel.appendLine(`${key}: ${JSON.stringify(value)}`);
          }
        }
        outputChannel.show(true);
      }
    });

    quickPick.onDidHide(() => {
      if (debounceTimer) clearTimeout(debounceTimer);
      quickPick.dispose();
    });

    quickPick.show();
  });

  return disposable;
}

function formatDetail(r: SearchResult): string {
  switch (r.type) {
    case 'item_type': {
      const parts: string[] = [];
      if (r.details.extends_type) parts.push(`extends ${r.details.extends_type}`);
      if (r.details.deployment_table) parts.push(`table: ${r.details.deployment_table}`);
      if (r.details.abstract) parts.push('abstract');
      return parts.join(' | ') || 'Item Type';
    }
    case 'enum_type': {
      const valueCount = Array.isArray(r.details.values) ? r.details.values.length : 0;
      return `Enum${r.details.dynamic ? ' (dynamic)' : ''} - ${valueCount} values`;
    }
    case 'spring_bean': {
      const parts: string[] = [];
      if (r.details.class_name) parts.push(String(r.details.class_name));
      if (r.details.scope) parts.push(`scope: ${r.details.scope}`);
      return parts.join(' | ') || 'Spring Bean';
    }
    case 'bean_definition': {
      const parts: string[] = [];
      if (r.details.type) parts.push(String(r.details.type));
      if (r.details.extends_type) parts.push(`extends ${r.details.extends_type}`);
      return parts.join(' | ') || 'Bean Definition';
    }
    default:
      return r.type;
  }
}
