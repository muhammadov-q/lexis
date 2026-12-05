import { expect, test } from '@playwright/test'

const PAGE_PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==',
  'base64'
)

test('corrects a misread line and keeps the correction in the history', async ({ page }) => {
  await page.goto('/dashboard')
  await page.getByLabel('Page image').setInputFiles({
    name: `correct-${Date.now()}.png`,
    mimeType: 'image/png',
    buffer: PAGE_PNG,
  })
  await page.getByLabel('Model').click()
  await page.getByRole('option', { name: /Sample page/ }).click()
  await page.getByRole('button', { name: 'Recognize page' }).click()

  const transcript = page.getByRole('region', { name: 'Transcript' })
  await transcript.getByRole('button', { name: 'Correct line 1', exact: true }).click()
  const line = transcript.getByRole('textbox', { name: 'Line 1' })
  await line.fill('λόγος ἐστί')
  await transcript.getByRole('button', { name: 'Save line' }).click()

  await expect(line).toBeHidden()
  const firstLine = transcript.getByRole('listitem').first()
  await expect(firstLine.getByRole('button', { name: 'λόγος' })).toBeVisible()
  await expect(firstLine.getByRole('button', { name: 'ἐστί' })).toBeVisible()
  await expect(transcript).toContainText('2 corrected by you')

  await page.getByRole('link', { name: 'history', exact: true }).click()
  await expect(page).toHaveURL(/\/dashboard\/history\/\d+$/)
  const saved = page.getByRole('region', { name: 'Transcript' })
  await saved.getByRole('button', { name: 'λόγος' }).click()
  await expect(page.getByRole('region', { name: 'Selected word' })).toContainText(
    'Corrected by you'
  )
})
