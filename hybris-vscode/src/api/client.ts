import * as http from 'node:http';
import type {
  StatusResponse,
  PagedResponse,
  ItemType,
  TypeAttribute,
  TypeAttributesResponse,
  TypeHierarchyResponse,
  TypeSubtypesResponse,
  TypeRelationsResponse,
  EnumType,
  SpringBean,
  BeanPropertiesResponse,
  AliasChainResponse,
  BeanDefinition,
  Extension,
  ExtensionsResponse,
  ExtensionDependenciesResponse,
  ExtensionDependentsResponse,
  SearchResponse,
  FindResponse,
  FileInfo,
  FilesResponse,
} from './types.js';

// ─── Cache ───────────────────────────────────────────────────────────────────

interface CacheEntry<T> {
  data: T;
  expiry: number;
}

const TTL_STATUS = 30 * 1000;       // 30 seconds
const TTL_TYPE   = 5 * 60 * 1000;   // 5 minutes
const TTL_EXT    = 10 * 60 * 1000;  // 10 minutes

// ─── Connection State ────────────────────────────────────────────────────────

export type ConnectionState = 'connected' | 'disconnected' | 'unknown';

type ConnectionListener = (state: ConnectionState) => void;

// ─── Client ──────────────────────────────────────────────────────────────────

export class HybrisIndexClient {
  private baseUrl: string;
  private cache = new Map<string, CacheEntry<unknown>>();
  private connectionState: ConnectionState = 'unknown';
  private connectionListeners: ConnectionListener[] = [];

  constructor(baseUrl: string = 'http://localhost:8088') {
    this.baseUrl = baseUrl.replace(/\/+$/, '');
  }

  // ── Connection events ────────────────────────────────────────────────────

  onConnectionChanged(listener: ConnectionListener): () => void {
    this.connectionListeners.push(listener);
    return () => {
      const idx = this.connectionListeners.indexOf(listener);
      if (idx >= 0) this.connectionListeners.splice(idx, 1);
    };
  }

  getConnectionState(): ConnectionState {
    return this.connectionState;
  }

  private setConnectionState(state: ConnectionState): void {
    if (state !== this.connectionState) {
      this.connectionState = state;
      for (const listener of this.connectionListeners) {
        listener(state);
      }
    }
  }

  // ── Cache helpers ────────────────────────────────────────────────────────

  clearCache(): void {
    this.cache.clear();
  }

  private getCached<T>(key: string): T | undefined {
    const entry = this.cache.get(key);
    if (!entry) return undefined;
    if (Date.now() > entry.expiry) {
      this.cache.delete(key);
      return undefined;
    }
    return entry.data as T;
  }

  private setCache<T>(key: string, data: T, ttl: number): void {
    this.cache.set(key, { data, expiry: Date.now() + ttl });
  }

  // ── HTTP layer ───────────────────────────────────────────────────────────

  private request<T>(path: string): Promise<T> {
    return new Promise<T>((resolve, reject) => {
      const url = `${this.baseUrl}${path}`;
      const attempt = (retry: boolean) => {
        const req = http.get(url, (res) => {
          let body = '';
          res.on('data', (chunk: Buffer) => { body += chunk.toString(); });
          res.on('end', () => {
            this.setConnectionState('connected');
            if (res.statusCode && res.statusCode >= 200 && res.statusCode < 300) {
              try {
                resolve(JSON.parse(body) as T);
              } catch (err) {
                reject(new Error(`Failed to parse response from ${path}: ${err}`));
              }
            } else {
              reject(new Error(`HTTP ${res.statusCode} from ${path}: ${body}`));
            }
          });
        });
        req.on('error', (err) => {
          if (retry) {
            attempt(false);
          } else {
            this.setConnectionState('disconnected');
            reject(new Error(`Connection error for ${path}: ${err.message}`));
          }
        });
        req.end();
      };
      attempt(true);
    });
  }

  private async cachedRequest<T>(path: string, ttl: number): Promise<T> {
    const cached = this.getCached<T>(path);
    if (cached !== undefined) return cached;
    const data = await this.request<T>(path);
    this.setCache(path, data, ttl);
    return data;
  }

  // ── Status ───────────────────────────────────────────────────────────────

  async getStatus(): Promise<StatusResponse> {
    return this.cachedRequest<StatusResponse>('/api/status', TTL_STATUS);
  }

  // ── Item Types ───────────────────────────────────────────────────────────

  async getTypes(page: number = 1, size: number = 50): Promise<PagedResponse<ItemType>> {
    return this.cachedRequest<PagedResponse<ItemType>>(
      `/api/types?page=${page}&size=${size}`, TTL_TYPE
    );
  }

  async getType(code: string): Promise<ItemType> {
    return this.cachedRequest<ItemType>(
      `/api/types/${encodeURIComponent(code)}`, TTL_TYPE
    );
  }

  async getTypeAttributes(code: string): Promise<TypeAttributesResponse> {
    return this.cachedRequest<TypeAttributesResponse>(
      `/api/types/${encodeURIComponent(code)}/attributes`, TTL_TYPE
    );
  }

  async getAllAttributes(code: string): Promise<TypeAttributesResponse> {
    return this.cachedRequest<TypeAttributesResponse>(
      `/api/types/${encodeURIComponent(code)}/all-attributes`, TTL_TYPE
    );
  }

