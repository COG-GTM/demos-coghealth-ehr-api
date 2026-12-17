import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'
import { completeSignInIfRedirected } from './api/auth'

completeSignInIfRedirected()
  .catch((error) => console.error('OIDC sign-in callback failed', error))
  .finally(() => {
    createRoot(document.getElementById('root')!).render(
      <StrictMode>
        <App />
      </StrictMode>,
    )
  })
