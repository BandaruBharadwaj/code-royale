import { copyFileSync, readFileSync } from 'node:fs'

const ADDRESS = 'https://bandarubharadwaj.github.io'
const FOLDER = '/code-royale/'

/** What links to the demo show in chats and on social networks. */
const PREVIEW = {
  'og:type': 'website',
  'og:title': 'Code Royale: recorded demo',
  'og:description': 'Watch a real 1v1 Java coding battle in less than a minute. Same question, same clock, one winner.',
  'og:url': ADDRESS + FOLDER,
  'og:image': `${ADDRESS + FOLDER}preview.png`,
}

/** The settings for "vite --mode demo": the website with a recording in place of the server. */
export const demo = {
  base: FOLDER,
  outDir: 'dist-demo',
  plugin: {
    name: 'code-royale-demo',
    transformIndexHtml: {
      order: 'pre',
      handler: (html) => ({
        html: html.replace('/src/main.jsx', '/src/demo/main.jsx'),
        tags: Object.entries(PREVIEW).map(([property, content]) => ({ tag: 'meta', attrs: { property, content } })),
      }),
    },
    generateBundle() {
      const source = readFileSync(new URL('../docs/images/battle.png', import.meta.url))
      this.emitFile({ type: 'asset', fileName: 'preview.png', source })
    },
    // GitHub Pages shows this file for every address without a file, for example /arena
    writeBundle({ dir }) {
      copyFileSync(`${dir}/index.html`, `${dir}/404.html`)
    },
  },
}
