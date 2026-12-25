/** Turns any failed request into texts for a form: one per field and one for the rest. */
export function describeError(error) {
  const problem = error.response?.data
  if (problem?.errors) return { fields: problem.errors, message: null }
  // 503 comes with an explanation, for example that the sandbox is not available
  if ((error.response?.status < 500 || error.response?.status === 503) && problem?.detail) {
    return { fields: {}, message: problem.detail }
  }
  if (error.response && error.response.status !== 502 && error.response.status !== 504) {
    return { fields: {}, message: 'Something went wrong on our side. Please try again.' }
  }
  return { fields: {}, message: 'The server cannot be reached. Please try again in a moment.' }
}
