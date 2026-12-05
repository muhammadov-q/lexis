'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { useCorrectLine } from '@/hooks/use-recognitions'

interface LineEditorProps {
  recognitionId: number
  line: number
  text: string
  onDone: () => void
}

export function LineEditor({ recognitionId, line, text, onDone }: LineEditorProps) {
  const [draft, setDraft] = useState(text)
  const correct = useCorrectLine(recognitionId)
  const empty = draft.trim() === ''

  return (
    <form
      className="space-y-2"
      onSubmit={(event) => {
        event.preventDefault()
        if (draft.trim() === text) onDone()
        else correct.mutate({ line, text: draft }, { onSuccess: onDone })
      }}
    >
      <Input
        autoFocus
        aria-label={`Line ${line + 1}`}
        value={draft}
        spellCheck={false}
        disabled={correct.isPending}
        className="font-greek text-base md:text-base"
        onChange={(event) => setDraft(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === 'Escape') onDone()
        }}
      />
      <div className="flex items-center gap-2">
        <Button type="submit" size="sm" disabled={correct.isPending || empty}>
          {correct.isPending ? 'Saving…' : 'Save line'}
        </Button>
        <Button type="button" variant="ghost" size="sm" onClick={onDone}>
          Cancel
        </Button>
      </div>
      {correct.error && (
        <p role="alert" className="text-sm text-foreground">
          {correct.error.message}
        </p>
      )}
    </form>
  )
}
