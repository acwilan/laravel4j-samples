import { Head, router, useForm } from '@inertiajs/react';
import type { SubmitEvent } from 'react';

type Props = {
    email: string;
    title: string;
    canEdit: boolean;
    csrfToken: string;
};

export default function ReadingList({ email, title, canEdit, csrfToken }: Props) {
    const form = useForm({ title });
    const headers = { 'X-CSRF-Token': csrfToken };

    function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        form.post('/reading-list', { headers });
    }

    return (
        <main>
            <Head title="Reading list" />
            <h1>Reading list</h1>
            <p>Signed in as {email}</p>
            <p role="status">{title ? `Saved title: ${title}` : 'No title saved yet.'}</p>
            {canEdit ? (
                <form onSubmit={submit}>
                    <label htmlFor="title">Book title</label>
                    <input id="title" value={form.data.title}
                        aria-invalid={Boolean(form.errors.title)}
                        aria-describedby={form.errors.title ? 'title-error' : undefined}
                        onChange={event => form.setData('title', event.target.value)} />
                    {form.errors.title && <p id="title-error" role="alert">{form.errors.title}</p>}
                    <button disabled={form.processing}>Save title</button>
                </form>
            ) : <p>Only editors can save a title.</p>}
            <button type="button" className="secondary"
                onClick={() => router.post('/sign-out', {}, { headers })}>Sign out</button>
        </main>
    );
}
