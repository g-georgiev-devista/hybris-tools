import * as vscode from 'vscode';
import { HybrisIndexClient } from '../api/client.js';
import type { FileInfo } from '../api/types.js';

interface FileQuickPickItem extends vscode.QuickPickItem {
  _fileInfo?: FileInfo;
}

export function registerFileSearch(
  context: vscode.ExtensionContext,
  client: HybrisIndexClient,
): vscode.Disposable {
  const disposable = vscode.commands.registerCommand('hybris.fileSearch', async () => {
    const quickPick = vscode.window.createQuickPick<FileQuickPickItem>();
    quickPick.placeholder = 'Search Hybris files by name...';
    quickPick.matchOnDescription = true;
    quickPick.matchOnDetail = true;

    let debounceTimer: ReturnType<typeof setTimeout> | undefined;

    quickPick.onDidChangeValue((value) => {
      if (debounceTimer) clearTimeout(debounceTimer);
      const query = value.trim();
      if (query.length < 2) {
        quickPick.items = [];
        return;
      }
      debounceTimer = setTimeout(() => performSearch(query), 300);
    });

    async function performSearch(query: string): Promise<void> {
      quickPick.busy = true;
      try {
        const response = await client.searchFiles(query);
        quickPick.items = response.results.map((file): FileQuickPickItem => {
          const filename = file.relative_path.split('/').pop() || file.relative_path;
          return {
            label: `$(file) ${filename}`,
            description: file.relative_path,
            detail: `${file.extension_name} \u00b7 ${file.file_type} \u00b7 ${file.line_count} lines`,
            _fileInfo: file,
          };
        });
      } catch (err) {
        vscode.window.showErrorMessage(
          `Hybris file search failed: ${err instanceof Error ? err.message : String(err)}`,
        );
      } finally {
        quickPick.busy = false;
      }
    }

    quickPick.onDidAccept(async () => {
      const selected = quickPick.selectedItems[0];
      if (!selected?._fileInfo) return;

      quickPick.hide();

      try {
        const doc = await vscode.workspace.openTextDocument(
          vscode.Uri.file(selected._fileInfo.file_path),
        );
        await vscode.window.showTextDocument(doc);
      } catch (err) {
        vscode.window.showErrorMessage(
          `Failed to open file: ${err instanceof Error ? err.message : String(err)}`,
        );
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
