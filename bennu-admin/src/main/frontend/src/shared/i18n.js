import Vue from 'vue'
import VueI18n from 'vue-i18n'

Vue.use(VueI18n)

const pt = {
  app: {
    root: 'Raiz', classes: 'Classes', auditLog: 'Registo de auditoria', goTo: 'Ir para o OID…', go: 'Ir', language: 'Idioma', languageNote: 'O idioma escolhido aplica-se a esta e às restantes aplicações.',
    languageError: 'Não foi possível mudar o idioma.', account: 'Conta', accountOf: 'Conta de {name}', session: 'Sessão', logout: 'Terminar sessão',
    portal: 'Ir para o portal', noAccess: 'Não foi possível entrar no Domain Browser. É necessário ser administrador.', login: 'Entrar',
    trail: 'Objetos visitados'
  },
  common: {
    search: 'Pesquisar', cancel: 'Cancelar', close: 'Fechar', save: 'Guardar', edit: 'Editar', name: 'Nome', type: 'Tipo',
    value: 'Valor', actions: 'Ações', copied: 'Copiado', loading: 'A carregar…', none: 'Sem resultados.',
    more: 'Mostrar mais', less: 'Mostrar menos', required: 'obrigatório', previous: 'Anterior', next: 'Seguinte',
    range: '{from}–{to} de {total}', yes: 'Sim', no: 'Não'
  },
  object: {
    copyOid: 'Copiar OID', copyValue: 'Copiar o valor de {name}', attributes: 'Atributos', relations: 'Relações', collections: 'Coleções', methods: 'Métodos', delete: 'Eliminar',
    confirmDelete: 'Eliminar este objeto? É invocado o método delete() do objeto, dentro da sessão de edição.',
    extends: 'Estende', openCollection: 'Abrir', count: 'Contar', objects: 'Objetos', change: 'Alterar', clear: 'Limpar',
    remove: 'Remover', add: 'Adicionar', filterCollection: 'Filtrar por OID ou tipo', bytes: '{count} bytes',
    download: 'Transferir', readOnly: 'Tipo sem editor'
  },
  methods: {
    invoke: 'Invocar', generated: 'Mostrar métodos gerados pela framework', result: 'Resultado', noResult: 'Sem resultado.',
    unsupported: 'Tem parâmetros que não podem ser indicados', argument: 'Parâmetro {number}',
    startToInvoke: 'Inicie uma sessão de edição para invocar métodos.', done: 'Operação efetuada na sessão de edição.',
    onlyNull: 'Este tipo só pode ser nulo.'
  },
  classes: {
    title: 'Classes do domínio', filter: 'Filtrar por nome', count: '{count} classes', abstract: 'abstrata', create: 'Criar objeto',
    constructors: 'Construtores', staticMethods: 'Métodos estáticos', subclasses: 'Subclasses', noConstructors: 'Uma classe abstrata não pode ser instanciada.',
    slots: 'Atributos', relations: 'Relações', startToCreate: 'Inicie uma sessão de edição para criar objetos.', many: 'vários'
  },
  session: {
    start: 'Iniciar sessão de edição', open: 'Sessão de edição', changes: 'Sem operações | 1 operação | {count} operações',
    failures: '1 falhou | {count} falharam', review: 'Rever', hide: 'Esconder', commit: 'Confirmar alterações', abort: 'Cancelar tudo',
    timeout: 'É cancelada após {minutes} minutos sem atividade.', confirmAbort: 'Descartar todas as alterações desta sessão?',
    confirmFailures: 'Há operações que falharam e podem ter ficado a meio. Confirmar as alterações mesmo assim?',
    rawWarning: 'As alterações diretas a atributos e relações não executam as regras de negócio existentes noutros métodos.',
    empty: 'Ainda não há operações.'
  },
  notice: {
    committed: 'Alterações confirmadas.', aborted: 'Sessão cancelada. Nada foi alterado.',
    sessionLost: 'A sessão terminou sem gravar: os dados foram entretanto alterados por outra pessoa, ou não respeitam as regras do domínio. Nada foi alterado.',
    sessionNotFound: 'A sessão de edição já não existe neste servidor. Pode ter expirado por inatividade. Nada foi alterado.',
    lostOperations: 'Operações perdidas'
  },
  audit: {
    title: 'Registo de auditoria', verify: 'Verificar integridade', valid: 'Íntegro: {count} registos verificados.',
    invalid: 'Foram encontrados sinais de manipulação.', lastChecksum: 'Último checksum', number: 'N.º', when: 'Quando', who: 'Quem',
    object: 'Objeto', operation: 'Operação', field: 'Campo', oldValue: 'Valor anterior', newValue: 'Valor novo', username: 'Utilizador',
    checksumNote: 'Compare com o do log da aplicação: a remoção dos registos mais recentes não deixa outro vestígio.',
    problems: {
      CHANGED: 'Os dados não correspondem ao checksum', PREVIOUS_MISMATCH: 'Não corresponde ao registo anterior',
      PREVIOUS_MISSING: 'Faltam os registos anteriores', CYCLE: 'O registo repete-se'
    }
  },
  editor: { null: 'nulo', invalidJson: 'JSON inválido', file: 'Escolha um ficheiro', oid: 'OID do objeto', notFound: 'Não existe', required: 'Indique um valor' },
  error: { network: 'Não foi possível contactar o servidor.', notFound: 'Não encontrado.', status: 'Ocorreu um erro ({status}).' }
}

