// TypeScript interfaces mirroring the Kotlin backend models.
// The Kotlin backend uses Jackson snake_case serialization, so all
// property names here match the JSON wire format exactly.

// ─── Item Types ──────────────────────────────────────────────────────────────

export interface TypeAttribute {
  id: number;
  type_code: string;
  qualifier: string;
  attribute_type: string;
  persistence_type: string | null;
  database_column: string | null;
  mandatory: boolean;
  unique: boolean;
  initial: boolean;
  read: boolean;
  write: boolean;
  search: boolean;
  removable: boolean;
  partof: boolean;
  localized: boolean;
  default_value: string | null;
  description: string | null;
  extension_name: string;
}

export interface ItemType {
  code: string;
  extends_type: string | null;
  jalo_class: string | null;
  deployment_table: string | null;
  deployment_typecode: string | null;
  abstract: boolean;
  singleton: boolean;
  jalo_only: boolean;
  autocreate: boolean;
  generate: boolean;
  extension_name: string;
  description: string | null;
  attributes: TypeAttribute[];
}

export interface TypeAttributesResponse {
  type_code: string;
  attributes: TypeAttribute[];
}

export interface TypeHierarchyResponse {
  type_code: string;
  hierarchy: string[];
}

export interface TypeSubtypesResponse {
  type_code: string;
  subtypes: ItemType[];
}

// ─── Relations ───────────────────────────────────────────────────────────────

export interface Relation {
  code: string;
  source_type: string;
  source_cardinality: string;
  source_qualifier: string | null;
  source_ordered: boolean;
  source_navigable: boolean;
  target_type: string;
  target_cardinality: string;
  target_qualifier: string | null;
  target_ordered: boolean;
  target_navigable: boolean;
  deployment_table: string | null;
  deployment_typecode: string | null;
  localized: boolean;
  autocreate: boolean;
  extension_name: string;
  description: string | null;
}

export interface TypeRelationsResponse {
  type_code: string;
  relations: Relation[];
}

// ─── Enum Types ──────────────────────────────────────────────────────────────

export interface EnumValue {
  enum_code: string;
  code: string;
  extension_name: string;
}

export interface EnumType {
  code: string;
  dynamic: boolean;
  autocreate: boolean;
  generate: boolean;
  jalo_class: string | null;
  extension_name: string;
  description: string | null;
  values: EnumValue[];
}

// ─── Spring Beans ────────────────────────────────────────────────────────────

export interface BeanProperty {
  bean_id: string;
  property_name: string;
  value: string | null;
  ref: string | null;
  extension_name: string;
  source_file: string;
}

export interface BeanAlias {
  alias_name: string;
  target_bean: string;
  extension_name: string;
  source_file: string;
  resolved_class: string | null;
  load_order: number;
}

export interface SpringBean {
  id: string;
  class_name: string | null;
  parent_bean: string | null;
  scope: string | null;
  abstract: boolean;
  lazy_init: boolean;
  factory_bean: string | null;
  factory_method: string | null;
  init_method: string | null;
  destroy_method: string | null;
  extension_name: string;
  source_file: string;
  properties: BeanProperty[];
  aliases: BeanAlias[];
}

export interface BeanPropertiesResponse {
  bean_id: string;
  properties: BeanProperty[];
}

export interface AliasChainResponse {
  original_id: string;
  chain: BeanAlias[];
  resolved_bean: SpringBean;
}

// ─── Bean Definitions ────────────────────────────────────────────────────────

export interface BeanDefinitionProperty {
  id: number;
  bean_definition_id: number;
  name: string;
  type: string;
  description: string | null;
  equals: boolean;
  deprecated_since: string | null;
}

export interface BeanDefinition {
  id: number;
  class_name: string;
  type: string;
  extends_type: string | null;
  template: boolean;
  description: string | null;
  deprecated_since: string | null;
  extension_name: string;
  properties: BeanDefinitionProperty[];
}

// ─── Extensions ──────────────────────────────────────────────────────────────

export interface Extension {
  name: string;
  directory: string;
  core_module: boolean;
  web_module: boolean;
  requires_extension: string[];
  load_order: number;
  version: string | null;
  classprefix: string | null;
  is_platform: boolean;
}

export interface ExtensionsResponse {
  total: number;
  items: Extension[];
}

export interface ExtensionDependenciesResponse {
  extension: string;
  dependencies: Extension[];
}

export interface ExtensionDependentsResponse {
  extension: string;
  dependents: Extension[];
}

// ─── Search ──────────────────────────────────────────────────────────────────

export interface SearchResult {
  type: string;
  name: string;
  extension_name: string;
  description: string | null;
  rank: number;
  details: Record<string, unknown>;
}

export interface SearchResponse {
  query: string;
  total: number;
  results: SearchResult[];
}

// ─── Find (file content search) ──────────────────────────────────────────────

export interface LineMatch {
  line_number: number;
  line_content: string;
}

export interface FileSearchResult {
  file_path: string;
  relative_path: string;
  extension_name: string;
  file_type: string;
  matches: LineMatch[];
  rank: number;
}

export interface FindResponse {
  query: string;
  total: number;
  results: FileSearchResult[];
}

// ─── Files (filename search) ─────────────────────────────────────────────────

export interface FileInfo {
  file_path: string;
  relative_path: string;
  extension_name: string;
  file_type: string;
  line_count: number;
  size_bytes: number;
}

export interface FilesResponse {
  query: string;
  total: number;
  results: FileInfo[];
}

// ─── Source File Record ──────────────────────────────────────────────────────

export interface SourceFileRecord {
  file_path: string;
  relative_path: string;
  extension_name: string;
  file_type: string;
  content: string | null;
  line_count: number;
  size_bytes: number;
}

// ─── Status ──────────────────────────────────────────────────────────────────

export interface StatusResponse {
  status: string;
  extensions: number;
  item_types: number;
  enum_types: number;
  spring_beans: number;
  bean_definitions: number;
  source_files: number;
  last_build_time: string;
  db_path: string;
}

// ─── Generic Paged Response ──────────────────────────────────────────────────

export interface PagedResponse<T> {
  page: number;
  size: number;
  total: number;
  items: T[];
}
