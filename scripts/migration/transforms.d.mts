export declare const POST_INTERNAL_FIELDS: string[];
export declare const REDACTED_STORAGE_OWNER_HASH: string;

export declare type TableMapping = {
  table: string;
  idKey: string;
  columns: Record<string, string>;
  jsonColumns: string[];
};

export declare const TABLE_MAPPINGS: Record<string, TableMapping>;

export declare function flattenTimestamps(value: unknown): unknown;
export declare function isRedactedStorageOwnerHash(doc: Record<string, unknown>): boolean;
export declare function documentToRow(mapping: TableMapping, doc: Record<string, unknown>): Record<string, unknown>;
export declare function toDatabaseParams(row: Record<string, unknown>, jsonColumns: string[]): unknown[];
export declare function documentToExport(mapping: TableMapping, id: string, data: Record<string, unknown>): Record<string, unknown>;
