import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

configure({ asyncUtilTimeout: 8_000 })

vi.stubGlobal('matchMedia', (media: string) => ({
  matches: false, media, addEventListener() {}, removeEventListener() {},
}))
window.scrollTo = vi.fn()
if (!HTMLDialogElement.prototype.showModal) {
  HTMLDialogElement.prototype.showModal = function () { this.open = true }
  HTMLDialogElement.prototype.close = function () { this.open = false }
}

afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
})