const en = {
  app: {
    root: 'Root', classes: 'Classes', auditLog: 'Audit log', goTo: 'Go to OID…', go: 'Go', language: 'Language', languageNote: 'The chosen language applies to this and to the other applications.',
    languageError: 'The language could not be changed.', account: 'Account', accountOf: 'Account of {name}', session: 'Session', logout: 'Log out',
    portal: 'Go to the portal', noAccess: 'Could not open the Domain Browser. You must be a manager.', login: 'Log in',
    trail: 'Visited objects'
  },
  common: {
    search: 'Search', cancel: 'Cancel', close: 'Close', save: 'Save', edit: 'Edit', name: 'Name', type: 'Type',
    value: 'Value', actions: 'Actions', copied: 'Copied', loading: 'Loading…', none: 'No results.',
    more: 'Show more', less: 'Show less', required: 'required', previous: 'Previous', next: 'Next',
    range: '{from}–{to} of {total}', yes: 'Yes', no: 'No'
  },
  object: {
    copyOid: 'Copy OID', copyValue: 'Copy the value of {name}', attributes: 'Attributes', relations: 'Relations', collections: 'Collections', methods: 'Methods', delete: 'Delete',
    confirmDelete: 'Delete this object? Its delete() method is invoked, inside the edit session.',
    extends: 'Extends', openCollection: 'Open', count: 'Count', objects: 'Objects', change: 'Change', clear: 'Clear',
    remove: 'Remove', add: 'Add', filterCollection: 'Filter by OID or type', bytes: '{count} bytes',
    download: 'Download', readOnly: 'No editor for this type'
  },
  methods: {
    invoke: 'Invoke', generated: 'Show methods generated by the framework', result: 'Result', noResult: 'No result.',
    unsupported: 'Has parameters that can not be given', argument: 'Parameter {number}',
    startToInvoke: 'Start an edit session to invoke methods.', done: 'Done, in the edit session.',
    onlyNull: 'This type can only be null.'
  },
  classes: {
    title: 'Domain classes', filter: 'Filter by name', count: '{count} classes', abstract: 'abstract', create: 'Create object',
    constructors: 'Constructors', staticMethods: 'Static methods', subclasses: 'Subclasses', noConstructors: 'An abstract class can not be instantiated.',
    slots: 'Attributes', relations: 'Relations', startToCreate: 'Start an edit session to create objects.', many: 'many'
  },
  session: {
    start: 'Start edit session', open: 'Edit session', changes: 'No operations | 1 operation | {count} operations',
    failures: '1 failed | {count} failed', review: 'Review', hide: 'Hide', commit: 'Commit changes', abort: 'Discard all',
    timeout: 'Aborted after {minutes} minutes without activity.', confirmAbort: 'Discard every change of this session?',
    confirmFailures: 'Some operations failed, and may have been left half way. Commit the changes anyway?',
    rawWarning: 'Direct changes to attributes and relations do not run the business rules that live in other methods.',
    empty: 'There are no operations yet.'
  },
  notice: {
    committed: 'Changes committed.', aborted: 'Session aborted. Nothing was changed.',
    sessionLost: 'The session ended without saving: someone else changed the same data meanwhile, or the changes break the rules of the domain. Nothing was changed.',
    sessionNotFound: 'The edit session no longer exists in this server. It may have expired. Nothing was changed.',
    lostOperations: 'Lost operations'
  },
  audit: {
    title: 'Audit log', verify: 'Verify integrity', valid: 'Intact: {count} entries verified.',
    invalid: 'There are signs of manipulation.', lastChecksum: 'Last checksum', number: 'No.', when: 'When', who: 'Who',
    object: 'Object', operation: 'Operation', field: 'Field', oldValue: 'Old value', newValue: 'New value', username: 'Username',
    checksumNote: 'Compare it with the one in the application log: removing the most recent entries leaves no other trace.',
    problems: {
      CHANGED: 'The data does not match the checksum', PREVIOUS_MISMATCH: 'Does not match the previous entry',
      PREVIOUS_MISSING: 'The previous entries are missing', CYCLE: 'The entry is repeated'
    }
  },
  editor: { null: 'null', invalidJson: 'Invalid JSON', file: 'Choose a file', oid: 'OID of the object', notFound: 'Not found', required: 'Enter a value' },
  error: { network: 'Could not reach the server.', notFound: 'Not found.', status: 'An error occurred ({status}).' }
}

const i18n = new VueI18n({ locale: 'pt', fallbackLocale: 'pt', messages: { pt, en } })

export function applyLocale (tag) {
  i18n.locale = String(tag || '').toLowerCase().startsWith('en') ? 'en' : 'pt'
  document.documentElement.setAttribute('lang', i18n.locale)
}

/** The text of an error of the API. */
export function describeError (error) {
  if (!error.response) return error.isAxiosError ? i18n.t('error.network') : error.message
  const { status, data } = error.response
  return (data && data.message) || (status === 404 ? i18n.t('error.notFound') : i18n.t('error.status', { status }))
}

export default i18n
