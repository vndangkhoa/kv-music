import { useEffect, useId, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { useModalDialog } from '../hooks/useModalDialog';

interface CreatePlaylistModalProps {
    isOpen: boolean;
    onClose: () => void;
    onCreate: (name: string, description?: string) => Promise<void> | void;
    mode?: 'create' | 'edit';
    initialTitle?: string;
    initialDescription?: string;
}

export default function CreatePlaylistModal({
    isOpen,
    onClose,
    onCreate,
    mode = 'create',
    initialTitle = '',
    initialDescription = '',
}: CreatePlaylistModalProps) {
    const [name, setName] = useState(initialTitle);
    const [description, setDescription] = useState(initialDescription);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const dialogRef = useRef<HTMLDialogElement>(null);
    const titleInputRef = useRef<HTMLInputElement>(null);
    const titleId = useId();
    const titleInputId = useId();
    const descInputId = useId();

    useModalDialog(dialogRef, isOpen, onClose);

    useEffect(() => {
        if (isOpen) {
            setName(initialTitle);
            setDescription(initialDescription);
            setError(null);
            setSubmitting(false);
            requestAnimationFrame(() => titleInputRef.current?.focus());
        }
    }, [isOpen, initialTitle, initialDescription]);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        const trimmed = name.trim();
        if (!trimmed || submitting) return;

        setSubmitting(true);
        setError(null);
        try {
            await onCreate(trimmed, description.trim() || undefined);
            setName('');
            setDescription('');
            dialogRef.current?.close('submitted');
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Could not save playlist');
        } finally {
            setSubmitting(false);
        }
    };

    const heading = mode === 'edit' ? 'Edit Playlist' : 'New Playlist';
    const submitLabel = submitting
        ? (mode === 'edit' ? 'Saving…' : 'Creating…')
        : (mode === 'edit' ? 'Save' : 'Create');

    return (
        <dialog
            ref={dialogRef}
            aria-labelledby={titleId}
            {...({ closedby: 'any' } as any)}
            className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl apple-glass-dense text-[var(--apple-label-primary)] p-0"
        >
            <div className="p-6">
                <div className="flex items-center justify-between mb-5">
                    <h1 id={titleId} className="text-[18px] font-bold tracking-tight text-[var(--apple-label-primary)]">
                        {heading}
                    </h1>
                    <button
                        type="button"
                        onClick={() => dialogRef.current?.close()}
                        aria-label="Close dialog"
                        className="w-8 h-8 rounded-full text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center transition"
                    >
                        <X className="w-4 h-4" />
                    </button>
                </div>

                <form onSubmit={handleSubmit} className="space-y-4">
                    <div>
                        <label htmlFor={titleInputId} className="block text-[12px] font-semibold text-[var(--apple-label-secondary)] mb-1.5">
                            Title
                        </label>
                        <input
                            id={titleInputId}
                            ref={titleInputRef}
                            type="text"
                            value={name}
                            onChange={(e) => setName(e.target.value)}
                            placeholder="Give your playlist a title"
                            maxLength={100}
                            className="w-full h-11 px-3.5 bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-xl text-[14px] text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] focus:outline-none focus:border-[var(--apple-accent)]"
                            autoFocus
                        />
                    </div>

                    <div>
                        <label htmlFor={descInputId} className="block text-[12px] font-semibold text-[var(--apple-label-secondary)] mb-1.5">
                            Description
                        </label>
                        <input
                            id={descInputId}
                            type="text"
                            value={description}
                            onChange={(e) => setDescription(e.target.value)}
                            placeholder="Optional description"
                            maxLength={240}
                            className="w-full h-11 px-3.5 bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-xl text-[14px] text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] focus:outline-none focus:border-[var(--apple-accent)]"
                        />
                    </div>

                    {error && (
                        <p className="text-xs text-[var(--apple-red)]" role="alert">
                            {error}
                        </p>
                    )}

                    <div className="flex items-center justify-end gap-2 pt-2">
                        <button
                            type="button"
                            onClick={() => dialogRef.current?.close()}
                            className="h-9 px-4 rounded-full text-[13px] font-semibold text-[var(--apple-label-primary)] bg-[var(--apple-bg-tertiary)] hover:bg-[var(--apple-hover)] transition"
                        >
                            Cancel
                        </button>
                        <button
                            type="submit"
                            disabled={!name.trim() || submitting}
                            className="h-9 px-5 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] text-[13px] font-semibold hover:brightness-105 disabled:opacity-40 disabled:pointer-events-none transition"
                        >
                            {submitLabel}
                        </button>
                    </div>
                </form>
            </div>
        </dialog>
    );
}
