import { cn } from '@/lib/utils'

export function LinkDot({ pulse = false, className }: { pulse?: boolean; className?: string }) {
  return (
    <span aria-hidden className={cn('relative flex size-2 shrink-0', className)}>
      {pulse && (
        <span className="absolute inline-flex size-full animate-ping rounded-full bg-signal opacity-75 motion-reduce:animate-none" />
      )}
      <span className="relative inline-flex size-2 rounded-full bg-signal" />
    </span>
  )
}
