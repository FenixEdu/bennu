import Vue from 'vue'
import api from '@/shared/api.js'

/** What is shared by the pages: the user, the edit session and the notice about how the last one ended. */
const store = Vue.observable({
  me: null,
  startError: null,
  loginUrl: null,
  session: null,
  notice: null,
  // changes whenever the objects shown may be out of date
  version: 0,
  trail: JSON.parse(window.sessionStorage.getItem('domain-browser-trail') || '[]')
})

export default store

const TRAIL_LENGTH = 8

export const sessionId = () => (store.session ? store.session.id : undefined)

export async function start () {
  store.me = await api.start()
  store.session = store.me.session || null
}

/** The visited objects, the current one being the last. */
export function visit ({ oid, type, label }) {
  store.trail = [...store.trail.filter(o => o.oid !== oid), { oid, type, label }].slice(-TRAIL_LENGTH)
  window.sessionStorage.setItem('domain-browser-trail', JSON.stringify(store.trail))
}

/** Takes note of what an error says about the edit session. Returns the error, to be thrown or shown. */
export function sessionError (error) {
  const body = (error.response && error.response.data) || {}
  if (body.error === 'sessionLost' || body.error === 'sessionNotFound') {
    const operations = ((body.session || store.session) || {}).operations || []
    store.notice = { kind: body.error, detail: body.message, operations }
    store.session = null
    store.version++
  } else if (body.session) {
    store.session = body.session
  }
  return error
}

/** Reads something with the current session. */
export async function read (request) {
  try {
    return await request(sessionId())
  } catch (e) {
    throw sessionError(e)
  }
}

export async function openSession () {
  store.notice = null
  store.session = await api.openSession()
  store.version++
}

/** Performs an operation in the edit session. Resolves to its result. */
export async function perform (operation) {
  try {
    const { result, session } = await api.perform(sessionId(), operation)
    store.session = session
    return result
  } catch (e) {
    throw sessionError(e)
  } finally {
    // a failed operation may also have changed something
    store.version++
  }
}

async function end (kind, request) {
  try {
    const { operations } = await request(sessionId())
    store.session = null
    store.notice = { kind, count: operations.filter(o => !o.error).length, operations: [] }
    store.version++
  } catch (e) {
    throw sessionError(e)
  }
}

export const commit = acceptFailures => end('committed', id => api.commit(id, acceptFailures))
export const abort = () => end('aborted', id => api.abort(id))
