import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { makeRecognition } from '@/test/recognitions'
import { renderWithProviders } from '@/test/render'
import { HistoryList } from './history-list'

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubHistory(response: Response) {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response))
}

describe('HistoryList', () => {
  it('lists past results, each linking to the full result', async () => {
    stubHistory(
      Response.json([
        makeRecognition({ id: 2, filename: 'folio-2r.png' }),
        makeRecognition({ id: 1, filename: '', predictions: [] }),
      ])
    )
    renderWithProviders(<HistoryList />)

    const list = await screen.findByRole('list', { name: 'Past results' })
    const [newest, oldest] = within(list).getAllByRole('link')
    expect(newest).toHaveAttribute('href', '/dashboard/history/2')
    expect(newest).toHaveTextContent('folio-2r.png')
    expect(newest).toHaveTextContent('15 Oct 2026')
    expect(newest).toHaveTextContent('Φύσις ἐστί, ?')
    expect(oldest).toHaveAttribute('href', '/dashboard/history/1')
    expect(oldest).toHaveTextContent('Untitled page')
    expect(oldest).toHaveTextContent('No words')
    expect(screen.getByText('2 results')).toBeInTheDocument()
    expect(screen.getByText('Machine output')).toBeInTheDocument()
  })

  describe('search', () => {
    const folio = makeRecognition({ id: 2, filename: 'folio-2r.png' })
    const sample = makeRecognition({ id: 1, filename: 'sample.png' })

    async function renderAndSearch(query: string, found: unknown[]) {
      const fetch = vi.fn((url: string) =>
        Promise.resolve(Response.json(url.includes('?q=') ? found : [folio, sample]))
      )
      vi.stubGlobal('fetch', fetch)
      const user = userEvent.setup()
      renderWithProviders(<HistoryList />)
      const search = await screen.findByRole('searchbox', { name: 'Search your history' })
      await user.type(search, query)
      return { fetch, user, search }
    }

    it('asks the backend and lists what it found', async () => {
      const { fetch } = await renderAndSearch('φυσις', [folio])

      expect(await screen.findByText('1 of 2 results')).toBeInTheDocument()
      const list = screen.getByRole('list', { name: 'Past results' })
      expect(within(list).getByRole('link')).toHaveTextContent('folio-2r.png')
      expect(fetch).toHaveBeenLastCalledWith(
        `/api/recognitions?q=${encodeURIComponent('φυσις')}`,
        expect.anything()
      )
    })

    it('opens a result at the word that matched and marks it in the list', async () => {
      await renderAndSearch('εστι', [{ ...folio, matched_word: 1 }])

      const list = await screen.findByRole('list', { name: 'Past results' })
      await screen.findByText('1 of 2 results')
      const link = within(list).getByRole('link')
      expect(link).toHaveAttribute('href', '/dashboard/history/2?word=1')
      expect(within(link).getByText('ἐστί,', { selector: 'mark' })).toBeInTheDocument()
    })

    it('says when nothing matches and offers to clear the search', async () => {
      const { user, search } = await renderAndSearch('λογος', [])

      expect(await screen.findByText('No results match “λογος”')).toBeInTheDocument()
      await user.click(screen.getByRole('button', { name: 'Clear search' }))

      expect(search).toHaveValue('')
      expect(search).toHaveFocus()
      const list = screen.getByRole('list', { name: 'Past results' })
      expect(within(list).getAllByRole('link')).toHaveLength(2)
    })
  })

  it('shows placeholder rows while the history loads', () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => new Promise(() => {}))
    )
    const { container } = renderWithProviders(<HistoryList />)

    expect(container.querySelectorAll('[data-slot="skeleton"]').length).toBeGreaterThan(0)
    expect(screen.queryByRole('list')).not.toBeInTheDocument()
  })

  it('points to the Read page when there is nothing yet', async () => {
    stubHistory(Response.json([]))
    renderWithProviders(<HistoryList />)

    expect(await screen.findByText('No results yet')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Read a page' })).toHaveAttribute('href', '/dashboard')
  })

  it('says so when the history cannot load', async () => {
    stubHistory(Response.json({ detail: 'The backend is not reachable.' }, { status: 502 }))
    renderWithProviders(<HistoryList />)

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Could not load your history')
    expect(alert).toHaveTextContent('The backend is not reachable.')
  })

  it('shows a sign-in prompt when history returns 401', async () => {
    stubHistory(Response.json({ detail: 'Sign in to continue.' }, { status: 401 }))
    renderWithProviders(<HistoryList />)

    expect(await screen.findByText('Sign in to view your history')).toBeInTheDocument()

    expect(
      screen.getByText(
        'You can recognize images as a guest. Sign in to save future results and view your saved history.'
      )
    ).toBeInTheDocument()

    expect(screen.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/sign-in')

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Past results' })).not.toBeInTheDocument()
  })
})
