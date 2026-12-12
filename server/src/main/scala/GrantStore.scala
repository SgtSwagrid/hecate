package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, Grant, LinkTarget, NamedSubject, Permitted, Resource, ResourceKind,
  Role, Subject,
}
import slick.dbio.DBIO

/**
  * A store of grants: which subjects hold which roles over which resources,
  * named in the host's own terms, and the resolver of the actions each user may
  * take through them, joining the grants with the subjects the user acts as
  * ([[Subjects]]): themselves, the groups they belong to, and the system if the
  * host names them as acting for it. Access the host derives from its own data
  * is not considered here.
  *
  * Every kind of resource granted over is registered here when the store is
  * made ([[ResourceKind.Group]] and [[ResourceKind.User]] always are): a role
  * means the actions its kind says it does, and a grant of a role its kind does
  * not accept, or over a kind not registered, confers nothing. The store
  * refuses to be made from kinds that share a name, name a role twice, have no
  * role owning their resources ([[ResourceKind.owns]]), or name a role `view`,
  * `edit` or `own` (once levels of access, rewritten as roles by
  * [[AuthTables.createIfNotExists]]). [[unaccepted]] finds grants stored that
  * confer nothing, for the host to check when it starts.
  *
  * An account ([[Resource.user]]) is a resource like any other: its user owns
  * it from the start ([[UserStore.register]]), and someone else owning it
  * manages it. What its user may do by being signed in as it, such as changing
  * their password, needs no grant.
  *
  * Writes are returned as actions to compose into the host's transactions. A
  * subject holds at most one grant per resource only if the caller locks the
  * resource's own row earlier in the same transaction before [[grant]],
  * [[raise]] or [[revokeOver]], as the check-then-insert races under
  * `READ COMMITTED` otherwise. A resource created in the same transaction needs
  * no lock. A duplicate that slips through confers the actions of both roles,
  * and the next grant replaces them.
  *
  * @param tables
  *   The tables the grants are stored in.
  *
  * @param db
  *   The database to run queries against.
  *
  * @param subjects
  *   The subjects users act as. Its operators act for the system.
  *
  * @param kinds
  *   The host's own kinds of resource, besides groups and accounts.
  */
