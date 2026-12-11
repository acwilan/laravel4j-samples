import { Head, useForm } from '@inertiajs/react';
import type { SubmitEvent } from 'react';

export default function SignIn({ csrfToken }: { csrfToken: string }) {
    const form = useForm({ email: '', password: '' });

    function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        form.post('/sign-in', {
            headers: { 'X-CSRF-Token': csrfToken },
            onFinish: () => form.reset('password'),
        });
    }

    return (
        <main>
            <Head title="Sign in" />
            <h1>Sign in to the reading list</h1>
            <form onSubmit={submit}>
                <label htmlFor="email">Email</label>
                <input id="email" type="email" autoComplete="username" required
                    value={form.data.email} onChange={event => form.setData('email', event.target.value)} />
                <label htmlFor="password">Password</label>
                <input id="password" type="password" autoComplete="current-password" required
                    value={form.data.password} onChange={event => form.setData('password', event.target.value)} />
                {form.errors.email && <p role="alert">{form.errors.email}</p>}
                <button disabled={form.processing}>Sign in</button>
            </form>
            <details>
                <summary>Demo accounts</summary>
                <p>Editor: <code>editor@example.test</code></p>
                <p>Viewer: <code>viewer@example.test</code></p>
                <p>Password: <code>demo-password</code></p>
            </details>
        </main>
    );
}
