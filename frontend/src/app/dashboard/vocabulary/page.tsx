import type { Metadata } from 'next'
import { PageHeader } from '@/components/page-header'
import { VocabularyList } from '@/components/vocabulary/vocabulary-list'

export const metadata: Metadata = { title: 'Vocabulary' }

export default function VocabularyPage() {
  return (
    <>
      <PageHeader title="Vocabulary" description="Words you saved, newest first." />

      <VocabularyList />
    </>
  )
}
