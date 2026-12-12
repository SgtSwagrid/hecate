package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Access, Grant, LinkTarget, Resource, Subject,
}
import slick.dbio.DBIO

/**
  * A store of grants: which subjects hold which access over which resources,
  * named in the host's own terms. Access is resolved against the subjects the
  * caller supplies; [[Permissions]] joins this with [[GroupStore]].
  *
  * Writes are returned as actions to compose into the host's transactions. A
  * subject holds at most one grant per resource only if the caller locks the
  * resource's own row earlier in the same transaction before [[grant]],
  * [[raise]] or [[revokeOver]], as the check-then-insert races under
  * `READ COMMITTED` otherwise. A resource created in the same transaction needs
  * no lock. A duplicate that slips through confers only its highest level, and
  * the next grant replaces it.
  *
  * @param tables
  *   The tables the grants are stored in.
  *
  * @param db
  *   The database to run queries against.
  */
final class GrantStore(tables: AuthTables, db: Transactor):

  import tables.profile.api.*

  private val links = LinkStore(tables)

  /**
    * Grants a subject exactly the given access over a resource, replacing any
    * it held, higher or lower. Locks a person's row, so that a grant and the
    * person's [[AccountStore.delete]] take turns.
    *
    * @param granted
    *   The grant to hold from now on.
    *
    * @return
    *   An action storing the grant, in a transaction joining the caller's.
    */
  def grant(granted: Grant): DBIO[Unit] = lockAccount(granted.subject)
    .flatMap(_ => replace(granted))
    .transactionally

  /**
    * Grants a subject at least the given access over a resource, keeping any
    * higher access it holds. Locks as [[grant]] does.
    *
    * @param granted
    *   The least grant to hold from now on.
    *
    * @return
    *   An action storing the grant unless as much is held already.
    */
  def raise(granted: Grant): DBIO[Unit] = lockAccount(granted.subject)
    .flatMap(_ => held(granted.resource, granted.subject).map(_.access).result)
    .flatMap(levels =>
      if GrantStore.highest(levels).exists(_.includes(granted.access)) then
        DBIO.unit
      else replace(granted),
    )
    .transactionally

  private def lockAccount(subject: Subject): DBIO[Unit] = subject match
    case Subject.User(id)                  => tables.lockUser(id).unit
    case Subject.Group(_) | Subject.System => DBIO.unit

  /** The caller must hold the lock [[grant]] takes. */
  private def replace(granted: Grant): DBIO[Unit] = DBIO.seq(
    held(granted.resource, granted.subject).delete,
    tables.grants += GrantRow.of(granted),
  )

  /**
    * Withdraws a subject's access over a resource.
    *
    * @param resource
    *   The resource to withdraw access over.
    *
    * @param subject
    *   The user or group to withdraw access from.
    *
    * @return
    *   An action withdrawing the grant, doing nothing if there is none.
    */
  def revoke(resource: Resource, subject: Subject): DBIO[Unit] =
    held(resource, subject).delete.unit

  /**
    * Withdraws every grant over a resource and turns off its invite link. No
    * foreign key removes them, so the host must compose this into the
    * transaction deleting the resource, after locking its row.
    *
    * @param resource
    *   The resource being deleted.
    *
    * @return
    *   An action withdrawing every grant over the resource.
    */
  def revokeOver(resource: Resource): DBIO[Unit] = rowsOver(resource)
    .delete
    .flatMap(_ => links.delete(LinkTarget.Sharing(resource, Access.View)))

  /**
    * Withdraws every grant held by any of the given subjects.
    *
    * @param subjects
    *   The users or groups whose grants to withdraw.
    *
    * @return
    *   An action withdrawing the grants, in the caller's transaction.
    */
  def revokeHeldBy(subjects: Seq[Subject]): DBIO[Unit] = ifAny(subjects)(()):
    held => tables.grants.filter(heldByAny(_, held)).delete.unit

  /**
    * Finds the resources of which the given subjects are, between them, the
    * only holders of `Own`. Any other holder counts, even a group with no
    * members, so this guarantees only that some subject would still hold `Own`,
    * not that anyone could still reach the resource.
    *
    * @param subjects
    *   The users and groups about to be deleted together.
    *
    * @return
    *   An action yielding each such resource once, in the caller's transaction.
    */
  def ownedSolelyBy(subjects: Seq[Subject]): DBIO[Seq[Resource]] = tables
    .grants
    .filter(mine =>
      heldByAny(mine, subjects) && mine.access === Access.Own.code,
    )
    .filterNot(mine =>
      tables
        .grants
        .filter(other =>
          other.resourceKind === mine.resourceKind &&
          other.resourceId === mine.resourceId &&
          other.access === Access.Own.code && !heldByAny(other, subjects),
        )
        .exists,
    )
    .map(row => (row.resourceKind, row.resourceId))
    .distinct
    .result
    .map(_.map((kind, id) => Resource(kind, id)))

  /**
    * Finds the resources any of the given subjects holds `Own` over.
    *
    * @param subjects
    *   The users or groups.
    *
    * @return
    *   An action yielding each such resource once, in ascending order.
    */
  def ownedByAny(subjects: Seq[Subject]): DBIO[Seq[Resource]] = ifAny(subjects)(
    Seq.empty[Resource],
  ): owners =>
    tables
      .grants
      .filter(row => heldByAny(row, owners) && row.access === Access.Own.code)
      .map(row => (row.resourceKind, row.resourceId))
      .distinct
      .sortBy(identity)
      .result
      .map(_.map((kind, id) => Resource(kind, id)))

  /**
    * The resources of a kind that a user owns and nobody else holds anything
    * over, as a query the host can narrow further.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @return
    *   A query of the identifiers of those resources.
    */
  def ownedAlone(user: Long, kind: String): Query[Rep[Long], Long, Seq] =
    val person = Subject.User(user)
    tables
      .grants
      .filter(mine =>
        mine.resourceKind === kind && heldBy(mine, person) &&
        mine.access === Access.Own.code,
      )
      .filterNot(mine =>
        tables
          .grants
          .filter(other =>
            other.resourceKind === mine.resourceKind &&
            other.resourceId === mine.resourceId && !heldBy(other, person),
          )
          .exists,
      )
      .map(_.resourceId)

  /**
    * Lists the readable grants over a resource.
    *
    * @param resource
    *   The resource whose grants to list.
    *
    * @return
    *   An effect producing the grants.
    */
  def over(resource: Resource): IO[List[Grant]] = db.run(granted(resource))

  /** Runs an action against the store's database, for a resolver over it. */
  private[server] def run[X](action: DBIO[X]): IO[X] = db.run(action)

  /**
    * Lists, in one query, the readable grants over several resources of one
    * kind.
    *
    * @param kind
    *   The kind of the resources, as the host names it.
    *
    * @param ids
    *   The identifiers of the resources.
    *
    * @return
    *   An effect producing the grants.
    */
  def overAll(kind: String, ids: Seq[Long]): IO[List[Grant]] = db.run:
    ifAny(ids.distinct)(List.empty[Grant]): wanted =>
      tables
        .grants
        .filter(row =>
          row.resourceKind === kind && (row.resourceId inSet wanted),
        )
        .result
        .map(_.toList.flatMap(_.toGrant))

  /**
    * Lists the readable grants over a resource within the caller's transaction,
    * such as after locking it.
    *
    * @param resource
    *   The resource whose grants to list.
    *
    * @return
    *   An action yielding the grants.
    */
  def granted(resource: Resource): DBIO[List[Grant]] = rowsOver(resource)
    .result
    .map(_.toList.flatMap(_.toGrant))

  /**
    * Resolves the highest access reaching a user over a resource, through a
    * grant to any of the subjects they act as.
    *
    * @param subjects
    *   The subjects the user acts as, from [[GroupStore.subjectsOf]]:
    *   themselves, every group enclosing them, and any other they act for.
    *
    * @param resource
    *   The resource to resolve access over.
    *
    * @return
    *   An effect producing the highest level, or `None` if no grant reaches the
    *   user.
    */
  def access
    (
      subjects: Seq[Subject],
      resource: Resource,
    )
    : IO[Option[Access]] = db.run(accessOf(subjects, resource))

  /** As [[access]], in the caller's transaction. */
  private[server] def accessOf
    (
      subjects: Seq[Subject],
      resource: Resource,
    )
    : DBIO[Option[Access]] = ifAny(subjects)(Option.empty[Access]): held =>
    reaching(held)
      .filter(matching(resource))
      .map(_.access)
      .result
      .map(GrantStore.highest)

  /**
    * Lists, in one query, the resources of one kind over which a user holds at
    * least the given access.
    *
    * @param subjects
    *   The subjects the user acts as, as for [[access]].
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @param least
    *   The lowest level of access that counts.
    *
    * @return
    *   An effect producing the identifiers of the resources.
    */
  def accessible
    (
      subjects: Seq[Subject],
      kind: String,
      least: Access,
    )
    : IO[Set[Long]] = db.run(accessibleAt(subjects, kind, least))

  /** As [[accessible]], in the caller's transaction. */
  private[server] def accessibleAt
    (
      subjects: Seq[Subject],
      kind: String,
      least: Access,
    )
    : DBIO[Set[Long]] = ifAny(subjects)(Set.empty[Long]): held =>
    reaching(held)
      .filter(row =>
        row.resourceKind === kind &&
        (row.access inSet GrantStore.atLeast(least)),
      )
      .map(_.resourceId)
      .distinct
      .result
      .map(_.toSet)

  /**
    * Resolves, in one query, the highest access a user holds over every
    * resource of one kind that a readable grant reaching them names.
    *
    * @param subjects
    *   The subjects the user acts as, as for [[access]].
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @return
    *   An effect producing each resource's identifier mapped to the highest
    *   level the user holds over it.
    */
  def levels(subjects: Seq[Subject], kind: String): IO[Map[Long, Access]] = db
    .run(levelsAt(subjects, kind))

  /** As [[levels]], in the caller's transaction. */
  private[server] def levelsAt
    (subjects: Seq[Subject], kind: String)
    : DBIO[Map[Long, Access]] = ifAny(subjects)(Map.empty[Long, Access]):
    held =>
      reaching(held)
        .filter(_.resourceKind === kind)
        .map(row => (row.resourceId, row.access))
        .result
        .map(rows =>
          rows
            .groupMap(_._1)(_._2)
            .flatMap((id, stored) => GrantStore.highest(stored).map(id -> _)),
        )

  /**
    * Lists the grants of one level or above over several resources of one kind,
    * in the caller's transaction.
    */
  private[server] def grantedAt
    (
      kind: String,
      ids: Seq[Long],
      least: Access,
    )
    : DBIO[List[Grant]] = ifAny(ids.distinct)(List.empty[Grant]): wanted =>
    tables
      .grants
      .filter(row =>
        row.resourceKind === kind && (row.resourceId inSet wanted) &&
        (row.access inSet GrantStore.atLeast(least)),
      )
      .result
      .map(_.toList.flatMap(_.toGrant))

  private def rowsOver(resource: Resource) = tables
    .grants
    .filter(matching(resource))

  private def held(resource: Resource, subject: Subject) = rowsOver(resource)
    .filter(heldBy(_, subject))

  private def heldBy(row: tables.Grants, subject: Subject): Rep[Boolean] =
    row.subjectKind === subject.kind && row.subjectId === subject.id

  /**
    * Whether a grant row is held by any of the subjects, with one `IN` per
    * kind.
    */
  private def heldByAny
    (
      row: tables.Grants,
      subjects: Seq[Subject],
    )
    : Rep[Boolean] = subjects
    .groupMap(_.kind)(_.id)
    .map((kind, ids) => row.subjectKind === kind && (row.subjectId inSet ids))
    .reduceOption(_ || _)
    .getOrElse(LiteralColumn(false))

  private def matching(resource: Resource)(row: tables.Grants): Rep[Boolean] =
    row.resourceKind === resource.kind && row.resourceId === resource.id

  /** The grants to any of the subjects. */
  private def reaching(subjects: Seq[Subject]) = tables
    .grants
    .filter(heldByAny(_, subjects))

object GrantStore:

  /** The highest of the stored levels, ignoring any this version cannot read. */
  private def highest(levels: Iterable[String]): Option[Access] = levels
    .flatMap(Access.fromCode)
    .maxOption

  /**
    * The stored codes of every level including the given one, so the database
    * can compare levels stored by code.
    */
  private def atLeast(least: Access): Seq[String] = Access
    .values
    .filter(_.includes(least))
    .map(_.code)
    .toSeq
