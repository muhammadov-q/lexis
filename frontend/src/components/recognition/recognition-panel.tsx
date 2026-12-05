'use client'

import Link from 'next/link'
import { ErrorNotice } from '@/components/error-notice'
import { Annotation } from '@/components/ui/annotation'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { LoadingOrb } from '@/components/ui/loading-orb'
import { Skeleton } from '@/components/ui/skeleton'
import { useElapsed } from '@/hooks/use-elapsed'
import type { ModelChoice } from '@/hooks/use-models'
import type { useRecognize } from '@/hooks/use-recognitions'
import type { WordSelection } from '@/hooks/use-word-selection'
import type { Prediction } from '@/lib/api/predict'
import { formatDuration } from '@/lib/format'
import type { ImageSource } from '@/lib/image-file'
import { describeRecognitionError } from './describe-error'
import { ModelPicker } from './model-picker'
import { RecognitionResult } from './recognition-result'

export type PageStatus = 'none' | 'cropping' | 'ready'

interface RecognitionPanelProps {
  page: PageStatus
  run: ReturnType<typeof useRecognize>
  recognition?: Prediction
  models: ModelChoice
  selection: WordSelection
  image?: ImageSource
  onRecognize: () => void
  onCancel: () => void
  onReadAgain: () => void
}

export function RecognitionPanel({
  page,
  run,
  recognition,
  models,
  selection,
  image,
  onRecognize,
  onCancel,
  onReadAgain,
}: RecognitionPanelProps) {
  const label = run.isPending ? 'Recognizing…' : run.isError ? 'Try again' : 'Recognize page'

  if (run.isSuccess) {
    return (
      <Card className="space-y-6 lg:sticky lg:top-8">
        <RecognitionResult
          recognition={recognition ?? run.data.recognition}
          selection={selection}
          image={image}
          durationMs={run.data.durationMs}
          savedId={run.data.savedId}
        />
        {run.data.savedId !== undefined ? (
          <p className="text-sm text-muted-foreground">
            Saved to{' '}
            <Link
              href={`/dashboard/history/${run.data.savedId}`}
              className="font-medium text-foreground underline underline-offset-4"
            >
              history
            </Link>
          </p>
        ) : (
          <p className="text-sm text-muted-foreground">
            Not saved.{' '}
            <Link
              href="/sign-in"
              className="font-medium text-foreground underline underline-offset-4"
            >
              Sign in
            </Link>{' '}
            to keep your results.
          </p>
        )}
        <Button variant="outline" className="w-full" onClick={onReadAgain}>
          Read with another model
        </Button>
      </Card>
    )
  }

  return (
    <Card className="space-y-8 lg:sticky lg:top-8">
      <div className="space-y-2">
        <p className="font-mono text-sm text-muted-foreground">Recognition</p>
        <h2 className="text-2xl font-medium">Read the page</h2>
        <p className="text-muted-foreground">
          The model reads each word on the page and translates it.
        </p>
      </div>

      <div className="space-y-4">
        <ModelPicker choice={models} disabled={run.isPending} />
        <Button
          size="lg"
          className="w-full"
          disabled={page !== 'ready' || run.isPending}
          onClick={onRecognize}
        >
          {label}
        </Button>
      </div>

      {run.isIdle && <IdleState page={page} />}
      {run.isPending && <PendingState submittedAt={run.submittedAt} onCancel={onCancel} />}
      {run.isError && <ErrorNotice {...describeRecognitionError(run.error)} />}
    </Card>
  )
}

const IDLE_COPY: Record<PageStatus, { title: string; message: string }> = {
  none: { title: 'No page yet', message: 'Add a page image to get started.' },
  cropping: { title: 'Cropping the page', message: 'Apply or cancel the crop to read the page.' },
  ready: { title: 'Ready to read', message: 'Recognize the page to see what the model returns.' },
}

function IdleState({ page }: { page: PageStatus }) {
  const { title, message } = IDLE_COPY[page]

  return (
    <div className="flex items-center gap-5">
      <LoadingOrb state="searching" size={64} paused />
      <div className="space-y-1">
        <p className="font-medium">{title}</p>
        <p className="text-sm text-muted-foreground">{message}</p>
      </div>
    </div>
  )
}

function PendingState({ submittedAt, onCancel }: { submittedAt: number; onCancel: () => void }) {
  const elapsed = useElapsed(submittedAt)

  return (
    <div className="space-y-8" aria-live="polite">
      <div className="flex items-center gap-5">
        <LoadingOrb state="searching" size={64} />
        <div className="flex-1 space-y-1">
          <p className="font-medium">Reading the page</p>
          <Annotation>{formatDuration(elapsed)} elapsed</Annotation>
        </div>
        <Button variant="ghost" size="sm" onClick={onCancel}>
          Cancel
        </Button>
      </div>
      <div aria-hidden className="space-y-4">
        <Skeleton className="h-4 w-40" />
        <div className="space-y-2">
          {['w-28', 'w-16'].map((width) => (
            <div
              key={width}
              className="flex items-center justify-between rounded-xl bg-muted px-4 py-3"
            >
              <Skeleton className="h-4 w-24" />
              <Skeleton className={`h-6 ${width}`} />
            </div>
          ))}
        </div>
        <Skeleton className="h-28 w-full rounded-2xl" />
      </div>
    </div>
  )
}
