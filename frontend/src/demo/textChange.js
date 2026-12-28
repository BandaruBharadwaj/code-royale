/** The one place where two texts are different: at `offset`, `remove` letters make room for `insert`. */
export function findChange(from, to) {
  const shorter = Math.min(from.length, to.length)
  let offset = 0
  while (offset < shorter && from[offset] === to[offset]) offset++
  let same = 0
  while (same < shorter - offset && from.at(-1 - same) === to.at(-1 - same)) same++
  return { offset, remove: from.length - offset - same, insert: to.slice(offset, to.length - same) }
}

export const applyChange = (text, { offset, remove, insert }) =>
  text.slice(0, offset) + insert + text.slice(offset + remove)
