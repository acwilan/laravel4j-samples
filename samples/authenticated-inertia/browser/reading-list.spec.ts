import { expect, test, type Page } from '@playwright/test';

async function signIn(page: Page, role: 'editor' | 'viewer') {
    await page.goto('/reading-list');
    await expect(page).toHaveURL('/sign-in');
    await page.getByLabel('Email').fill(`${role}@example.test`);
    await page.getByLabel('Password', { exact: true }).fill('demo-password');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page).toHaveURL('/reading-list');
    await expect(page.getByText(`Signed in as ${role}@example.test`)).toBeVisible();
}

test('an editor saves a title that a viewer can read after sign-out', async ({ page }) => {
    // Given
    await signIn(page, 'editor');
    await page.getByLabel('Book title').fill('The Left Hand of Darkness');

    // When
    await page.getByRole('button', { name: 'Save title' }).click();
    await expect(page.getByRole('status')).toHaveText('Saved title: The Left Hand of Darkness');
    await page.reload();
    await expect(page.getByRole('status')).toHaveText('Saved title: The Left Hand of Darkness');
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page).toHaveURL('/sign-in');
    await signIn(page, 'viewer');

    // Then
    await expect(page.getByRole('status')).toHaveText('Saved title: The Left Hand of Darkness');
    await expect(page.getByRole('button', { name: 'Save title' })).toHaveCount(0);
});

test('an editor sees server-side validation errors', async ({ page }) => {
    // Given
    await signIn(page, 'editor');

    const savedTitle = await page.getByRole('status').innerText();
    await page.getByLabel('Book title').fill('');

    // When
    await page.getByRole('button', { name: 'Save title' }).click();

    // Then
    await expect(page.getByRole('alert')).toHaveText('Enter a book title.');
    await expect(page.getByRole('status')).toHaveText(savedTitle);
});

test('a save without a CSRF token is rejected', async ({ page }) => {
    // Given
    await signIn(page, 'editor');

    const savedTitle = await page.getByRole('status').innerText();

    // When
    const response = await page.request.post('/reading-list', { data: { title: 'Rejected title' } });

    // Then
    expect(response.status()).toBe(403);
    expect(await response.text()).toContain('Invalid CSRF token');
    await page.reload();
    await expect(page.getByRole('status')).toHaveText(savedTitle);
});

test('the server denies a viewer with a valid CSRF token', async ({ page }) => {
    // Given
    await signIn(page, 'viewer');
    await page.reload();
    const pageData = await page.locator('script[data-page="app"]').textContent();
    const { props: { csrfToken } } = JSON.parse(pageData!);

    const savedTitle = await page.getByRole('status').innerText();

    // When
    const response = await page.request.post('/reading-list', {
        data: { title: 'Rejected title' },
        headers: { 'X-CSRF-Token': csrfToken },
    });

    // Then
    expect(response.status()).toBe(403);
    expect(await response.text()).toContain('Only editors can save a title.');
    await expect(page.getByRole('button', { name: 'Save title' })).toHaveCount(0);
    await page.reload();
    await expect(page.getByRole('status')).toHaveText(savedTitle);
});

test('signing out clears the authenticated session', async ({ page }) => {
    // Given
    await signIn(page, 'editor');

    // When
    await page.getByRole('button', { name: 'Sign out' }).click();

    // Then
    await expect(page).toHaveURL('/sign-in');
    await page.goto('/reading-list');
    await expect(page).toHaveURL('/sign-in');
});
