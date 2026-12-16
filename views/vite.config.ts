import { defineConfig } from "vite";

export default defineConfig({
  root: "src",
  build: {
    outDir: "../dist",
    emptyOutDir: true,
  },
  server: {
    port: 5173,
  },
  test: {
    root: ".",
    include: ["tests/**/*.{test,spec}.{ts,tsx}"],
  },
});
