import axios from 'axios'

/** All requests to our backend go through this client. */
export const api = axios.create({
  baseURL: '/api/v1',
  timeout: 5000,
})
