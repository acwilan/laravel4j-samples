import { defineConfig, devices } from '@playwright/test';

const port = process.env.PLAYWRIGHT_PORT ?? '18080';
const baseURL = `http://127.0.0.1:${port}`;

export default defineConfig({
    testDir: './browser',
    use: { baseURL, ...devices['Desktop Chrome'] },
    webServer: {
        command: 'java -jar target/authenticated-inertia-1.0-SNAPSHOT.jar',
        url: `${baseURL}/sign-in`,
        env: { HTTP_PORT: port },
        reuseExistingServer: false,
    },
});
