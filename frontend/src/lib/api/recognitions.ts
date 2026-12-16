import { API_URL, apiRequest } from './client'
import type { paths } from './schema'

type CreateOperation = paths['/recognitions']['post']
type ListOperation = paths['/recognitions']['get']
type SearchParams = Required<NonNullable<ListOperation['parameters']['query']>>
type RecognitionForm = NonNullable<CreateOperation['requestBody']>['content']['multipart/form-data']
type CorrectOperation = paths['/recognitions/{recognition_id}/lines/{line}']['put']
type LineCorrection = CorrectOperation['requestBody']['content']['application/json']

export type Recognition = CreateOperation['responses'][201]['content']['application/json']
export type HistoryItem = ListOperation['responses'][200]['content']['application/json'][number]

const IMAGE_FIELD: keyof RecognitionForm = 'image'
const MODEL_FIELD: keyof RecognitionForm = 'model'

export function recognizePage(
  file: File,
  { model, signal }: { model?: string; signal?: AbortSignal } = {}
): Promise<Recognition> {
  const body = new FormData()
  body.append(IMAGE_FIELD, file)
  if (model) body.append(MODEL_FIELD, model)
  return apiRequest<Recognition>('/recognitions', {
    method: 'POST',
    body,
    signal,
    fallback: 'The model could not read this image.',
  })
}

export function listRecognitions(signal?: AbortSignal): Promise<HistoryItem[]> {
  return apiRequest<HistoryItem[]>('/recognitions', {
    signal,
    fallback: 'Could not load your history.',
  })
}

export function searchRecognitions(query: string, signal?: AbortSignal): Promise<HistoryItem[]> {
  const params: SearchParams = { q: query }
  return apiRequest<HistoryItem[]>(`/recognitions?${new URLSearchParams(params)}`, {
    signal,
    fallback: 'Could not search your history.',
  })
}

export function getRecognition(id: number, signal?: AbortSignal): Promise<Recognition> {
  return apiRequest<Recognition>(`/recognitions/${id}`, {
    signal,
    fallback: 'Could not load this result.',
  })
}

export function correctLine(id: number, line: number, text: string): Promise<Recognition> {
  const body: LineCorrection = { text }
  return apiRequest<Recognition>(`/recognitions/${id}/lines/${line}`, {
    method: 'PUT',
    body,
    fallback: 'Could not save the line.',
  })
}

export function recognitionImageUrl(id: number): string {
  return `${API_URL}/recognitions/${id}/image`
}
