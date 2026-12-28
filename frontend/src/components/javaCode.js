/** Comments, texts, numbers and words of Java. Everything else keeps the normal colour. */
const TOKENS = new RegExp(
  [
    String.raw`(?<comment>\/\/[^\n]*|\/\*[\s\S]*?(?:\*\/|$))`,
    String.raw`(?<string>"""[\s\S]*?(?:"""|$)|"(?:\\.|[^"\\\n])*"?|'(?:\\.|[^'\\\n])*'?)`,
    String.raw`(?<number>\b\d[\w.]*)`,
    String.raw`(?<word>[\p{L}_$][\p{L}\p{N}_$]*)`,
  ].join('|'),
  'gu',
)

const KEYWORDS = new Set(
  `abstract assert boolean break byte case catch char class const continue default do double else enum extends false
  final finally float for if implements import instanceof int interface long native new null package private protected
  public record return sealed short static strictfp super switch synchronized this throw throws transient true try var
  void volatile while yield`.split(/\s+/),
)

/**
 * Splits code into lines, and every line into parts { text, kind }. The kind is "comment", "string", "number",
 * "keyword" or null.
 */
export function readJava(code) {
  const lines = [[]]

  // Comments and text blocks can go over several lines
  function add(text, kind) {
    text.split('\n').forEach((part, index) => {
      if (index > 0) lines.push([])
      if (part) lines.at(-1).push({ text: part, kind })
    })
  }

  let end = 0
  for (const match of code.matchAll(TOKENS)) {
    add(code.slice(end, match.index), null)
    add(match[0], kindOf(match.groups))
    end = match.index + match[0].length
  }
  add(code.slice(end), null)
  return lines
}

function kindOf({ comment, string, number, word }) {
  if (comment) return 'comment'
  if (string) return 'string'
  if (number) return 'number'
  return KEYWORDS.has(word) ? 'keyword' : null
}

/** Comparing takes lines × lines steps. Above this, the page would stop for a moment. */
const MOST_STEPS = 1_000_000

/**
 * The numbers of the lines in `after` that are not in `before`, starting with 0. It looks for the longest list of
 * lines that both have in the same order. All others are new.
 */
export function findNewLines(before, after) {
  const old = before.split('\n')
  const lines = after.split('\n')
  let start = 0
  while (start < old.length && start < lines.length && old[start] === lines[start]) start++
  let end = 0
  while (end < Math.min(old.length, lines.length) - start && old.at(-1 - end) === lines.at(-1 - end)) end++

  const a = old.slice(start, old.length - end)
  const b = lines.slice(start, lines.length - end)
  if (a.length * b.length > MOST_STEPS) return new Set(b.map((_, index) => start + index))

  // common[i][j] is how many lines a from i and b from j have in common
  const common = Array.from({ length: a.length + 1 }, () => new Uint32Array(b.length + 1))
  for (let i = a.length - 1; i >= 0; i--) {
    for (let j = b.length - 1; j >= 0; j--) {
      common[i][j] = a[i] === b[j] ? common[i + 1][j + 1] + 1 : Math.max(common[i + 1][j], common[i][j + 1])
    }
  }
  const found = new Set()
  let i = 0
  for (let j = 0; j < b.length; ) {
    if (i < a.length && a[i] === b[j]) {
      i++
      j++
    } else if (i < a.length && common[i + 1][j] >= common[i][j + 1]) {
      i++
    } else {
      found.add(start + j)
      j++
    }
  }
  return found
}
