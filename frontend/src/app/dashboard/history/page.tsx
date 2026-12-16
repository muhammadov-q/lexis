import type { Metadata } from 'next'
import { PageHeader } from '@/components/page-header'
import { HistoryList } from '@/components/history/history-list'

export const metadata: Metadata = { title: 'History' }

export default function HistoryPage() {
  return (
    <>
      <PageHeader title="History" description="Pages you read before, newest first." />

      <HistoryList />
    </>
  )
}