final class GrantStore
  (
    tables: AuthTables,
    db: Transactor,
    val subjects: Subjects,
    kinds: Seq[ResourceKind],
  ):

  /**
    * A store of grants over groups and accounts alone, whose users act as
    * themselves and their groups, never for the system.
    *
    * @param tables
    *   The tables the grants are stored in.
    *
    * @param db
    *   The database to run queries against.
    */
  def this(tables: AuthTables, db: Transactor) = this(
    tables,
    db,
    Subjects(tables, db),
    Seq.empty,
  )

  /**
    * A store of grants whose users act as themselves and their groups, never
    * for the system.
    *
    * @param tables
    *   The tables the grants are stored in.
    *
    * @param db
    *   The database to run queries against.
    *
    * @param kinds
    *   The host's own kinds of resource, besides groups and accounts.
    */
  def this
    (
      tables: AuthTables,
      db: Transactor,
      kinds: Seq[ResourceKind],
    ) = this(tables, db, Subjects(tables, db), kinds)

  import tables.profile.api.*

  private val links = LinkStore(tables)

  private val registry: Map[String, ResourceKind] = GrantStore.registry(kinds)

  /**
    * Finds a kind of resource registered here.
    *
    * @param name
    *   The name of the kind.
    *
    * @return
    *   The kind, or `None` if it is not registered.
    */
  def kind(name: String): Option[ResourceKind] = registry.get(name)

  /**
    * Checks whether a grant would confer anything: its resource's kind is
    * registered and accepts its role.
    *
    * @param grant
    *   The grant.
    *
    * @return
    *   Whether the grant's role means anything over its resource.
    */
  def accepted(grant: Grant): Boolean = accepts(grant.resource.kind, grant.role)

  /**
    * Checks whether a kind of resource is registered and accepts a role.
    *
    * @param kind
    *   The name of the kind.
    *
    * @param role
    *   The role.
    *
    * @return
    *   Whether the role means anything over resources of the kind.
    */
  def accepts(kind: String, role: Role): Boolean = registry
    .get(kind)
    .exists(_.accepts(role))

  /**
    * Finds the stored grants that confer nothing, as their kind is not
    * registered or does not accept their role, for the host to report or
    * withdraw when it starts.
    *
    * @return
    *   An effect producing the grants.
    */
  def unaccepted: IO[List[Grant]] = db.run:
    tables
      .grants
      .filterNot(acceptedRow)
      .sortBy(_.id)
      .result
      .map(_.toList.flatMap(_.toGrant))

  /**
    * Grants a subject exactly the given role over a resource, replacing any it
    * held. Locks a person's row, so that a grant and the person's
    * [[AccountStore.delete]] take turns. Fails if the role confers nothing
    * there (see [[accepted]]).
    *
    * @param granted
    *   The grant to hold from now on.
    *
    * @return
    *   An action storing the grant, in a transaction joining the caller's.
    */
  def grant(granted: Grant): DBIO[Unit] = ensureAccepted(granted)
    .andThen(lockAccount(granted.subject))
    .andThen(replace(granted))
    .transactionally

  /**
    * Grants a subject the given role over a resource unless that would take
    * anything from it: the role replaces those it holds there only if it lets
    * it take every action they do, and nothing changes otherwise, whether the
    * roles held cover the role's actions already or neither covers the other.
    * Locks and fails as [[grant]] does.
    *
    * @param granted
    *   The least grant to hold from now on.
    *
    * @return
    *   An action storing the grant unless as much is held already.
    */
  def raise(granted: Grant): DBIO[Unit] = ensureAccepted(granted)
    .andThen(lockAccount(granted.subject))
    .andThen(held(granted.resource, granted.subject).map(_.role).result)
    .flatMap: roles =>
      val have = meaning(granted.resource.kind, roles)
      val want = meaning(
        granted.resource.kind,
        Seq(granted.role.name),
      )
      if !want.forall(_.coveredBy(have)) && have.forall(_.coveredBy(want)) then
        replace(granted)
      else DBIO.unit
    .transactionally

  private def ensureAccepted(granted: Grant): DBIO[Unit] =
    if accepted(granted) then DBIO.unit
    else
      DBIO.failed(IllegalArgumentException(
        s"Resources of kind `${ granted.resource.kind }` accept no role " +
          s"`${ granted.role.name }`.",
      ))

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
    .flatMap(_ => links.delete(LinkTarget.Sharing(resource, Role.Viewer)))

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
    * only owners: the only holders of a role owning them
    * ([[ResourceKind.owns]]). Any other owner counts, even a group with no
    * members, so this guarantees only that some subject would still own the
    * resource, not that anyone could still reach it.
    *
    * @param subjects
    *   The users and groups about to be deleted together.
    *
    * @return
    *   An action yielding each such resource once, in the caller's transaction.
    */
  def ownedSolelyBy(subjects: Seq[Subject]): DBIO[Seq[Resource]] = tables
    .grants
    .filter(mine => heldByAny(mine, subjects) && owning(mine))
    .filterNot(mine =>
      tables
        .grants
        .filter(other =>
          other.resourceKind === mine.resourceKind &&
          other.resourceId === mine.resourceId && owning(other) &&
          !heldByAny(other, subjects),
        )
        .exists,
    )
    .map(row => (row.resourceKind, row.resourceId))
    .distinct
    .result
    .map(_.map((kind, id) => Resource(kind, id)))

  /**
    * Finds the resources any of the given subjects owns.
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
      .filter(row => heldByAny(row, owners) && owning(row))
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
        mine.resourceKind === kind && heldBy(mine, person) && owning(mine),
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
    * Lists the grants over a resource that confer anything (see [[accepted]]).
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
    * Lists, in one query, the grants over several resources of one kind that
    * confer anything.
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
          row.resourceKind === kind && (row.resourceId inSet wanted) &&
          acceptedRow(row),
        )
        .result
        .map(_.toList.flatMap(_.toGrant))

  /**
    * Lists the grants over a resource that confer anything, within the caller's
    * transaction, such as after locking it.
    *
    * @param resource
    *   The resource whose grants to list.
    *
    * @return
    *   An action yielding the grants.
    */
  def granted(resource: Resource): DBIO[List[Grant]] = rowsOver(resource)
    .filter(acceptedRow)
    .result
    .map(_.toList.flatMap(_.toGrant))

  /**
    * Resolves the actions a user may take over a resource through the grants
    * reaching them: those of every role they hold that its kind accepts.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param resource
    *   The resource to resolve actions over.
    *
    * @return
    *   An effect producing the actions, none if no grant reaches the user.
    */
  def actions(user: Long, resource: Resource): IO[Set[Action]] =
    db.run(actionsAt(user, resource))

  /** As [[actions]], in the caller's transaction. */
  private[server] def actionsAt
    (user: Long, resource: Resource)
    : DBIO[Set[Action]] = subjects
    .subjectsAt(user)
    .flatMap(actionsHeld(_, resource))

  /**
    * Checks whether the grants reaching a user let them take an action over a
    * resource.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param resource
    *   The resource to act on.
    *
    * @param action
    *   The action to take.
    *
    * @return
    *   An effect producing whether the user may take it.
    */
  def may
    (
      user: Long,
      resource: Resource,
      action: Action,
    )
    : IO[Boolean] = db.run(mayAt(user, resource, action))

  /** As [[may]], in the caller's transaction. */
  private[server] def mayAt
    (
      user: Long,
      resource: Resource,
      action: Action,
    )
    : DBIO[Boolean] = actionsAt(user, resource).map(action.coveredBy)

  /**
    * Lists the resources of one kind over which the grants reaching a user let
    * them take an action.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @param action
    *   The action to take.
    *
    * @return
    *   An effect producing the identifiers of the resources.
    */
  def accessible(user: Long, kind: String, action: Action): IO[Set[Long]] = db
    .run(subjects.subjectsAt(user).flatMap(accessibleAt(_, kind, action)))

  /**
    * Resolves, in one query, the actions a user may take over every resource of
    * one kind that a grant reaching them names.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @return
    *   An effect producing each resource's identifier mapped to the actions the
    *   user may take over it; resources the user may do nothing to are absent.
    */
  def actionsOver(user: Long, kind: String): IO[Map[Long, Set[Action]]] = db
    .run(actionsOverAt(user, kind))

  /**
    * As [[actionsOver]], in the caller's transaction, so that a host can read
    * them together with what it locks.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param kind
    *   The kind of resource, as the host names it.
    *
    * @return
    *   An action yielding each resource's identifier mapped to the actions.
    */
  def actionsOverAt(user: Long, kind: String): DBIO[Map[Long, Set[Action]]] =
    subjects.subjectsAt(user).flatMap(actionsOverOf(_, kind))

  /**
    * Finds every user whom grants letting their holders take an action over a
    * resource reach: its personal grantees, the members of any group they are
    * granted to or of a group within one, and, if granted to the system,
    * everyone acting for it. The reverse of [[may]].
    *
    * @param resource
    *   The resource whose holders to find.
    *
    * @param action
    *   The action that counts.
    *
    * @return
    *   An effect producing the identifiers of the users.
    */
  def holders
    (
      resource: Resource,
      action: Action = Action.View,
    )
    : IO[Set[Long]] = db.run(holding(resource, action))

  /** As [[holders]], in the caller's transaction. */
  private[server] def holding
    (
      resource: Resource,
      action: Action = Action.View,
    )
    : DBIO[Set[Long]] = granted(resource)
    .map(
      _.filter(grant =>
          action.coveredBy(meaning(resource.kind, Seq(grant.role.name))),
        )
        .map(_.subject),
    )
    .flatMap(subjects.usersOf)

  /**
    * Whoever owns each group, the system first, then people by username, then
    * groups by name; groups nobody owns are absent.
    */
  private[server] def ownersOf
    (groups: Seq[Long])
    : DBIO[Map[Long, List[NamedSubject]]] =
    rowsAt(Resource.groupKind, groups)(owning)
      .flatMap(namedAt(Resource.groupKind, _))
      .map(_.view.mapValues(_.map(_.value)).toMap)

  /**
    * Whoever may take an action over each of some resources of one kind, named
    * with the actions they may take, those holding the highest role first, then
    * the system, people by username and groups by name; resources nobody may
    * act on are absent. In the caller's transaction.
    */
  private[server] def managersAt
    (
      kind: String,
      ids: Seq[Long],
      action: Action,
    )
    : DBIO[Map[Long, List[Permitted[NamedSubject]]]] =
    grantedAt(kind, ids, action).flatMap(namedAt(kind, _))

  /**
    * Names the holders of some grants over resources of one kind, each with the
    * actions their grants there let them take.
    */
  private def namedAt
    (kind: String, holding: List[Grant])
    : DBIO[Map[Long, List[Permitted[NamedSubject]]]] =
    val held = holding.map(_.subject)
    val rank = registry.get(kind).fold((_: Role) => -1)(_.rank)
    for
      people <- subjects.usernames(held.collect { case Subject.User(id) => id })
      named  <- subjects.namesAt(held.collect { case Subject.Group(id) => id })
    yield holding
      .groupBy(_.resource.id)
      .view
      .mapValues(grants =>
        grants
          .groupBy(_.subject)
          .toList
          .map((subject, theirs) =>
            val roles   = theirs.map(_.role)
            val manager = Permitted(
              NamedSubject(
                subject,
                subject match
                  case Subject.User(id)  => people.get(id)
                  case Subject.Group(id) => named.get(id)
                  case Subject.System    => None,
              ),
              meaning(kind, roles.map(_.name)),
            )
            (roles.map(rank).max, manager),
          )
          .sortBy((highest, manager) =>
            (-highest, GrantStore.subjectOrder(manager.value)),
          )
          .map(_._2),
      )
      .toMap

  /**
    * Finds everyone who may address a user: whoever may take [[Action.Edit]]
    * over a group the user belongs to ([[Subjects.enclosing]]), as whatever is
    * addressed to a group reaches the groups within it.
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
      managers <- grantedAt(Resource.groupKind, groups, Action.Edit)
      users    <- subjects.usersOf(managers.map(_.subject).distinct)
    yield users

  /**
    * Grants a user the highest role owning each resource still standing that
    * some subjects alone own, but their own accounts or groups, which the
    * caller holds locked with the resources, as `named` finds them.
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
                      _        <- grant(Grant(
                        resource,
                        Subject.User(user),
                        ownerOf(resource.kind),
                      ))
                    yield Some(resource -> formerly),
                ),
              ),
            ),
        )
        .map(_.flatten),
    )

  /**
    * Lifts an account's suspension once nobody but its user holds a grant over
    * it, as only its managers suspend it, and nobody manages it any more. In
    * the caller's transaction, which should hold the user's row locked.
    */
  private[server] def liftUnlessManaged(account: Long): DBIO[Unit] = rowsOver(
    Resource.user(account),
  ).filterNot(heldBy(_, Subject.User(account)))
    .exists
    .result
    .flatMap(managed =>
      if managed then DBIO.unit
      else tables.suspensions.filter(_.userId === account).delete.unit,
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
    * for it, the groups they may change, those groups' accepted members, and
    * the groups that may change a group they belong to (so that a member may
    * give something to whoever runs their group). Invitees are excluded, as
    * addressing someone gives them something, which needs a relation they
    * agreed to.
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
      groups   <- accessibleAt(acting, Resource.groupKind, Action.Edit)
      admins   <- adminsOf(user)
      existing <- tables
        .groups
        .filter(_.id inSet (groups ++ admins))
        .sortBy(_.id)
        .map(_.id)
        .result
      members <- subjects
        .memberPairs
        .filter(_._1 inSet existing.filter(groups))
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
        groups <- accessibleAt(acting, Resource.groupKind, Action.Edit)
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
            mayAt(user, Resource.group(id), Action.Edit).flatMap(changes =>
              if changes then DBIO.successful(true)
              else adminsOf(user).map(_(id)),
            )
          else DBIO.successful(false),
        )
    case Subject.System => subjects.actsForSystem(user)

  /**
    * The groups that may change a group the user belongs to, directly or
    * through other groups: those that run the user's groups, whom the user may
    * address, though not their members.
    */
  private def adminsOf(user: Long): DBIO[Set[Long]] =
    for
      groups   <- subjects.enclosingAt(user)
      managers <- grantedAt(Resource.groupKind, groups, Action.Edit)
    yield managers.map(_.subject).collect { case Subject.Group(id) => id }.toSet

  /** The actions any of some subjects may take over a resource. */
  private[server] def actionsHeld
    (
      subjects: Seq[Subject],
      resource: Resource,
    )
    : DBIO[Set[Action]] = ifAny(subjects)(Set.empty[Action]): held =>
    reaching(held)
      .filter(matching(resource))
      .map(_.role)
      .result
      .map(meaning(resource.kind, _))

  /**
    * The resources of one kind over which any of some subjects may take an
    * action.
    */
  private[server] def accessibleAt
    (
      subjects: Seq[Subject],
      kind: String,
      action: Action,
    )
    : DBIO[Set[Long]] = ifAny(subjects)(Set.empty[Long]): held =>
    reaching(held)
      .filter(covering(_, kind, action))
      .map(_.resourceId)
      .distinct
      .result
      .map(_.toSet)

  /**
    * The actions any of some subjects may take over each resource of one kind
    * that a grant names, leaving out those they may do nothing to.
    */
  private[server] def actionsOverOf
    (subjects: Seq[Subject], kind: String)
    : DBIO[Map[Long, Set[Action]]] = ifAny(subjects)(
    Map.empty[Long, Set[Action]],
  ): held =>
    reaching(held)
      .filter(_.resourceKind === kind)
      .map(row => (row.resourceId, row.role))
      .result
      .map(rows =>
        rows
          .groupMap(_._1)(_._2)
          .view
          .mapValues(meaning(kind, _))
          .filter(_._2.nonEmpty)
          .toMap,
      )

  /**
    * Lists the grants letting their holders take an action over several
    * resources of one kind, in the caller's transaction.
    */
  private[server] def grantedAt
    (
      kind: String,
      ids: Seq[Long],
      action: Action,
    )
    : DBIO[List[Grant]] = rowsAt(kind, ids)(covering(_, kind, action))

  /** The grants over some resources of one kind whose rows pass a filter. */
  private def rowsAt
    (kind: String, ids: Seq[Long])
    (passing: tables.Grants => Rep[Boolean])
    : DBIO[List[Grant]] = ifAny(ids.distinct)(List.empty[Grant]): wanted =>
    tables
      .grants
      .filter(row =>
        row.resourceKind === kind && (row.resourceId inSet wanted) &&
        passing(row),
      )
      .result
      .map(_.toList.flatMap(_.toGrant))

  /** The actions some roles mean over resources of a kind, together. */
  private def meaning(kind: String, roles: Iterable[String]): Set[Action] =
    registry
      .get(kind)
      .fold(Set.empty[Action])(known =>
        roles.toSet.flatMap(role => known.actionsOf(Role(role))),
      )

  /** The highest role owning resources of a registered kind. */
  private def ownerOf(kind: String): Role =
    val known = registry(kind)
    known.owning.maxBy(known.rank)

  /** Whether a grant row's role is accepted by its resource's kind. */
  private def acceptedRow(row: tables.Grants): Rep[Boolean] =
    anyKind(row)(_.roles.map(_._1))

  /** Whether a grant row's role owns its resource. */
  private def owning(row: tables.Grants): Rep[Boolean] = anyKind(row)(_.owning)

  /**
    * Whether a grant row's resource is of a registered kind, and its role among
    * those the kind names.
    */
  private def anyKind
    (row: tables.Grants)
    (roles: ResourceKind => Seq[Role])
    : Rep[Boolean] = registry
    .values
    .map(known =>
      row.resourceKind === known.name &&
      (row.role inSet roles(known).map(_.name)),
    )
    .reduceOption(_ || _)
    .getOrElse(LiteralColumn(false))

  /** Whether a grant row is over a resource of a kind and lets its holder act. */
  private def covering
    (
      row: tables.Grants,
      kind: String,
      action: Action,
    )
    : Rep[Boolean] = row.resourceKind === kind &&
    (row.role inSet
      registry.get(kind).toSeq.flatMap(_.rolesWith(action)).map(_.name))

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

  /**
    * Checks and indexes the kinds a store registers: groups, accounts and the
    * host's own.
    */
  private def registry(kinds: Seq[ResourceKind]): Map[String, ResourceKind] =
    val all = Seq(ResourceKind.Group, ResourceKind.User) ++ kinds
    all
      .groupBy(_.name)
      .foreach((name, same) =>
        require(
          same.size == 1,
          s"Two kinds of resource are named `$name`.",
        ),
      )
    all.foreach: kind =>
      val roles = kind.roles.map(_._1.name)
      require(
        kind.name.nonEmpty,
        "A kind of resource has no name.",
      )
      require(
        roles.distinct.size == roles.size,
        s"Resources of kind `${ kind.name }` name a role twice.",
      )
      kind
        .roles
        .flatMap(_._2)
        .find(action => !Action.fromCode(action.code).contains(action))
        .foreach(action =>
          throw IllegalArgumentException(
            s"Resources of kind `${ kind.name }` name an action that cannot " +
              s"be read back from `${ action.code }`.",
          ),
        )
      kind
        .roles
        .flatMap(_._2)
        .find(action => !Action.fromCode(action.code).contains(action))
        .foreach(action =>
          throw IllegalArgumentException(
            s"Resources of kind `${ kind.name }` name an action that cannot " +
              s"be read back from `${ action.code }`.",
          ),
        )
      require(
        kind.owning.nonEmpty,
        s"No role owns resources of kind `${ kind.name }`.",
      )
      roles
        .find(AuthTables.formerLevels.contains)
        .foreach(former =>
          throw IllegalArgumentException(
            s"No role may be named `$former`, as a level of access once was.",
          ),
        )
    all.map(kind => kind.name -> kind).toMap
