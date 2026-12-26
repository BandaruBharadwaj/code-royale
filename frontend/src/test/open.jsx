import { render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'

import App from '../App.jsx'

function Address() {
  const { pathname, search } = useLocation()
  return (
    <p data-testid="address" data-search={search}>
      {pathname}
    </p>
  )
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

/** What stands behind the path, for example ?edit */
export const currentSearch = () => screen.getByTestId('address').dataset.search
