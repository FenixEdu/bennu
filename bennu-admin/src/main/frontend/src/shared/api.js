import axios from 'axios'

/** The path of the application, which is whatever comes before the path of this interface. */
export const contextPath = (window.location.pathname.match(/^(.*)\/bennu-admin\//) || ['', ''])[1]

const client = axios.create({
  baseURL: `${contextPath}/api/bennu-core`,
  // required by the API, as protection against CSRF
  headers: { 'X-Requested-With': 'bennu-domain-browser' }
})

const data = response => response.data
const browser = '/domain-browser'
const objectPath = oid => `${browser}/objects/${encodeURIComponent(oid)}`
const relationPath = (oid, role) => `${objectPath(oid)}/relations/${encodeURIComponent(role)}`

export default {
  start: () => client.get(browser).then(data),

  classes: query => client.get(`${browser}/classes`, { params: { query } }).then(data),
  describeClass: name => client.get(`${browser}/classes/${encodeURIComponent(name)}`).then(data),

  // the session gives access to its uncommitted changes
  object: (oid, session) => client.get(objectPath(oid), { params: { session } }).then(data),
  methods: (oid, session) => client.get(`${objectPath(oid)}/methods`, { params: { session } }).then(data),
  relation: (oid, role, params) => client.get(relationPath(oid, role), { params }).then(data),
  relationCount: (oid, role, session) => client.get(`${relationPath(oid, role)}/count`, { params: { session } }).then(data),
  contentUrl: (oid, slot, session) => `${client.defaults.baseURL}${objectPath(oid)}/slots/${encodeURIComponent(slot)}/content` +
    (session ? `?session=${encodeURIComponent(session)}` : ''),

  openSession: () => client.post(`${browser}/session`).then(data),
  perform: (session, operation) => client.post(`${browser}/session/${session}/operations`, operation).then(data),
  commit: (session, acceptFailures) =>
    client.post(`${browser}/session/${session}/commit`, null, { params: { acceptFailures } }).then(data),
  abort: session => client.delete(`${browser}/session/${session}`).then(data),

  auditLog: params => client.get('/audit-log', { params }).then(data),
  verifyAuditLog: () => client.get('/audit-log/verification').then(data),

  setLocale: tag => client.post(`/profile/locale/${encodeURIComponent(tag)}`)
}