  async getTypeHierarchy(code: string): Promise<TypeHierarchyResponse> {
    return this.cachedRequest<TypeHierarchyResponse>(
      `/api/types/${encodeURIComponent(code)}/hierarchy`, TTL_TYPE
    );
  }

  async getSubtypes(code: string): Promise<TypeSubtypesResponse> {
    return this.cachedRequest<TypeSubtypesResponse>(
      `/api/types/${encodeURIComponent(code)}/subtypes`, TTL_TYPE
    );
  }

  async getRelations(code: string): Promise<TypeRelationsResponse> {
    return this.cachedRequest<TypeRelationsResponse>(
      `/api/types/${encodeURIComponent(code)}/relations`, TTL_TYPE
    );
  }

  // ── Enum Types ───────────────────────────────────────────────────────────

  async getEnums(page: number = 1, size: number = 50): Promise<PagedResponse<EnumType>> {
    return this.cachedRequest<PagedResponse<EnumType>>(
      `/api/enums?page=${page}&size=${size}`, TTL_TYPE
    );
  }

  async getEnum(code: string): Promise<EnumType> {
    return this.cachedRequest<EnumType>(
      `/api/enums/${encodeURIComponent(code)}`, TTL_TYPE
    );
  }

  // ── Spring Beans ─────────────────────────────────────────────────────────

  async getBeans(page: number = 1, size: number = 50): Promise<PagedResponse<SpringBean>> {
    return this.cachedRequest<PagedResponse<SpringBean>>(
      `/api/beans?page=${page}&size=${size}`, TTL_TYPE
    );
  }

  async getBean(id: string): Promise<SpringBean> {
    return this.cachedRequest<SpringBean>(
      `/api/beans/${encodeURIComponent(id)}`, TTL_TYPE
    );
  }

  async getBeanProperties(id: string): Promise<BeanPropertiesResponse> {
    return this.cachedRequest<BeanPropertiesResponse>(
      `/api/beans/${encodeURIComponent(id)}/properties`, TTL_TYPE
    );
  }

  async getAliasChain(id: string): Promise<AliasChainResponse> {
    return this.cachedRequest<AliasChainResponse>(
      `/api/beans/${encodeURIComponent(id)}/alias-chain`, TTL_TYPE
    );
  }

  // ── Bean Definitions ─────────────────────────────────────────────────────

  async getBeanDefinitions(
    type?: string,
    page: number = 1,
    size: number = 50
  ): Promise<PagedResponse<BeanDefinition>> {
    const params = new URLSearchParams();
    if (type) params.set('type', type);
    params.set('page', String(page));
    params.set('size', String(size));
    return this.cachedRequest<PagedResponse<BeanDefinition>>(
      `/api/bean-definitions?${params.toString()}`, TTL_TYPE
    );
  }

  async getBeanDefinition(className: string): Promise<BeanDefinition> {
    return this.cachedRequest<BeanDefinition>(
      `/api/bean-definitions/${encodeURIComponent(className)}`, TTL_TYPE
    );
  }

  // ── Extensions ───────────────────────────────────────────────────────────

  async getExtensions(): Promise<ExtensionsResponse> {
    return this.cachedRequest<ExtensionsResponse>('/api/extensions', TTL_EXT);
  }

  async getExtension(name: string): Promise<Extension> {
    return this.cachedRequest<Extension>(
      `/api/extensions/${encodeURIComponent(name)}`, TTL_EXT
    );
  }

  async getExtensionDependencies(name: string): Promise<ExtensionDependenciesResponse> {
    return this.cachedRequest<ExtensionDependenciesResponse>(
      `/api/extensions/${encodeURIComponent(name)}/dependencies`, TTL_EXT
    );
  }

  async getExtensionDependents(name: string): Promise<ExtensionDependentsResponse> {
    return this.cachedRequest<ExtensionDependentsResponse>(
      `/api/extensions/${encodeURIComponent(name)}/dependents`, TTL_EXT
    );
  }

  // ── Search ───────────────────────────────────────────────────────────────

  async search(q: string, limit: number = 50): Promise<SearchResponse> {
    const params = new URLSearchParams();
    params.set('q', q);
    params.set('limit', String(limit));
    return this.request<SearchResponse>(`/api/search?${params.toString()}`);
  }

  // ── Find (file content search) ──────────────────────────────────────────

  async find(
    q: string,
    ext?: string,
    extension?: string,
    limit: number = 50,
    regex: boolean = false
  ): Promise<FindResponse> {
    const params = new URLSearchParams();
    params.set('q', q);
    if (ext) params.set('ext', ext);
    if (extension) params.set('extension', extension);
    params.set('limit', String(limit));
    if (regex) params.set('regex', 'true');
    return this.request<FindResponse>(`/api/find?${params.toString()}`);
  }

  // ── Files (filename search) ─────────────────────────────────────────────

  async searchFiles(q: string, regex: boolean = false, limit: number = 50): Promise<FilesResponse> {
    const params = new URLSearchParams();
    params.set('q', q);
    if (regex) params.set('regex', 'true');
    params.set('limit', String(limit));
    return this.request<FilesResponse>(`/api/files?${params.toString()}`);
  }

  // ── Lifecycle ────────────────────────────────────────────────────────────

  dispose(): void {
    this.cache.clear();
    this.connectionListeners.length = 0;
  }
}
