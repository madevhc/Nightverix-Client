import { defineConfig, type ConfigEnv, type UserConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig(async (_env: ConfigEnv): Promise<UserConfig> => ({
  plugins: [react()],

  clearScreen: false,
  server: {
    port: 1420,
    strictPort: true,
    host: "localhost",
    warmup: {
      clientFiles: ["./src/main.tsx", "./src/layout/MainLayout.tsx", "./src/routes/*.tsx"],
    },
    watch: {
      ignored: ["**/src-tauri/**", "**/.vs/**", "**/.idea/**", "**/target/**"],
    },
  },

  optimizeDeps: {
    include: ["skinview3d", "@supabase/supabase-js", "react-router-dom"],
  },

  envPrefix: ["VITE_", "TAURI_ENV_*"],

  build: {
    target: process.env.TAURI_ENV_PLATFORM === "windows" ? "chrome105" : "safari13",
    minify: !process.env.TAURI_ENV_DEBUG ? "esbuild" : false,
    sourcemap: !!process.env.TAURI_ENV_DEBUG,
    rollupOptions: {
      input: {
        main: "index.html",
        developer: "developer.html",
      },
    },
  },
}));
