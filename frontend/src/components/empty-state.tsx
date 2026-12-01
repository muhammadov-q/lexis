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
