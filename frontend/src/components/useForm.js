import { useState } from 'react'

import { describeError } from '../api/errors.js'

const NO_ERRORS = { fields: {}, message: null }

/** Sends a form once per click and shows what the server says about it. */
export function useForm(send) {
  const [errors, setErrors] = useState(NO_ERRORS)
  const [sending, setSending] = useState(false)

  async function onSubmit(event) {
    event.preventDefault()
    if (sending) return
    const form = event.currentTarget
    setSending(true)
    setErrors(NO_ERRORS)
    try {
      await send(Object.fromEntries(new FormData(form)))
    } catch (error) {
      const described = describeError(error)
      setErrors(described)
      // Helps keyboard and screen reader users to find the problem
      form.elements[Object.keys(described.fields)[0]]?.focus?.()
    } finally {
      setSending(false)
    }
  }

  return { errors, sending, onSubmit }
}
