'use client'

import { SearchIcon, XIcon } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

interface SearchInputProps extends Omit<
  React.ComponentProps<'input'>,
  'type' | 'value' | 'onChange'
> {
  value: string
  onValueChange: (value: string) => void
  onClear: () => void
}

export function SearchInput({ value, onValueChange, onClear, ...props }: SearchInputProps) {
  return (
    <div className="relative">
      <SearchIcon
        aria-hidden
        className="pointer-events-none absolute top-1/2 left-4 size-4 -translate-y-1/2 text-muted-foreground"
      />
      <Input
        {...props}
        type="search"
        value={value}
        onChange={(event) => onValueChange(event.target.value)}
        autoComplete="off"
        spellCheck={false}
        className="pr-12 pl-11 [&::-webkit-search-cancel-button]:appearance-none"
      />
      {value && (
        <Button
          variant="ghost"
          size="icon"
          aria-label="Clear"
          onClick={onClear}
          className="absolute top-1/2 right-1 size-9 -translate-y-1/2"
        >
          <XIcon />
        </Button>
      )}
    </div>
  )
}
