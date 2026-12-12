package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Access, Grant, LinkTarget, NamedSubject, Permitted, Resource, Subject,
}
import slick.dbio.DBIO

/**
  * A store of grants: which subjects hold which access over which resources,
  * named in the host's own terms, and the resolver of the access each user
  * holds through them, joining the grants with the subjects the user acts as
  * ([[Subjects]]): themselves, the groups they belong to, and the system if the
  * host names them as acting for it. Access the host derives from its own data
  * is not considered here.
  *
  * A grant reaching a user over their own account ([[Resource.user]]) confers
  * nothing on them, as their powers over it come from being signed in as it:
  * they hold no access over it here, and are never among its holders.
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
  *
  * @param subjects
  *   The subjects users act as. Its operators act for the system.
  */
final class GrantStore
  (
    tables: AuthTables,
    db: Transactor,
    val subjects: Subjects,
  ):

  /**
    * A store of grants whose users act as themselves and their groups alone,
    * never for the system.
    *
    * @param tables
    *   The tables the grants are stored in.
    *
    * @param db
    *   The database to run queries against.
    */
  def this(tables: AuthTables, db: Transactor) =
    this(tables, db, Subjects(tables, db))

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
    * Resolves the highest stored access a user holds over a resource.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param resource
    *   The resource to resolve access over.
    *
    * @return
    *   An effect producing the highest level reaching the user, or `None` if no
    *   grant does.
    */
  def access(user: Long, resource: Resource): IO[Option[Access]] =
    db.run(accessAt(user, resource))

  /** As [[access]], in the caller's transaction. */
  private[server] def accessAt
    (user: Long, resource: Resource)
    : DBIO[Option[Access]] =
    if GrantStore.ownAccount(user, resource) then DBIO.successful(None)
    else subjects.subjectsAt(user).flatMap(accessOf(_, resource))

  /**
    * Lists the resources of one kind over which a user holds at least the given
    * stored access.
    *
    * @param user
    *   The identifier of the user.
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
  def accessible(user: Long, kind: String, least: Access): IO[Set[Long]] = db
    .run(subjects.subjectsAt(user).flatMap(accessibleAt(_, kind, least)))
    .map(ids => if kind == Resource.userKind then ids - user else ids)

  /**
    * Resolves, in one query, the highest stored access a user holds over every
    * resource of one kind that a grant reaching them names.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @return
    *   An effect producing each resource's identifier mapped to the highest
    *   level the user holds over it.
    */
  def levels(user: Long, kind: String): IO[Map[Long, Access]] =
    db.run(levelsAt(user, kind))

  /**
    * As [[levels]], in the caller's transaction, so that a host can read them
    * together with what it locks.
    */
  def levelsAt(user: Long, kind: String): DBIO[Map[Long, Access]] = subjects
    .subjectsAt(user)
    .flatMap(levelsOf(_, kind))
    .map(levels => if kind == Resource.userKind then levels - user else levels)

  /**
    * Finds every user whom stored access of at least the given level over a
    * resource reaches: its personal grantees, the members of any group it is
    * granted to or of a group within one, and, if it is granted to the system,
    * everyone acting for it. The reverse of [[access]].
    *
    * @param resource
    *   The resource whose holders to find.
    *
    * @param least
    *   The lowest level of access that counts.
    *
    * @return
    *   An effect producing the identifiers of the users.
    */
  def holders
    (
      resource: Resource,
      least: Access = Access.View,
    )
    : IO[Set[Long]] = db.run(holding(resource, least))

  /** As [[holders]], in the caller's transaction. */
  private[server] def holding
    (
      resource: Resource,
      least: Access = Access.View,
    )
    : DBIO[Set[Long]] = granted(resource)
    .map(_.filter(_.access.includes(least)).map(_.subject))
    .flatMap(subjects.usersOf)
    .map(users =>
      if resource.kind == Resource.userKind then users - resource.id else users,
    )

  /**
    * Whoever holds `Own` over each group, the system first, then people by
    * username, then groups by name; groups nobody owns are absent.
    */
  private[server] def ownersOf
    (groups: Seq[Long])
    : DBIO[Map[Long, List[NamedSubject]]] =
    managersAt(Resource.groupKind, groups, Access.Own).map(
      _.view.mapValues(_.map(_.value).distinct).toMap,
    )

  /**
    * Whoever holds at least the given access over each of some resources of one
    * kind, named, the highest access first, then the system, people by username
    * and groups by name; resources nobody holds are absent. In the caller's
    * transaction.
    */
  private[server] def managersAt
    (
      kind: String,
      ids: Seq[Long],
      least: Access,
    )
    : DBIO[Map[Long, List[Permitted[NamedSubject]]]] =
    for
      holding <- grantedAt(kind, ids, least)
      held = holding.map(_.subject)
      people <- subjects.usernames(held.collect { case Subject.User(id) => id })
      named  <- subjects.namesAt(held.collect { case Subject.Group(id) => id })
    yield holding
      .groupMap(_.resource.id)(grant =>
        Permitted(
          NamedSubject(
            grant.subject,
            grant.subject match
              case Subject.User(id)  => people.get(id)
              case Subject.Group(id) => named.get(id)
              case Subject.System    => None,
          ),
          grant.access,
        ),
      )
      .view
      .mapValues(
        _.distinct
          .sortBy(manager =>
            (-manager.access.ordinal, GrantStore.subjectOrder(manager.value)),
          ),
      )
      .toMap

  /**
    * Finds everyone who may address a user: whoever holds at least
    * [[Access.Edit]] over a group the user belongs to ([[Subjects.enclosing]]), as
    * whatever is addressed to a group reaches the groups within it.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the users' identifiers.
    */
  def addressersOf(user: Long): IO[Set[Long]] = db.run:
    for
      groups   <- subjects.enclosingAt(user)
      managers <- grantedAt(Resource.groupKind, groups, Access.Edit)
      users    <- subjects.usersOf(managers.map(_.subject).distinct)
    yield users

  /**
    * Grants a user `Own` over every resource still standing that some subjects
    * alone own, but their own accounts or groups, which the caller holds locked
    * with the resources, as `named` finds them.
    *
    * @return
    *   An action yielding each resource handed over, with everyone its grants
    *   reached before.
    */
  private[server] def handOver
    (
      user: Long,
      from: Seq[Subject],
      named: Resource => DBIO[Option[String]],
    )
    : DBIO[List[(Resource, Set[Long])]] =
    ownedSolelyBy(from).flatMap(orphaned =>
      val theirs = from.flatMap(_.resource).toSet
      DBIO
        .sequence(
          orphaned
            .filterNot(theirs)
            .toList
            .map(resource =>
              named(resource).flatMap(
                _.fold(DBIO.successful(Option.empty[(Resource, Set[Long])]))(
                  _ =>
                    for
                      formerly <- holding(resource)
                      // Nobody holds a grant over their own account, which is
                      // theirs alone again.
                      _ <-
                        if GrantStore.ownAccount(user, resource) then
                          release(user)
                        else
                          grant(Grant(
                            resource,
                            Subject.User(user),
                            Access.Own,
                          ))
                    yield Some(resource -> formerly),
                ),
              ),
            ),
        )
        .map(_.flatten),
    )

  /**
    * Makes an account its user's alone again: every grant over it withdrawn,
    * and any suspension lifted. Callers must hold the user's row locked.
    */
  private[server] def release(user: Long): DBIO[Unit] = DBIO.seq(
    revokeOver(Resource.user(user)),
    tables.suspensions.filter(_.userId === user).delete,
  )

  /**
    * Finds the groups a user's account takes with it: those they alone own, and
    * those that only groups taken with it own, and so on. In the caller's
    * transaction, which should hold the user's row locked.
    */
  private[server] def soleGroupsOf(user: Long): DBIO[Seq[Long]] =
    def grow(doomed: Set[Long]): DBIO[Set[Long]] = ownedSolelyBy(
      Subject.User(user) +: doomed.toSeq.map(Subject.Group(_)),
    ).flatMap: owned =>
      val found = owned.filter(_.kind == Resource.groupKind).map(_.id).toSet
      if found.subsetOf(doomed) then DBIO.successful(doomed)
      else grow(doomed ++ found)
    grow(Set.empty).map(_.toSeq.sorted)

  /**
    * Lists the subjects a user may address: themselves, the system if they act
    * for it, the groups they may change, and those groups' accepted members.
    * Invitees are excluded, as addressing someone gives them something, which
    * needs a relation they agreed to.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the subjects, the user first.
    */
  def addressable(user: Long): IO[List[Subject]] = db.run:
    for
      acting   <- subjects.subjectsAt(user)
      groups   <- accessibleAt(acting, Resource.groupKind, Access.Edit)
      existing <- tables
        .groups
        .filter(_.id inSet groups)
        .sortBy(_.id)
        .map(_.id)
        .result
      members <- subjects
        .memberPairs
        .filter(_._1 inSet existing)
        .map(_._2)
        .distinct
        .sortBy(identity)
        .result
    yield (Subject.User(user) :: acting.filter(_ == Subject.System)) ++
      existing.map(Subject.Group(_)) ++
      members.filterNot(_ == user).map(Subject.User(_))

  /**
    * Checks whether [[addressable]] would list a subject.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param subject
    *   The subject to address.
    *
    * @return
    *   An effect producing whether the user may address the subject.
    */
  def mayAddress(user: Long, subject: Subject): IO[Boolean] =
    db.run(mayAddressAt(user, subject))

  /** As [[mayAddress]], in the caller's transaction. */
  private[server] def mayAddressAt
    (user: Long, subject: Subject)
    : DBIO[Boolean] = subject match
    case Subject.User(id) if id == user => DBIO.successful(true)
    case Subject.User(id)               =>
      for
        acting <- subjects.subjectsAt(user)
        groups <- accessibleAt(acting, Resource.groupKind, Access.Edit)
        found  <- subjects
          .memberPairs
          .filter(pair => pair._2 === id && (pair._1 inSet groups))
          .exists
          .result
      yield found
    case Subject.Group(id) => tables
        .groups
        .filter(_.id === id)
        .exists
        .result
        .flatMap(found =>
          if found then
            accessAt(user, Resource.group(id)).map(_.exists(
              _.includes(Access.Edit),
            ))
          else DBIO.successful(false),
        )
    case Subject.System => subjects.actsForSystem(user)

  /** The highest access any of some subjects holds over a resource. */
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
    * The resources of one kind over which any of some subjects holds at least
    * the given access.
    */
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
    * The highest access any of some subjects holds over each resource of one
    * kind that a grant names.
    */
  private[server] def levelsOf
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

  private def subjectOrder(holder: NamedSubject): (Int, String) =
    val rank = holder.subject match
      case Subject.System   => 0
      case Subject.User(_)  => 1
      case Subject.Group(_) => 2
    (rank, holder.name.getOrElse(""))

  /** Whether a resource is the user's own account. */
  private[server] def ownAccount(user: Long, resource: Resource): Boolean =
    resource == Resource.user(user)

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
