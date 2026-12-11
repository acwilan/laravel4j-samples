import { createInertiaApp } from '@inertiajs/react';
import ReadingList from './ReadingList';
import SignIn from './SignIn';
import './styles.css';

const pages = { SignIn, ReadingList };

void createInertiaApp({
    resolve(name) {
        if (!Object.hasOwn(pages, name)) {
            throw new Error(`Unknown page: ${name}`);
        }
        return pages[name as keyof typeof pages];
    },
});
