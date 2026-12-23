/** The text of a value sent by the API, as it is shown and copied. There is none for null. */
export function textOf (value) {
  if (value === null || value === undefined) return ''
  return typeof value === 'object' ? JSON.stringify(value, null, 2) : String(value)
}
