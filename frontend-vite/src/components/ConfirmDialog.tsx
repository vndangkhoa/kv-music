import { useEffect, useId, useRef } from 'react';
import { X } from 'lucide-react';
import { useModalDialog } from '../hooks/useModalDialog';

export interface ConfirmDialogProps {
    isOpen: boolean;
    title: string;
    message: string;
    confirmLabel?: string;
    cancelLabel?: string;
    destructive?: boolean;
    busy?: boolean;
    onConfirm: () => void | Promise<void>;
    onCancel: () => void;
}

export default function ConfirmDialog({
    isOpen,
    title,
    message,
    confirmLabel = 'Delete',
    cancelLabel = 'Cancel',
    destructive = true,
    busy = false,
    onConfirm,
    onCancel,
}: ConfirmDialogProps) {
    const dialogRef = useRef<HTMLDialogElement>(null);
    const cancelBtnRef = useRef<HTMLButtonElement>(null);
    const titleId = useId();
    const descId = useId();

    useModalDialog(dialogRef, isOpen, onCancel);

    useEffect(() => {
        if (isOpen) {
            requestAnimationFrame(() => cancelBtnRef.current?.focus());
        }
    }, [isOpen]);

    return (
        <dialog
            ref={dialogRef}
            aria-labelledby={titleId}
            aria-describedby={descId}
            {...({ closedby: 'any' } as any)}
            className="m-auto w-[calc(100%-2rem)] max-w-sm rounded-2xl apple-glass-dense text-[var(--apple-label-primary)] p-0"
        >
            <div className="p-6 space-y-4">
                <div className="flex items-start justify-between gap-3">
                    <h1 id={titleId} className="text-[17px] font-bold text-[var(--apple-label-primary)] leading-snug">
                        {title}
                    </h1>
                    <button
                        type="button"
                        onClick={() => dialogRef.current?.close()}
                        aria-label="Close dialog"
                        className="w-8 h-8 rounded-full text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center flex-shrink-0 transition"
                    >
                        <X className="w-4 h-4" />
                    </button>
                </div>

                <p id={descId} className="text-[14px] text-[var(--apple-label-secondary)] leading-relaxed">
                    {message}
                </p>

                <div className="flex items-center justify-end gap-2 pt-2">
                    <button
                        ref={cancelBtnRef}
                        type="button"
                        autoFocus
                        disabled={busy}
                        onClick={() => dialogRef.current?.close()}
                        className="h-9 px-4 rounded-full text-[13px] font-semibold text-[var(--apple-label-primary)] bg-[var(--apple-bg-tertiary)] hover:bg-[var(--apple-hover)] transition disabled:opacity-40"
                    >
                        {cancelLabel}
                    </button>
                    <button
                        type="button"
                        disabled={busy}
                        onClick={() => {
                            void onConfirm();
                        }}
                        className={`h-9 px-5 rounded-full text-[13px] font-semibold transition disabled:opacity-40 ${
                            destructive
                                ? 'bg-[var(--apple-red)] hover:brightness-110 text-white'
                                : 'bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] hover:brightness-105'
                        }`}
                    >
                        {busy ? 'Working…' : confirmLabel}
                    </button>
                </div>
            </div>
        </dialog>
    );
}
