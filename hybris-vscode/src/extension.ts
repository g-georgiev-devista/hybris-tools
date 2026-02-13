import * as vscode from 'vscode';
import { HybrisIndexClient } from './api/client.js';
import { ServiceManager } from './service/serviceManager.js';
import { registerSearchAnywhere } from './features/searchAnywhere.js';
import { registerFileSearch } from './features/fileSearch.js';
import { registerDefinitionProvider } from './features/definitionProvider.js';
import { registerHoverProvider } from './features/hoverProvider.js';
import { registerExtensionTreeView } from './features/extensionTreeView.js';
import { registerStatusBar } from './features/statusBar.js';

let client: HybrisIndexClient;
let serviceManager: ServiceManager;

export async function activate(context: vscode.ExtensionContext): Promise<void> {
  serviceManager = new ServiceManager(context.extensionPath);

  const port = serviceManager.getPort();
  client = new HybrisIndexClient(`http://localhost:${port}`);

  context.subscriptions.push(
    serviceManager,
    registerSearchAnywhere(context, client),
    registerFileSearch(context, client),
    registerDefinitionProvider(context, client),
    registerHoverProvider(context, client),
    registerExtensionTreeView(context, client),
    registerStatusBar(context, client, serviceManager),
    { dispose: () => client.dispose() },
  );

  // Start the service in the background — features are already registered
  // and will work as soon as the server becomes reachable.
  serviceManager.ensureRunning();
}

export function deactivate(): void {
  client?.dispose();
}
