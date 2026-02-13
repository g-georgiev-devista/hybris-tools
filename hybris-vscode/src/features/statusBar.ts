import * as vscode from 'vscode';
import { HybrisIndexClient } from '../api/client.js';
import type { ServiceManager } from '../service/serviceManager.js';

export function registerStatusBar(
  _context: vscode.ExtensionContext,
  client: HybrisIndexClient,
  serviceManager: ServiceManager,
): vscode.Disposable {
  const statusBarItem = vscode.window.createStatusBarItem(
    vscode.StatusBarAlignment.Right,
    100,
  );
  statusBarItem.command = 'hybris.statusBarAction';

  const command = vscode.commands.registerCommand('hybris.statusBarAction', async () => {
    const items: Array<vscode.QuickPickItem & { action: string }> = [];
    const serviceState = serviceManager.getState();

    if (serviceState === 'stopped' || serviceState === 'error') {
      items.push({ label: '$(play) Start Service', action: 'start' });
    }
    if (serviceState === 'running' && serviceManager.isManaged()) {
      items.push({ label: '$(debug-stop) Stop Service', action: 'stop' });
    }
    items.push(
      { label: '$(refresh) Reconnect', action: 'reconnect' },
      { label: '$(search) Search Anywhere', action: 'searchAnywhere' },
      { label: '$(file-text) Search Files', action: 'fileSearch' },
      { label: '$(output) Show Service Logs', action: 'showLogs' },
    );

    const choice = await vscode.window.showQuickPick(items, {
      placeHolder: 'Hybris Index Actions',
    });

    if (!choice) return;

    switch (choice.action) {
      case 'start':
        await serviceManager.start();
        pollStatus();
        break;
      case 'stop':
        await serviceManager.stop();
        pollStatus();
        break;
      case 'reconnect':
        pollStatus();
        break;
      case 'searchAnywhere':
        vscode.commands.executeCommand('hybris.searchAnywhere');
        break;
      case 'fileSearch':
        vscode.commands.executeCommand('hybris.fileSearch');
        break;
      case 'showLogs':
        serviceManager.showLogs();
        break;
    }
  });

  let intervalId: ReturnType<typeof setInterval>;

  async function pollStatus(): Promise<void> {
    const serviceState = serviceManager.getState();

    if (serviceState === 'starting') {
      statusBarItem.text = '$(sync~spin) Hybris: starting...';
      statusBarItem.backgroundColor = undefined;
      statusBarItem.tooltip = 'Hybris index service is starting...';
      return;
    }

    statusBarItem.text = '$(sync~spin) Hybris: connecting...';
    statusBarItem.backgroundColor = undefined;
    statusBarItem.tooltip = 'Connecting to Hybris index service...';

    try {
      const status = await client.getStatus();
      statusBarItem.text = `$(check) Hybris: ${status.item_types} types, ${status.spring_beans} beans`;
      statusBarItem.backgroundColor = undefined;
      statusBarItem.tooltip = `Connected \u00b7 ${status.extensions} extensions \u00b7 ${status.source_files} files \u00b7 Last build: ${status.last_build_time || 'unknown'}`;
    } catch {
      if (serviceState === 'error') {
        statusBarItem.text = '$(error) Hybris: service error';
        statusBarItem.backgroundColor = new vscode.ThemeColor('statusBarItem.errorBackground');
        statusBarItem.tooltip = 'Hybris index service failed to start. Click for options.';
      } else {
        statusBarItem.text = '$(warning) Hybris: disconnected';
        statusBarItem.backgroundColor = new vscode.ThemeColor('statusBarItem.warningBackground');
        statusBarItem.tooltip = 'Hybris index service not available. Click for options.';
      }
    }
  }

  const unsubscribeConnection = client.onConnectionChanged(() => pollStatus());
  const unsubscribeService = serviceManager.onStateChanged(() => pollStatus());

  pollStatus();
  intervalId = setInterval(pollStatus, 30_000);
  statusBarItem.show();

  return {
    dispose: () => {
      clearInterval(intervalId);
      unsubscribeConnection();
      unsubscribeService();
      statusBarItem.dispose();
      command.dispose();
    },
  };
}
