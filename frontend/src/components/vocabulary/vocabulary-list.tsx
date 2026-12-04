'use client'

import Link from 'next/link'
import { useRef, useState } from 'react'
import { EmptyState, SignInPrompt } from '@/components/empty-state'
import { ErrorNotice } from '@/components/error-notice'
import { SearchInput } from '@/components/search-input'
import { Annotation } from '@/components/ui/annotation'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Chip } from '@/components/ui/chip'
import { Skeleton } from '@/components/ui/skeleton'
import { useDebouncedValue } from '@/hooks/use-debounced-value'
import { useVocabulary, useVocabularySearch } from '@/hooks/use-vocabulary'
import { isUnauthorized } from '@/lib/api/client'
import type { VocabularyWord } from '@/lib/api/vocabulary'

const SEARCH_DELAY_MS = 250

export function VocabularyList() {
  const vocabulary = useVocabulary()
  const [query, setQuery] = useState('')
  const trimmed = query.trim()
  const typed = useDebouncedValue(trimmed, trimmed ? SEARCH_DELAY_MS : 0)
  const term = trimmed ? typed : ''
  const search = useVocabularySearch(term)
  const searchRef = useRef<HTMLInputElement>(null)

  if (vocabulary.isPending) return <VocabularySkeleton />

  if (isUnauthorized(vocabulary.error)) {
    return (
      <SignInPrompt
        title="Sign in to keep a vocabulary"
        message="Save words from the pages you read, with your own notes. You need an account for that."
      />
    )
  }

  if (vocabulary.isError) {
    return (
      <Card>
        <ErrorNotice title="Could not load your vocabulary" message={vocabulary.error.message} />
      </Card>
    )
  }

  if (vocabulary.data.length === 0) {
    return (
      <EmptyState
        title="No words yet"
        message="Save words from the pages you read."
        action={{ href: '/dashboard/history', label: 'Open history' }}
      />
    )
  }

  const total = vocabulary.data.length
  const found = term ? search.data : undefined
  const words = found ?? vocabulary.data

  function clearSearch() {
    setQuery('')
    searchRef.current?.focus()
  }

  return (
    <Card className="space-y-6">
      <SearchInput
        ref={searchRef}
        aria-label="Search your words"
        placeholder="Word, translation or note"
        value={query}
        onValueChange={setQuery}
        onClear={clearSearch}
      />

      <div className="flex flex-wrap items-center justify-between gap-3">
        <p role="status" className="font-medium">
          {found && `${found.length} of `}
          {total} {total === 1 ? 'word' : 'words'}
        </p>
        <Chip>Machine translations</Chip>
      </div>

      {term && search.isError ? (
        <ErrorNotice title="Could not search your vocabulary" message={search.error.message} />
      ) : words.length === 0 ? (
        <div className="space-y-4 rounded-xl bg-muted p-5">
          <div className="space-y-1">
            <p className="font-medium break-words">No words match “{term}”</p>
            <p className="text-sm text-muted-foreground">
              Search looks at the word, its translation, its dictionary form and your note.
            </p>
          </div>
          <Button onClick={clearSearch}>Clear search</Button>
        </div>
      ) : (
        <ul aria-label="Saved words" className="space-y-2">
          {words.map((word) => (
            <li key={word.id}>
              <Link
                href={`/dashboard/vocabulary/${word.id}`}
                className="flex items-center justify-between gap-4 rounded-xl bg-muted px-4 py-3 outline-none hover:bg-muted/60 focus-visible:ring-2 focus-visible:ring-ring"
              >
                <span className="min-w-0 space-y-0.5">
                  <span className="block truncate font-greek text-lg font-medium">{word.word}</span>
                  <Annotation className="block truncate">{sourceOf(word)}</Annotation>
                </span>
                <span className="max-w-[50%] shrink-0 truncate text-right text-muted-foreground">
                  {word.gloss?.translation || 'No translation'}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

function sourceOf(word: VocabularyWord): string {
  return `${word.source.filename || 'Untitled page'}, line ${word.source.line + 1}`
}

function VocabularySkeleton() {
  return (
    <Card aria-hidden className="space-y-6">
      <Skeleton className="h-11 rounded-xl" />
      <div className="flex items-center justify-between">
        <Skeleton className="h-5 w-20" />
        <Skeleton className="h-6 w-40" />
      </div>
      <div className="space-y-2">
        {['w-28', 'w-36', 'w-24'].map((width) => (
          <div
            key={width}
            className="flex items-center justify-between rounded-xl bg-muted px-4 py-3"
          >
            <div className="space-y-2">
              <Skeleton className={`h-6 ${width}`} />
              <Skeleton className="h-3 w-32" />
            </div>
            <Skeleton className="h-4 w-20" />
          </div>
        ))}
      </div>
    </Card>
  )
}
