import { render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'

import App from '../App.jsx'

function Address() {
  return <p data-testid="address">{useLocation().pathname}</p>
}

/** Opens the whole website at an address. */
export function open(path) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
      <Address />
    </MemoryRouter>,
  )
}

export const currentPath = () => screen.getByTestId('address').textContent
