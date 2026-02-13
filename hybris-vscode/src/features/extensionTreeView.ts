import * as vscode from 'vscode';
import { HybrisIndexClient } from '../api/client.js';
import type { Extension } from '../api/types.js';

type TreeItemType = 'extension' | 'group' | 'dependency';

class ExtensionTreeItem extends vscode.TreeItem {
  constructor(
    public readonly label: string,
    public readonly itemType: TreeItemType,
    public readonly extensionName?: string,
    collapsibleState?: vscode.TreeItemCollapsibleState,
  ) {
    super(label, collapsibleState);

    switch (itemType) {
      case 'extension':
        this.iconPath = new vscode.ThemeIcon('package');
        this.contextValue = 'extension';
        break;
      case 'group':
        this.iconPath = new vscode.ThemeIcon('folder');
        this.contextValue = 'group';
        break;
      case 'dependency':
        this.iconPath = new vscode.ThemeIcon('extensions');
        this.contextValue = 'dependency';
        break;
    }
  }
}

class ExtensionTreeProvider implements vscode.TreeDataProvider<ExtensionTreeItem> {
  private _onDidChangeTreeData = new vscode.EventEmitter<ExtensionTreeItem | undefined | void>();
  readonly onDidChangeTreeData = this._onDidChangeTreeData.event;

  private cachedExtensions: Extension[] | undefined;

  constructor(private readonly client: HybrisIndexClient) {}

  refresh(): void {
    this.cachedExtensions = undefined;
    this._onDidChangeTreeData.fire();
  }

  getTreeItem(element: ExtensionTreeItem): vscode.TreeItem {
    return element;
  }

  async getChildren(element?: ExtensionTreeItem): Promise<ExtensionTreeItem[]> {
    if (!element) {
      return this.getRootExtensions();
    }

    if (element.itemType === 'extension' && element.extensionName) {
      return [
        new ExtensionTreeItem(
          'Dependencies',
          'group',
          element.extensionName,
          vscode.TreeItemCollapsibleState.Collapsed,
        ),
        new ExtensionTreeItem(
          'Dependents',
          'group',
          element.extensionName,
          vscode.TreeItemCollapsibleState.Collapsed,
        ),
      ];
    }

    if (element.itemType === 'group' && element.extensionName) {
      return this.getGroupChildren(element.label as string, element.extensionName);
    }

    return [];
  }

  private async getRootExtensions(): Promise<ExtensionTreeItem[]> {
    try {
      if (!this.cachedExtensions) {
        const response = await this.client.getExtensions();
        this.cachedExtensions = response.items;
      }

      const sorted = [...this.cachedExtensions].sort((a, b) =>
        a.name.localeCompare(b.name),
      );

      return sorted.map(
        (ext) =>
          new ExtensionTreeItem(
            ext.name,
            'extension',
            ext.name,
            vscode.TreeItemCollapsibleState.Collapsed,
          ),
      );
    } catch {
      return [
        new ExtensionTreeItem(
          'Not connected',
          'group',
          undefined,
          vscode.TreeItemCollapsibleState.None,
        ),
      ];
    }
  }

  private async getGroupChildren(
    groupLabel: string,
    extensionName: string,
  ): Promise<ExtensionTreeItem[]> {
    try {
      if (groupLabel === 'Dependencies') {
        const response = await this.client.getExtensionDependencies(extensionName);
        return response.dependencies.map(
          (dep) =>
            new ExtensionTreeItem(
              dep.name,
              'dependency',
              dep.name,
              vscode.TreeItemCollapsibleState.None,
            ),
        );
      }

      if (groupLabel === 'Dependents') {
        const response = await this.client.getExtensionDependents(extensionName);
        return response.dependents.map(
          (dep) =>
            new ExtensionTreeItem(
              dep.name,
              'dependency',
              dep.name,
              vscode.TreeItemCollapsibleState.None,
            ),
        );
      }
    } catch {
      return [
        new ExtensionTreeItem(
          'Failed to load',
          'group',
          undefined,
          vscode.TreeItemCollapsibleState.None,
        ),
      ];
    }

    return [];
  }

  dispose(): void {
    this._onDidChangeTreeData.dispose();
  }
}

export function registerExtensionTreeView(
  context: vscode.ExtensionContext,
  client: HybrisIndexClient,
): vscode.Disposable {
  const provider = new ExtensionTreeProvider(client);

  const treeView = vscode.window.createTreeView('hybris-extensions', {
    treeDataProvider: provider,
  });

  const refreshCommand = vscode.commands.registerCommand('hybris.refreshExtensions', () =>
    provider.refresh(),
  );

  return {
    dispose: () => {
      treeView.dispose();
      refreshCommand.dispose();
      provider.dispose();
    },
  };
}
