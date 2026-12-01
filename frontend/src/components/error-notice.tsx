import { CircleAlertIcon } from 'lucide-react'

interface ErrorNoticeProps {
  title: string
  message: string
  children?: React.ReactNode
}

export function ErrorNotice({ title, message, children }: ErrorNoticeProps) {
  return (
    <div role="alert" className="flex gap-3 rounded-xl bg-muted p-5">
      <CircleAlertIcon aria-hidden className="mt-0.5 size-5 shrink-0 text-foreground" />
      <div className="flex-1 space-y-3">
        <div className="space-y-1">
          <p className="font-medium">{title}</p>
          <p className="text-sm text-muted-foreground">{message}</p>
        </div>
        {children}
      </div>
    </div>
  )
}
