interface SkeletonProps {
    className?: string;
}

export default function Skeleton({ className = "" }: SkeletonProps) {
    return (
        <div
            className={`bg-[var(--apple-bg-tertiary)] animate-pulse rounded-xl ${className}`}
            aria-hidden="true"
        />
    );
}
