import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InternalAxiosRequestConfig } from 'axios'
import { AxiosHeaders } from 'axios'

const getUser = vi.fn()
const removeUser = vi.fn()
const signinRedirect = vi.fn()

vi.mock('oidc-client-ts', () => ({
  UserManager: vi.fn(() => ({ getUser, removeUser, signinRedirect })),
  WebStorageStateStore: vi.fn(),
}))

type Handler<T> = { fulfilled: (v: T) => unknown; rejected: (e: unknown) => unknown }

async function loadClient() {
  vi.resetModules()
  vi.stubEnv('VITE_OIDC_ISSUER', 'https://idp.example.test/realms/coghealth')
  vi.stubEnv('VITE_OIDC_CLIENT_ID', 'coghealth-web')
  const { apiClient } = await import('../client')
  const request = (apiClient.interceptors.request as unknown as { handlers: Handler<InternalAxiosRequestConfig>[] }).handlers[0]
  const response = (apiClient.interceptors.response as unknown as { handlers: Handler<unknown>[] }).handlers[0]
  return { request, response }
}

const config = () => ({ headers: new AxiosHeaders() }) as InternalAxiosRequestConfig

describe('apiClient OIDC auth', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
  })

  it('sends the OIDC access token as a bearer token', async () => {
    getUser.mockResolvedValue({ access_token: 'oidc-access-token', expired: false })
    const { request } = await loadClient()
    const result = (await request.fulfilled(config())) as InternalAxiosRequestConfig
    expect(result.headers.Authorization).toBe('Bearer oidc-access-token')
  })

  it('ignores legacy localStorage tokens and expired OIDC sessions', async () => {
    localStorage.setItem('auth_token', 'legacy-token')
    getUser.mockResolvedValue({ access_token: 'stale', expired: true })
    const { request } = await loadClient()
    const result = (await request.fulfilled(config())) as InternalAxiosRequestConfig
    expect(result.headers.Authorization).toBeUndefined()
  })

  it('restarts the OIDC sign-in on 401', async () => {
    const { response } = await loadClient()
    const error = { response: { status: 401 } }
    await expect(response.rejected(error)).rejects.toBe(error)
    expect(removeUser).toHaveBeenCalled()
    expect(signinRedirect).toHaveBeenCalled()
  })
})
