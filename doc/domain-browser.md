# Domain Browser

The Domain Browser, at `/bennu-admin/domain-browser/index.html` (or through the System Management menu), lets managers see and change
any domain object. Objects are found by their external id (OID) or by following relations, starting at the Domain Root (OID 1).

## Edit sessions

Changes are made in an edit session, which is a write transaction that stays open until the user commits or aborts it. Inside it, any
attribute or relation can be changed (including the protected ones), any method can be invoked, objects can be created (with the
constructors and static methods of their class) and deleted (when they have a `delete()` method). Until the commit, only the user of
the session sees the changes.

* **The session is in the memory of one server.** With several servers, requests of the same user must always go to the same one
  (sticky sessions). Restarting the server aborts the session.
* **The commit is refused if anything seen in the session was meanwhile changed by someone else**, because transactions are
  serializable. The whole session is lost, and must be repeated. Short sessions are less likely to conflict.
* A session without activity is aborted after `domain.browser.session.timeout` minutes (15, by default).
* Consistency predicates (such as required attributes) are verified at the commit.
* A method that fails may already have changed something. The operation is marked as failed, and committing requires confirmation.
* What a method does outside of the transaction, such as writing files or calling other systems, is not undone by an abort.

## Audit log

Every operation is recorded in the audit log in the same transaction: who, when, object, field, old and new value. Values longer than
10,000 characters are cut, and their length and SHA-256 recorded. For a method, the log has the arguments, the result, and the changes
to the attributes and to-one relations of the object on which it was invoked, but not what it did to other objects.

Applications may also use it, inside a write transaction: `AuditLogEntry.log(object, "field", oldValue, newValue)`.

The checksum of each entry (SHA-256) covers its data and the checksum of the previous entry, so a changed or removed entry is detected
by *Verify integrity*, or `GET /api/bennu-core/audit-log/verification`. The checksums are not signed: someone able to write in the
database could remove the latest entries, or calculate the whole chain again. To detect that, the checksum of each entry is also written
to the application log, which should be kept elsewhere.

The log and the interface show values as they are, including password hashes and tokens stored in domain objects.
