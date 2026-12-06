// [Diubah oleh Gemini - 2026-12-06] Konfigurasi Vite untuk Stay Pro Desktop (Tauri 2)
import { defineConfig } from "vite";

export default defineConfig({
  clearScreen: false,
  server: {
    port: 1425,
    strictPort: true,
  },
  build: {
    target: "es2022",
    outDir: "dist",
    emptyOutDir: true,
  },
});
