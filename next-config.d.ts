// Type declaration so tests can import the ESM Next.js config.
// Next.js itself reads next.config.mjs directly; this only affects TypeScript.
declare module '*.mjs' {
  const config: Record<string, unknown>;
  export default config;
}
