import { defineConfig, devices } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  timeout: 45_000,
  fullyParallel: false,
  retries: 0,
  use: {
    baseURL: "http://127.0.0.1:4195",
    trace: "off"
  },
  projects: [
    {
      name: "chromium",
      use: { ...devices["Desktop Chrome"] }
    }
  ],
  webServer: {
    command: "npm run preview --workspace=@zensy/ia-bolivia-sandbox -- --host 127.0.0.1 --port 4195",
    url: "http://127.0.0.1:4195",
    reuseExistingServer: !process.env.CI,
    timeout: 30_000
  }
});
