'use client'

import Link from 'next/link'
import { EmptyState, NoMatches, SignInPrompt } from '@/components/empty-state'
import { ErrorNotice } from '@/components/error-notice'
import { SearchInput } from '@/components/search-input'
import { Annotation } from '@/components/ui/annotation'
import { Card } from '@/components/ui/card'
import { Chip } from '@/components/ui/chip'
import { Skeleton } from '@/components/ui/skeleton'
import { useRecognitionSearch, useRecognitions } from '@/hooks/use-recognitions'
import { useSearch } from '@/hooks/use-search'
import { isUnauthorized } from '@/lib/api/client'
import { formatDateTime } from '@/lib/format'
import { readText, snippetAround, type Word } from '@/lib/words'

export function HistoryList() {
  const history = useRecognitions()
  const { query, setQuery, term, inputRef, clear } = useSearch()
  const results = useRecognitionSearch(term)

  if (history.isPending) return <HistorySkeleton />

  if (isUnauthorized(history.error)) {
    return (
      <SignInPrompt
        title="Sign in to view your history"
        message="You can recognize images as a guest. Sign in to save future results and view your saved history."
      />
    )
  }

  if (history.isError) {
    return (
      <Card>
        <ErrorNotice title="Could not load your history" message={history.error.message} />
      </Card>
    )
  }

  if (history.data.length === 0) {
    return (
      <EmptyState
        title="No results yet"
        message="Read a page and its result is saved here."
        action={{ href: '/dashboard', label: 'Read a page' }}
      />
    )
  }

  const total = history.data.length
  const found = term ? results.data : undefined
  const recognitions = found ?? history.data

  return (
    <Card className="space-y-6">
      <SearchInput
        ref={inputRef}
        aria-label="Search your history"
        placeholder="File name, word or translation"
        value={query}
        onValueChange={setQuery}
        onClear={clear}
      />

      <div className="flex flex-wrap items-center justify-between gap-3">
        <p role="status" className="font-medium">
          {found && `${found.length} of `}
          {total} {total === 1 ? 'result' : 'results'}
        </p>
        <Chip>Machine output</Chip>
      </div>

      {results.isError ? (
        <ErrorNotice title="Could not search your history" message={results.error.message} />
      ) : recognitions.length === 0 ? (
        <NoMatches
          title={`No results match “${term}”`}
          message="Search looks at the file name, the words read and their translations."
          onClear={clear}
        />
      ) : (
        <ul aria-label="Past results" className="space-y-2">
          {recognitions.map((recognition) => (
            <li key={recognition.id}>
              <Link
                href={
                  recognition.matched_word == null
                    ? `/dashboard/history/${recognition.id}`
                    : `/dashboard/history/${recognition.id}?word=${recognition.matched_word}`
                }
                className="flex items-center justify-between gap-4 rounded-xl bg-muted px-4 py-3 outline-none hover:bg-muted/60 focus-visible:ring-2 focus-visible:ring-ring"
              >
                <span className="min-w-0 space-y-0.5">
                  <span className="block truncate font-medium">
                    {recognition.filename || 'Untitled page'}
                  </span>
                  <Annotation className="block">
                    {formatDateTime(recognition.created_at)}
                  </Annotation>
                </span>
                <span className="max-w-[50%] shrink-0 truncate font-greek text-lg font-medium">
                  {recognition.matched_word == null ? (
                    readText(recognition.predictions) || 'No words'
                  ) : (
                    <MatchedWord words={recognition.predictions} index={recognition.matched_word} />
                  )}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

function MatchedWord({ words, index }: { words: Word[]; index: number }) {
  const { before, word, after } = snippetAround(words, index)

  return (
    <>
      {before && <span className="max-sm:hidden">{before} </span>}
      <mark className="rounded-md bg-primary px-1 text-primary-foreground">{word}</mark>
      {after && ` ${after}`}
    </>
  )
}

function HistorySkeleton() {
  return (
    <Card aria-hidden className="space-y-6">
      <Skeleton className="h-11 rounded-xl" />
      <div className="flex items-center justify-between">
        <Skeleton className="h-5 w-24" />
        <Skeleton className="h-6 w-28" />
      </div>
      <div className="space-y-2">
        {['w-40', 'w-32', 'w-48'].map((width) => (
          <div
            key={width}
            className="flex items-center justify-between rounded-xl bg-muted px-4 py-3"
          >
            <div className="space-y-2">
              <Skeleton className={`h-4 ${width}`} />
              <Skeleton className="h-3 w-28" />
            </div>
            <Skeleton className="h-6 w-16" />
          </div>
        ))}
      </div>
    </Card>
  )
}
