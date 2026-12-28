/** The ranks from the lowest to the highest. */
export const RANKS = {
  ROOKIE_CODER: 'Rookie Coder',
  APPRENTICE: 'Apprentice',
  HACKER: 'Hacker',
  CODE_MASTER: 'Code Master',
  LEGEND: 'Legend',
}

const NUMBER = new Intl.NumberFormat('en')

export const formatNumber = (number) => NUMBER.format(number)

export const count = (number, thing) => `${formatNumber(number)} ${thing}${number === 1 ? '' : 's'}`

/** Where a part of a reward comes from. */
export function describeSource({ source, name }) {
  switch (source) {
    case 'BATTLE':
      return 'Battle'
    case 'PRACTICE':
      // In the result of a battle everybody knows which question it is
      return name ? `First solution of “${name}”` : 'First solution of this question'
    case 'DAILY':
      return 'Daily bonus'
    default:
      return `Achievement: ${name}`
  }
}
