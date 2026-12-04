import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { VocabularyWord } from '@/lib/api/vocabulary'
import { renderWithProviders } from '@/test/render'
import { makeVocabularyWord } from '@/test/vocabulary'
import { VocabularyList } from './vocabulary-list'

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubFetch(response: Response) {
  const fetch = vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetch)
  return fetch
}

describe('VocabularyList', () => {
  it('lists your words with their translation and page', async () => {
    stubFetch(
      Response.json([
        makeVocabularyWord({ id: 2 }),
        makeVocabularyWord({
          id: 1,
          word: 'καὶ',
          gloss: null,
          source: { recognition_id: 7, filename: '', line: 4, word_index: 9 },
        }),
      ])
    )
    renderWithProviders(<VocabularyList />)

    const list = await screen.findByRole('list', { name: 'Saved words' })
    const [first, second] = within(list).getAllByRole('link')
    expect(first).toHaveAttribute('href', '/dashboard/vocabulary/2')
    expect(first).toHaveTextContent('Φύσις')
    expect(first).toHaveTextContent('folio-1r.png, line 1')
    expect(first).toHaveTextContent('nature')
    expect(second).toHaveTextContent('Untitled page, line 5')
    expect(second).toHaveTextContent('No translation')
    expect(screen.getByText('2 words')).toBeInTheDocument()
    expect(screen.getByText('Machine translations')).toBeInTheDocument()
  })

  describe('search', () => {
    const physis = makeVocabularyWord({ id: 1 })
    const esti = makeVocabularyWord({
      id: 2,
      word: 'ἐστί',
      gloss: { lemma: 'εἰμί', translation: 'is', definition: 'verb: to be' },
    })

    function stubSearch(results: Record<string, VocabularyWord[] | Response>) {
      const fetch = vi.fn((url: string) => {
        const query = new URL(url, 'http://localhost').searchParams.get('q')
        if (query === null) return Promise.resolve(Response.json([physis, esti]))
        const result = results[query] ?? []
        return Promise.resolve(result instanceof Response ? result : Response.json(result))
      })
      vi.stubGlobal('fetch', fetch)
      return fetch
    }

    async function renderAndSearch(query: string) {
      const user = userEvent.setup()
      renderWithProviders(<VocabularyList />)
      const search = await screen.findByRole('searchbox', { name: 'Search your words' })
      await user.type(search, query)
      return { user, search }
    }

    it('asks the backend once you stop typing and lists what it found', async () => {
      const fetch = stubSearch({ εστι: [esti] })
      await renderAndSearch('εστι')

      expect(await screen.findByText('1 of 2 words')).toBeInTheDocument()
      const list = screen.getByRole('list', { name: 'Saved words' })
      expect(within(list).getAllByRole('link')).toHaveLength(1)
      expect(within(list).getByRole('link')).toHaveTextContent('ἐστί')
      const searches = fetch.mock.calls.map(([url]) => url).filter((url) => url.includes('?q='))
      expect(searches).toEqual([`/api/vocabulary?q=${encodeURIComponent('εστι')}`])
    })

    it('says when nothing matches and offers to clear the search', async () => {
      stubSearch({})
      const { user, search } = await renderAndSearch('λογος')

      expect(await screen.findByText('No words match “λογος”')).toBeInTheDocument()
      expect(screen.queryByRole('list', { name: 'Saved words' })).not.toBeInTheDocument()
      expect(screen.getByRole('status')).toHaveTextContent('0 of 2 words')

      await user.click(screen.getByRole('button', { name: 'Clear search' }))

      expect(search).toHaveValue('')
      expect(search).toHaveFocus()
      const list = screen.getByRole('list', { name: 'Saved words' })
      expect(within(list).getAllByRole('link')).toHaveLength(2)
      expect(screen.getByRole('status')).toHaveTextContent('2 words')
    })

    it('clears the search from the search bar', async () => {
      stubSearch({ nature: [physis] })
      const { user, search } = await renderAndSearch('nature')
      expect(await screen.findByText('1 of 2 words')).toBeInTheDocument()

      await user.click(screen.getByRole('button', { name: 'Clear' }))

      expect(search).toHaveValue('')
      expect(search).toHaveFocus()
      expect(screen.getByRole('status')).toHaveTextContent('2 words')
      expect(screen.queryByRole('button', { name: 'Clear' })).not.toBeInTheDocument()
    })

    it('does not bring back the last search after clearing it', async () => {
      const fetch = stubSearch({ εστι: [esti] })
      const { user, search } = await renderAndSearch('εστι')
      expect(await screen.findByText('1 of 2 words')).toBeInTheDocument()

      await user.click(screen.getByRole('button', { name: 'Clear' }))
      await user.type(search, 'x')

      expect(await screen.findByText('No words match “x”')).toBeInTheDocument()
      const searches = fetch.mock.calls.map(([url]) => url).filter((url) => url.includes('?q='))
      expect(searches).toEqual([
        `/api/vocabulary?q=${encodeURIComponent('εστι')}`,
        '/api/vocabulary?q=x',
      ])
    })

    it('says why the search failed', async () => {
      stubSearch({
        εστι: Response.json({ detail: 'The backend is not reachable.' }, { status: 502 }),
      })
      await renderAndSearch('εστι')

      const alert = await screen.findByRole('alert')
      expect(alert).toHaveTextContent('Could not search your vocabulary')
      expect(alert).toHaveTextContent('The backend is not reachable.')
    })
  })

  it('points to the history when there are no words yet', async () => {
    stubFetch(Response.json([]))
    renderWithProviders(<VocabularyList />)

    expect(await screen.findByText('No words yet')).toBeInTheDocument()
    expect(screen.queryByRole('searchbox')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Open history' })).toHaveAttribute(
      'href',
      '/dashboard/history'
    )
  })

  it('asks a guest to sign in', async () => {
    stubFetch(Response.json({ detail: 'Sign in to continue.' }, { status: 401 }))
    renderWithProviders(<VocabularyList />)

    expect(await screen.findByText('Sign in to keep a vocabulary')).toBeInTheDocument()
    expect(screen.getByText(/Save words from the pages you read/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/sign-in')
  })

  it('says why the list could not load', async () => {
    stubFetch(Response.json({ detail: 'Database is locked' }, { status: 500 }))
    renderWithProviders(<VocabularyList />)

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Could not load your vocabulary')
    expect(alert).toHaveTextContent('Database is locked')
  })
})
