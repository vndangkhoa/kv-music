interface SkeletonProps {
    className?: string;
}

export default function Skeleton({ className = '' }: SkeletonProps) {
    return (
        <div
            className={`apple-skeleton rounded-xl ${className}`}
            aria-hidden="true"
        />
    );
}

export function TrackRowSkeleton({
    count = 5,
    showRank = false,
}: {
    count?: number;
    showRank?: boolean;
}) {
    const widths = ['w-3/5', 'w-2/3', 'w-1/2', 'w-3/4', 'w-2/5'];
    return (
        <div aria-hidden="true">
            {Array.from({ length: count }).map((_, idx) => (
                <div
                    key={idx}
                    className={`flex items-center gap-3 px-3 py-2.5 ${
                        idx < count - 1 ? 'border-b border-[var(--apple-separator)]' : ''
                    }`}
                >
                    {showRank && (
                        <div className="w-7 flex justify-center shrink-0">
                            <Skeleton className="h-3.5 w-4 rounded-md" />
                        </div>
                    )}
                    <Skeleton className="w-11 h-11 rounded-lg shrink-0" />
                    <div className="flex-1 min-w-0 space-y-2">
                        <Skeleton className={`h-3.5 ${widths[idx % widths.length]} rounded-md`} />
                        <Skeleton className="h-3 w-1/3 rounded-md opacity-75" />
                    </div>
                    <Skeleton className="h-3 w-8 rounded-md shrink-0" />
                </div>
            ))}
        </div>
    );
}
