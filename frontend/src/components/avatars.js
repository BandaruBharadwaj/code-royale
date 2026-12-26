/**
 * The keys are the ones the backend knows, which also sets the prices. Each path is drawn on a 48 × 48
 * grid, in the colour --avatar-<key> from tokens.css.
 */
export const AVATARS = {
  bolt: { label: 'Bolt', path: 'M27 7 12 27h10l-3 14 17-21H25z' },
  crown: { label: 'Crown', path: 'M8 15l9 8 7-13 7 13 9-8-4 20H12zM12 37h24v4H12z' },
  shield: { label: 'Shield', path: 'M24 6l15 6v11c0 9-6 15-15 19C15 38 9 32 9 23V12zM24 12v23c6-3 9-7 9-12v-7z' },
  flame: { label: 'Flame', path: 'M25 5c1 8 12 12 12 24a13 13 0 0 1-26 0c0-6 3-10 6-13 0 4 2 6 4 7 1-7-1-12 4-18z' },
  star: { label: 'Star', path: 'M24 6l5 12 13 1-10 8 3 13-11-7-11 7 3-13-10-8 13-1z' },
  gem: { label: 'Gem', path: 'M14 9h20l8 11-18 21L6 20zM16 20l8 14 8-14z' },
  ghost: {
    label: 'Ghost',
    path: 'M24 6a14 14 0 0 1 14 14v22l-5-4-4 4-5-4-5 4-4-4-5 4V20A14 14 0 0 1 24 6zM18 18a3 4 0 1 0 0 8 3 4 0 1 0 0-8zM30 18a3 4 0 1 0 0 8 3 4 0 1 0 0-8z',
  },
  rocket: {
    label: 'Rocket',
    path: 'M24 4c7 6 9 13 9 20l6 7v7l-8-4H17l-8 4v-7l6-7c0-7 2-14 9-20zM24 15a4 4 0 1 0 0 8 4 4 0 1 0 0-8zM20 36h8l-4 9z',
  },
  planet: {
    label: 'Planet',
    path: 'M24 12a12 12 0 0 1 11 7c6-2 10-2 11 0 1 3-6 8-13 11a12 12 0 0 1-20-1c-6 2-10 2-11 0-1-3 5-7 11-10a12 12 0 0 1 11-7zM36 23l3-1-3 2zM12 25l-3 2 3-1z',
  },
  robot: {
    label: 'Robot',
    path: 'M22 5h4v6h11v24H11V11h11zM6 18h3v10H6zM39 18h3v10h-3zM16 17h6v6h-6zM26 17h6v6h-6zM17 27h14v3H17zM16 37h16v5H16z',
  },
  castle: {
    label: 'Castle',
    path: 'M7 8h6v5h5V8h12v5h5V8h6v14h-3v20h-9V32a5 5 0 0 0-10 0v10h-9V22H7zM21 18h6v6h-6z',
  },
  dragon: {
    label: 'Dragon',
    path: 'M8 6l9 6h12l12 9v9l-9 2-6-2 3 6-4 7H10c6-5 7-9 4-14L7 25l5-6zM26 17l6 3-6 2z',
  },
}
