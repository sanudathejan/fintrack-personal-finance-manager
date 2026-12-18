const dateFormatter = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' })
const monthFormatter = new Intl.DateTimeFormat(undefined, { month: 'long', year: 'numeric', timeZone: 'UTC' })
const shortMonthFormatter = new Intl.DateTimeFormat(undefined, { month: 'short', timeZone: 'UTC' })

export function money(decimal: string, currency: string) {
  const [whole, fraction = '00'] = decimal.split('.')
  const integer = whole === '-0' ? -0 : BigInt(whole)
  return new Intl.NumberFormat('en', {
    style: 'currency', currency, currencyDisplay: 'code', minimumFractionDigits: 2, maximumFractionDigits: 2,
  }).formatToParts(integer).map(({ type, value }) => type === 'fraction' ? fraction.padEnd(2, '0') : value).join('')
}

export const displayDate = (date: string) => dateFormatter.format(new Date(date + 'T00:00:00Z'))
export const displayMonth = (month: string) => monthFormatter.format(new Date(month + '-01T00:00:00Z'))
export const displayShortMonth = (month: string) => shortMonthFormatter.format(new Date(month + '-01T00:00:00Z'))
export const today = () => new Date().toISOString().slice(0, 10)
export const labelFor = (value: string) => value[0] + value.slice(1).toLowerCase()

export function shiftMonth(month: string, offset: number) {
  const date = new Date(month + '-01T00:00:00Z')
  date.setUTCMonth(date.getUTCMonth() + offset)
  return date.toISOString().slice(0, 7)
}
