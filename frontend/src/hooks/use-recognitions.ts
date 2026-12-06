'use client'

import {
  keepPreviousData,
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import type { User } from '@/lib/api/auth'
import { ApiError } from '@/lib/api/client'
import { predictPage, type Prediction } from '@/lib/api/predict'
import {
  correctLine,
  getRecognition,
  listRecognitions,
  recognizePage,
  searchRecognitions,
  type Recognition,
} from '@/lib/api/recognitions'
import { CURRENT_USER_KEY } from './use-auth'
import { VOCABULARY_KEY } from './use-vocabulary'

export const RECOGNITIONS_KEY = ['recognitions'] as const

const recognitionKey = (id: number | undefined) => [...RECOGNITIONS_KEY, id] as const

export interface RecognizeResult {
  recognition: Prediction
  durationMs: number
  savedId?: number
}

export function useRecognize() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationKey: ['recognize'],
    mutationFn: async ({
      file,
      model,
      signal,
    }: {
      file: File
      model?: string
      signal?: AbortSignal
    }): Promise<RecognizeResult> => {
      const startedAt = performance.now()

      if (queryClient.getQueryData<User | null>(CURRENT_USER_KEY) !== null) {
        try {
          const recognition = await recognizePage(file, { model, signal })
          queryClient.setQueryData(recognitionKey(recognition.id), recognition)
          return { recognition, savedId: recognition.id, durationMs: performance.now() - startedAt }
        } catch (error) {
          if (!(error instanceof ApiError) || error.status !== 401) throw error
          await queryClient.cancelQueries({ queryKey: CURRENT_USER_KEY })
          queryClient.setQueryData(CURRENT_USER_KEY, null)
        }
      }

      const recognition = await predictPage(file, { model, signal })
      return { recognition, durationMs: performance.now() - startedAt }
    },
    onSuccess: (result) => {
      if (result.savedId !== undefined) {
        void queryClient.invalidateQueries({ queryKey: RECOGNITIONS_KEY })
      }
    },
  })
}

export function useRecognitions() {
  return useQuery({
    queryKey: RECOGNITIONS_KEY,
    queryFn: ({ signal }) => listRecognitions(signal),
    retry: false,
  })
}

export function useRecognitionSearch(query: string) {
  return useQuery({
    queryKey: [...RECOGNITIONS_KEY, 'search', query],
    queryFn: ({ signal }) => searchRecognitions(query, signal),
    enabled: query !== '',
    placeholderData: keepPreviousData,
    gcTime: 0,
    retry: false,
  })
}

export function useRecognition(id: number) {
  return useQuery({
    queryKey: recognitionKey(id),
    queryFn: ({ signal }) => getRecognition(id, signal),
    retry: false,
  })
}

export function useSavedRecognition(id: number | undefined) {
  return useQuery<Recognition>({ queryKey: recognitionKey(id), queryFn: skipToken })
}

export function useCorrectLine(id: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ line, text }: { line: number; text: string }) => correctLine(id, line, text),
    onSuccess: (recognition) => {
      queryClient.setQueryData(recognitionKey(id), recognition)
      queryClient.setQueryData<Recognition[]>(RECOGNITIONS_KEY, (history) =>
        history?.map((saved) => (saved.id === id ? recognition : saved))
      )
      void queryClient.invalidateQueries({ queryKey: VOCABULARY_KEY })
    },
  })
}
