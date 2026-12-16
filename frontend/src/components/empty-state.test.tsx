import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { EmptyState, SignInPrompt } from './empty-state'

describe('EmptyState', () => {
  it('says what is missing and links to the next step', () => {
    render(
      <EmptyState
        title="No results yet"
        message="Read a page and its result is saved here."
        action={{ href: '/dashboard', label: 'Read a page' }}
      />
    )

    expect(screen.getByText('No results yet')).toBeInTheDocument()
    expect(screen.getByText('Read a page and its result is saved here.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Read a page' })).toHaveAttribute('href', '/dashboard')
  })
})

describe('SignInPrompt', () => {
  it('links a guest to the sign-in page', () => {
    render(<SignInPrompt title="Sign in to view your history" message="Results are saved." />)

    expect(screen.getByText('Sign in to view your history')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/sign-in')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})
