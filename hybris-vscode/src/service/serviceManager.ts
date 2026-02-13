import * as vscode from 'vscode';
import * as cp from 'node:child_process';
import * as http from 'node:http';
import * as path from 'node:path';
import * as fs from 'node:fs';

export type ServiceState = 'stopped' | 'starting' | 'running' | 'error';

type ServiceStateListener = (state: ServiceState) => void;

export class ServiceManager implements vscode.Disposable {
  private process: cp.ChildProcess | null = null;
  private outputChannel: vscode.OutputChannel;
  private state: ServiceState = 'stopped';
  private stateListeners: ServiceStateListener[] = [];
  private port: number;
  private managedByUs = false;

  constructor(private readonly extensionPath: string) {
    this.outputChannel = vscode.window.createOutputChannel('Hybris Index Service');
    this.port = this.getConfigPort();
  }

  // ── Configuration ──────────────────────────────────────────────────

  private getConfig(): vscode.WorkspaceConfiguration {
    return vscode.workspace.getConfiguration('hybris.indexService');
  }

  private getConfigPort(): number {
    return this.getConfig().get<number>('port', 8088);
  }

  private getConfigJavaPath(): string {
    const configured = this.getConfig().get<string>('javaPath', 'java');
    if (configured !== 'java') return configured;

    // VS Code's extension host often doesn't inherit shell PATH,
    // so "java" may not resolve. Try JAVA_HOME first.
    const javaHome = process.env['JAVA_HOME'];
    if (javaHome) {
      const candidate = path.join(javaHome, 'bin', 'java');
      if (fs.existsSync(candidate)) return candidate;
    }

    return 'java';
  }

  private getConfigProjectPath(): string | undefined {
    return this.getConfig().get<string>('projectPath') || undefined;
  }

  private getConfigAutoStart(): boolean {
    return this.getConfig().get<boolean>('autoStart', true);
  }

  getPort(): number {
    return this.port;
  }

  // ── State management ───────────────────────────────────────────────

  getState(): ServiceState {
    return this.state;
  }

  onStateChanged(listener: ServiceStateListener): () => void {
    this.stateListeners.push(listener);
    return () => {
      const idx = this.stateListeners.indexOf(listener);
      if (idx >= 0) this.stateListeners.splice(idx, 1);
    };
  }

  private setState(state: ServiceState): void {
    if (state !== this.state) {
      this.state = state;
      for (const listener of this.stateListeners) {
        listener(state);
      }
    }
  }

  // ── Lifecycle ──────────────────────────────────────────────────────

  async ensureRunning(): Promise<boolean> {
    this.port = this.getConfigPort();

    if (await this.isServiceReachable()) {
      this.setState('running');
      this.outputChannel.appendLine(
        `[ServiceManager] Connected to existing service on port ${this.port}`
      );
      return true;
    }

    if (!this.getConfigAutoStart()) {
      this.outputChannel.appendLine(
        '[ServiceManager] Auto-start is disabled. Start the service manually.'
      );
      this.setState('stopped');
      return false;
    }

    return this.start();
  }

