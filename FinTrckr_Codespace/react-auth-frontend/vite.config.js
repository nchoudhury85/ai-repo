import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: { port: 3000 },
  test: {
    environment: "node", // component tests opt in with `// @vitest-environment jsdom`
    env: { VITE_API_BASE_URL: "http://127.0.0.1:18443" }, // tests talk to a local mock server
    include: ["tests/**/*.test.{js,jsx}"],
  },
});
