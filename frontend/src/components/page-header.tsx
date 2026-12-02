import { ArrowLeftIcon } from 'lucide-react'
import type { Route } from 'next'
import Link from 'next/link'

export function PageHeader({ title, description }: { title: string; description: string }) {
  return (
    <div className="mb-10">
      <h1 className="text-3xl font-semibold tracking-tight lg:text-4xl">{title}</h1>
      <p className="mt-3 text-lg text-muted-foreground">{description}</p>
    </div>
  )
}

interface DetailHeaderProps {
  back: { href: Route; label: string }
  title: React.ReactNode
  meta?: string
}

export function DetailHeader({ back, title, meta }: DetailHeaderProps) {
  return (
    <div className="mb-6 space-y-2">
      <Link
        href={back.href}
        className="inline-flex items-center gap-2 rounded-lg text-sm text-muted-foreground outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring"
      >
        <ArrowLeftIcon className="size-4" aria-hidden="true" />
        {back.label}
      </Link>

      <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-1">
        <h1 className="min-w-0 truncate text-3xl font-semibold tracking-tight">{title}</h1>
        {meta && <p className="text-muted-foreground">{meta}</p>}
      </div>
    </div>
  )
}
