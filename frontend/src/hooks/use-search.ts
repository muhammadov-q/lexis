'use client'

import { useRef, useState } from 'react'
import { useDebouncedValue } from './use-debounced-value'

const SEARCH_DELAY_MS = 250

export function useSearch() {
  const [query, setQuery] = useState('')
  const trimmed = query.trim()
  const typed = useDebouncedValue(trimmed, trimmed ? SEARCH_DELAY_MS : 0)
  const inputRef = useRef<HTMLInputElement>(null)

  function clear() {
    setQuery('')
    inputRef.current?.focus()
  }

  return { query, setQuery, term: trimmed ? typed : '', inputRef, clear }
}
