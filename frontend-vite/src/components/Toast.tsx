import { useToastStore } from '../stores/toastStore';

export default function Toast() {
    const toasts = useToastStore(s => s.toasts);
    if (toasts.length === 0) return null;

    return (
        <div className="fixed top-[72px] fold:top-20 left-1/2 -translate-x-1/2 z-[120] flex flex-col items-center gap-2 pointer-events-none px-4 w-full max-w-md">
            {toasts.map(t => (
                <div
                    key={t.id}
                    className="px-4 py-2.5 rounded-full apple-glass-dense text-[13px] font-semibold text-[var(--apple-label-primary)] animate-in"
                >
                    <span className="inline-block w-2 h-2 rounded-full bg-[var(--apple-accent)] mr-2 align-middle" />
                    {t.message}
                </div>
            ))}
        </div>
    );
}