  async start(): Promise<boolean> {
    if (this.process) {
      this.outputChannel.appendLine('[ServiceManager] Service is already running.');
      return true;
    }

    this.port = this.getConfigPort();

    const jarPath = path.join(this.extensionPath, 'server', 'hybris-index.jar');
    if (!fs.existsSync(jarPath)) {
      this.setState('error');
      const msg = `Hybris Index JAR not found at ${jarPath}`;
      this.outputChannel.appendLine(`[ServiceManager] ERROR: ${msg}`);
      vscode.window.showErrorMessage(msg);
      return false;
    }

    const javaPath = this.getConfigJavaPath();
    const args = ['-jar', jarPath, 'serve', '--watch', '--port', String(this.port)];

    const projectPath = this.getConfigProjectPath();
    if (projectPath) {
      args.push('--project', projectPath);
    }

    this.setState('starting');
    this.outputChannel.appendLine(
      `[ServiceManager] Starting: ${javaPath} ${args.join(' ')}`
    );
    this.outputChannel.show(true);

    try {
      this.process = cp.spawn(javaPath, args, {
        stdio: ['ignore', 'pipe', 'pipe'],
        cwd: vscode.workspace.workspaceFolders?.[0]?.uri.fsPath,
      });
      this.managedByUs = true;
    } catch (err) {
      this.setState('error');
      const msg = `Failed to spawn Java process: ${err instanceof Error ? err.message : String(err)}`;
      this.outputChannel.appendLine(`[ServiceManager] ERROR: ${msg}`);
      vscode.window.showErrorMessage(msg);
      return false;
    }

    this.process.stdout?.on('data', (data: Buffer) => {
      const text = data.toString();
      this.outputChannel.append(text);
      if (text.includes('ERROR:')) {
        this.setState('error');
      }
    });

    this.process.stderr?.on('data', (data: Buffer) => {
      this.outputChannel.append(data.toString());
    });

    this.process.on('exit', (code, signal) => {
      this.outputChannel.appendLine(
        `[ServiceManager] Process exited (code=${code}, signal=${signal})`
      );
      this.process = null;
      this.managedByUs = false;
      if (this.state !== 'error') {
        this.setState('stopped');
      }
    });

    this.process.on('error', (err) => {
      this.outputChannel.appendLine(`[ServiceManager] Process error: ${err.message}`);
      this.setState('error');
      if (err.message.includes('ENOENT')) {
        vscode.window.showErrorMessage(
          `Java not found at "${javaPath}". Configure hybris.indexService.javaPath in settings.`
        );
      }
    });

    const ready = await this.waitForReady(120_000, 500);
    if (ready) {
      this.setState('running');
      this.outputChannel.appendLine('[ServiceManager] Service is ready.');
    } else if (this.state !== 'error') {
      this.setState('error');
      this.outputChannel.appendLine('[ServiceManager] Service did not become ready within timeout.');
      vscode.window.showWarningMessage(
        'Hybris Index Service did not start within 120 seconds. Check the output channel.'
      );
    }

    return ready;
  }

  async stop(): Promise<void> {
    if (!this.process) {
      this.outputChannel.appendLine('[ServiceManager] No managed process to stop.');
      return;
    }
    this.outputChannel.appendLine('[ServiceManager] Stopping service...');
    this.process.kill('SIGTERM');

    await new Promise<void>((resolve) => {
      const timeout = setTimeout(() => {
        if (this.process) {
          this.process.kill('SIGKILL');
        }
        resolve();
      }, 5000);

      if (this.process) {
        this.process.once('exit', () => {
          clearTimeout(timeout);
          resolve();
        });
      } else {
        clearTimeout(timeout);
        resolve();
      }
    });

    this.process = null;
    this.managedByUs = false;
    this.setState('stopped');
    this.outputChannel.appendLine('[ServiceManager] Service stopped.');
  }

  // ── Readiness ──────────────────────────────────────────────────────

  private isServiceReachable(): Promise<boolean> {
    return new Promise<boolean>((resolve) => {
      const req = http.get(
        `http://localhost:${this.port}/api/status`,
        { timeout: 2000 },
        (res) => {
          res.resume();
          resolve(res.statusCode !== undefined && res.statusCode >= 200 && res.statusCode < 300);
        }
      );
      req.on('error', () => resolve(false));
      req.on('timeout', () => { req.destroy(); resolve(false); });
      req.end();
    });
  }

  private async waitForReady(timeoutMs: number, intervalMs: number): Promise<boolean> {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      if (!this.process) return false;
      if (this.state === 'error') return false;
      if (await this.isServiceReachable()) return true;
      await new Promise((r) => setTimeout(r, intervalMs));
    }
    return false;
  }

  // ── Utilities ──────────────────────────────────────────────────────

  isManaged(): boolean {
    return this.managedByUs;
  }

  showLogs(): void {
    this.outputChannel.show(true);
  }

  dispose(): void {
    if (this.process) {
      this.process.kill('SIGTERM');
      this.process = null;
    }
    this.stateListeners.length = 0;
    this.outputChannel.dispose();
  }
}
