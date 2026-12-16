'use client'

import { useState } from 'react'
import { SignInPrompt } from '@/components/empty-state'
import { ErrorNotice } from '@/components/error-notice'
import { DetailHeader } from '@/components/page-header'
import { RecognitionResult } from '@/components/recognition/recognition-result'
import { Transcript } from '@/components/transcript/transcript'
import { PageScan } from '@/components/transcript/page-scan'
import { Card } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { useRecognition } from '@/hooks/use-recognitions'
import { useWordSelection } from '@/hooks/use-word-selection'
import { isUnauthorized } from '@/lib/api/client'
import { recognitionImageUrl, type Recognition } from '@/lib/api/recognitions'
import { formatDateTime } from '@/lib/format'

export function SavedRecognition({ id, word = null }: { id: number; word?: number | null }) {
  const query = useRecognition(id)

  return (
    <>
      <DetailHeader
        back={{ href: '/dashboard/history', label: 'History' }}
        title={query.isSuccess ? query.data.filename || 'Untitled page' : 'Result'}
        meta={query.isSuccess ? `Read on ${formatDateTime(query.data.created_at)}` : undefined}
      />

      {query.isPending && <SavedRecognitionSkeleton />}

      {query.isError &&
        (isUnauthorized(query.error) ? (
          <SignInPrompt
            title="Sign in to open this result"
            message="This result is saved to an account. Sign in to open it."
          />
        ) : (
          <Card>
            <ErrorNotice title="Could not open this result" message={query.error.message} />
          </Card>
        ))}

      {query.isSuccess && <SavedReading key={query.data.id} recognition={query.data} word={word} />}
    </>
  )
}

function SavedReading({ recognition, word }: { recognition: Recognition; word: number | null }) {
  const selection = useWordSelection(recognition, recognition.predictions.length, word)
  const [failed, setFailed] = useState(false)
  const image = recognitionImageUrl(recognition.id)

  return (
    <div className="grid grid-cols-1 items-start gap-8 lg:grid-cols-[minmax(0,7fr)_minmax(0,5fr)]">
      <div className="space-y-8">
        <div className="grid min-h-72 place-items-center overflow-hidden rounded-2xl bg-card p-4">
          {failed ? (
            <p className="max-w-xs p-6 text-center text-sm text-muted-foreground">
              This browser can&apos;t show this image (TIFF usually).
            </p>
          ) : (
            <PageScan
              image={image}
              alt={`Saved page ${recognition.filename}`}
              words={recognition.predictions}
              selection={selection}
              onError={() => setFailed(true)}
            />
          )}
        </div>
        <Transcript
          words={recognition.predictions}
          selection={selection}
          recognitionId={recognition.id}
        />
      </div>
      <Card className="lg:sticky lg:top-8">
        <RecognitionResult
          recognition={recognition}
          selection={selection}
          image={failed ? undefined : image}
          savedId={recognition.id}
        />
      </Card>
    </div>
  )
}

function SavedRecognitionSkeleton() {
  return (
    <div
      aria-hidden
      className="grid grid-cols-1 items-start gap-8 lg:grid-cols-[minmax(0,7fr)_minmax(0,5fr)]"
    >
      <div className="space-y-8">
        <Skeleton className="h-[60vh] rounded-2xl" />
        <Skeleton className="h-64 rounded-2xl" />
      </div>
      <Card className="space-y-6">
        <Skeleton className="h-4 w-16" />
        <Skeleton className="aspect-[3/1] w-full rounded-2xl" />
        <Skeleton className="h-9 w-40" />
        <Skeleton className="h-36 w-full rounded-xl" />
      </Card>
    </div>
  )
}
