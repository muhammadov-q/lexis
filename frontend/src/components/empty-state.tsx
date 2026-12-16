import type { Route } from 'next'
import Link from 'next/link'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'

interface EmptyStateProps {
  title: string
  message: string
  action: { href: Route; label: string }
}

export function EmptyState({ title, message, action }: EmptyStateProps) {
  return (
    <Card className="space-y-4">
      <p className="font-medium">{title}</p>
      <p className="text-muted-foreground">{message}</p>
      <Button asChild>
        <Link href={action.href}>{action.label}</Link>
      </Button>
    </Card>
  )
}

export function SignInPrompt({ title, message }: Omit<EmptyStateProps, 'action'>) {
  return (
    <EmptyState title={title} message={message} action={{ href: '/sign-in', label: 'Sign in' }} />
  )
}

interface NoMatchesProps {
  title: string
  message: string
  onClear: () => void
}

export function NoMatches({ title, message, onClear }: NoMatchesProps) {
  return (
    <div className="space-y-4 rounded-xl bg-muted p-5">
      <div className="space-y-1">
        <p className="font-medium break-words">{title}</p>
        <p className="text-sm text-muted-foreground">{message}</p>
      </div>
      <Button onClick={onClear}>Clear search</Button>
    </div>
  )
}
