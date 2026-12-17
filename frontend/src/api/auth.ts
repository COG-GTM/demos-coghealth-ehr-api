import { UserManager, WebStorageStateStore } from 'oidc-client-ts';

const issuer = import.meta.env.VITE_OIDC_ISSUER;
const clientId = import.meta.env.VITE_OIDC_CLIENT_ID;

// Public SPA client: authorization code + PKCE, so no client secret ships to the browser.
export const userManager =
  issuer && clientId
    ? new UserManager({
        authority: issuer,
        client_id: clientId,
        redirect_uri: `${window.location.origin}/`,
        post_logout_redirect_uri: `${window.location.origin}/`,
        response_type: 'code',
        scope: import.meta.env.VITE_OIDC_SCOPE || 'openid',
        userStore: new WebStorageStateStore({ store: window.sessionStorage }),
      })
    : null;

export async function getAccessToken(): Promise<string | null> {
  const user = await userManager?.getUser();
  return user && !user.expired ? user.access_token : null;
}

export async function completeSignInIfRedirected(): Promise<void> {
  const params = new URLSearchParams(window.location.search);
  if (!userManager || !params.has('code') || !params.has('state')) return;
  await userManager.signinRedirectCallback();
  window.history.replaceState({}, document.title, window.location.pathname);
}
