package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, Gated, Grant, Group, GroupDetails, Invitation, Invitee,
  InviteResult, InviteStatus, JoinableGroup, LinkTarget, ManagedGroup,
  Membership, NamedSubject, Permitted, Resource, ResourceKind, Role, Subject,
  User,
}
import java.sql.SQLException
import slick.dbio.DBIO

/**
  * A store of user groups, their memberships, invitations and requests to join.
  *
  * A group is a resource ([[Resource.group]]), and grants over it decide who
  * manages it ([[ResourceKind.Group]]): [[Action.View]] to see who is in it,
  * [[Action.Edit]] to change that and the group itself, and [[Action.Delete]]
  * to delete it, while sharing it is done by [[SharingService]] as for any
  * resource. Its creator first holds [[Role.Owner]]. To anyone who may not take
  * the action asked for, a group is reported missing. Its direct members see
  * it, its owners, one another and its member groups, by name, but only its
  * managers see who is invited or asking to join. Nobody joins without both
  * their own and a manager's agreement: by accepting an invitation, by having a
  * request admitted, or by following an invite link. A request may only be made
  * of a group the asker can see, a public one or one within a group they are a
  * member of; any other is reported as missing.
  *
  * A group may be a member of other groups, which is all that puts one group
  * inside another: invited by someone who may change the group it would join,
  * it joins once someone who may change it accepts, or at once if the inviter
  * may change both. Either side's managers may end it. A group's members belong
  * to every group enclosing it, directly or through other groups, and no group
  * is ever within itself; every walk visits each group once all the same.
  *
  * Every change to a group's members, invitations, requests or invite link
  * first locks the group's row, as its check-then-insert races under
  * `READ COMMITTED` otherwise. Any new change of this kind must take the same
  * lock. Several groups are locked in one statement in ascending order of
  * identifier, so that two transactions cannot deadlock. A group gaining a
  * member group also locks every group enclosing it (see `lockEnclosing`), so
  * that changes which would between them close a cycle never run at once.
  *
  * @param tables
  *   The tables to store the groups in.
  *
  * @param db
  *   The database to run queries against.
  *
  * @param grants
  *   The store of grants, which decide who manages each group, and whose
  *   [[Subjects]] decide whom each user acts as. Pass the services the same.
  *
  * @param cascade
  *   The hook deleting the host's rows for groups about to be deleted, run in
  *   the same transaction before the groups go. The groups' grants are revoked
  *   by this store.
  *
  * @param resources
  *   The lookup of a resource's name that locks its row until the transaction
  *   ends, yielding `None` for a missing resource, as for [[LinkService]]. A
  *   deleted group's resources pass to whoever deleted it under these locks.
  *   Groups are looked up by this store itself (see [[named]]). The default
  *   locks nothing and finds every resource.
  */
final class GroupStore
  (
    tables: AuthTables,
    db: Transactor,
    val grants: GrantStore,
    cascade: Seq[Subject] => DBIO[Unit] = _ => DBIO.unit,
    resources: Resource => DBIO[Option[String]] = GroupStore.everywhere,
  ):

  /**
    * A store of groups with no cascade, finding every resource, whose users act
    * as themselves and their groups alone.
    *
    * @param tables
    *   The tables to store the groups in.
    *
    * @param db
    *   The database to run queries against.
    */
  def this(tables: AuthTables, db: Transactor) =
    this(tables, db, GrantStore(tables, db))

  import tables.profile.api.*

  private type Pairs = Query[(Rep[Long], Rep[Long]), (Long, Long), Seq]

  private val subjects = grants.subjects

  private val links = LinkStore(tables)

  // Each group paired with its invitees of one kind.
  private def inviteesOfKind(kind: String): Pairs = tables
    .invitations
    .filter(_.inviteeKind === kind)
    .map(row => (row.groupId, row.inviteeId))

  private val memberPairs: Pairs = subjects.memberPairs

  private val invitationPairs: Pairs = inviteesOfKind(Subject.userKind)

  private val requestPairs: Pairs = tables
    .requests
    .map(row => (row.groupId, row.userId))

  private val memberGroupPairs: Pairs = subjects.memberGroupPairs

  private val memberOfPairs: Pairs = subjects.memberOfPairs

  private val groupInvitationPairs: Pairs = inviteesOfKind(Subject.groupKind)

  /**
    * The lookup of a resource's name that locks its row: a group's or an
    * account's by this store, and any other by the host's `resources`. Pass
    * this to [[SharingService]] and [[LinkService]], so that groups and
    * accounts are shared like the host's resources.
    */
  val named: Resource => DBIO[Option[String]] = resource =>
    if resource.kind == Resource.groupKind then
      lock(Seq(resource.id)).map(_.headOption.map(_.name))
    else if resource.kind == Resource.userKind then
      tables.lockUser(resource.id).map(_.map(_.username))
    else resources(resource)

  /**
    * Lists the groups a user manages, those over which they may take
    * [[Action.View]], each with the actions they may take, direct members,
    * invitees, applicants, member groups, groups invited, the groups it is a
    * member of and, for those they may change, invite link.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the groups, in order of creation.
    */
  def managed(user: Long): IO[List[ManagedGroup]] = db.run:
    for
      acting <- subjects.subjectsAt(user)
      held   <- grants.actionsOverOf(acting, Resource.groupKind)
      groups <- rowsOf(held.keys.toSeq)
      ids = groups.map(_.id)
      enrolled <- namedIn(memberPairs, memberGroupPairs, ids)
      invited  <- namedIn(
        invitationPairs,
        groupInvitationPairs,
        ids,
      )
      applicants <- usersIn(requestPairs, ids)
      codes      <- links.toGroups(ids)
      within     <- groupsIn(memberOfPairs, ids)
    yield groups
      .map(group =>
        val access = held(group.id)
        ManagedGroup(
          group.toGroup,
          access,
          enrolled.getOrElse(group.id, List.empty),
          invited.getOrElse(group.id, List.empty),
          applicants.getOrElse(group.id, List.empty),
          codes.get(group.id).filter(_ => Action.Edit.coveredBy(access)),
          within.getOrElse(group.id, List.empty),
        ),
      )
      .toList

  /**
    * The groups each of some groups is paired with, by name; groups with none
    * are absent.
    */
  private def groupsIn
    (pairs: Pairs, groups: Seq[Long])
    : DBIO[Map[Long, List[Group]]] = ifAny(groups)(Map.empty): shown =>
    pairs
      .filter(_._1 inSet shown)
      .join(tables.groups)
      .on(_._2 === _.id)
      .map((pair, group) => (pair._1, group))
      .result
      .map(GroupStore.groupsBy)

  /**
    * The users and groups some groups are paired with, named: users by
    * username, then groups by name.
    */
  private def namedIn
    (
      users: Pairs,
      groups: Pairs,
      ids: Seq[Long],
    )
    : DBIO[Map[Long, List[NamedSubject]]] =
    for
      people <- usersIn(users, ids)
      inner  <- groupsIn(groups, ids)
    yield ids
      .map(id =>
        id ->
          (people.getOrElse(id, List.empty).map(GroupStore.namedUser) ++
            inner.getOrElse(id, List.empty).map(GroupStore.namedGroup)),
      )
      .filter(_._2.nonEmpty)
      .toMap

  /** The rows of some groups, in ascending order. */
  private def rowsOf(groups: Seq[Long]): DBIO[Seq[GroupRow]] =
    ifAny(groups)(Seq.empty[GroupRow]): wanted =>
      tables.groups.filter(_.id inSet wanted).sortBy(_.id).result

  /**
    * Lists the groups a user is directly a member of, each with its owners, its
    * direct members and the groups enclosing it, which the user belongs to
    * through it. Those have no membership of their own, as the user cannot
    * leave a group they never joined, and their members stay unseen.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the memberships.
    */
  def memberships(user: Long): IO[List[Membership]] = db.run:
    for
      joined <- membershipsOf(user).map(_._2).sortBy(_.id).result
      ids = joined.map(_.id)
      enrolled <- namedIn(memberPairs, memberGroupPairs, ids)
      owners   <- grants.ownersOf(ids)
      outer    <- subjects.climbs(ids)
      named    <- rowsOf(outer.values.flatten.toSeq.distinct).map(
        _.map(row => row.id -> row).toMap,
      )
    yield joined
      .map(group =>
        Membership(
          group.toGroup,
          owners.getOrElse(group.id, List.empty),
          enrolled.getOrElse(group.id, List.empty),
          GroupStore.above(group.id, outer).flatMap(named.get).map(_.toGroup),
        ),
      )
      .toList

  /** The direct members of each group, by username; empty groups are absent. */
  private def usersIn
    (pairs: Pairs, groups: Seq[Long])
    : DBIO[Map[Long, List[User]]] = ifAny(groups)(Map.empty): shown =>
    pairs
      .filter(_._1 inSet shown)
      .join(tables.users)
      .on(_._2 === _.id)
      .map((pair, user) => (pair._1, user))
      .result
      .map(GroupStore.byGroup)

  /** Never asks the database about no groups. */
  private def pairsIn
    (pairs: Pairs, groups: Seq[Long])
    : DBIO[Seq[(Long, Long)]] =
    ifAny(groups)(Seq.empty)(shown => pairs.filter(_._1 inSet shown).result)

  private def groupsWith(pairs: Pairs, user: Long): DBIO[Set[Long]] = pairs
    .filter(_._2 === user)
    .map(_._1)
    .result
    .map(_.toSet)

  /**
    * Lists the pending invitations a user may answer: those sent to them, and
    * those sent to the groups they may change. Invitations sent to the accounts
    * they manage are listed with those accounts instead.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the invitations in order of sending, each with its
    *   group, whom it invites and whoever sent it.
    */
  def invitations(user: Long): IO[List[Invitation]] = db.run:
    for
      acting   <- subjects.subjectsAt(user)
      editable <- grants.accessibleAt(acting, Resource.groupKind, Action.Edit)
      found    <- invitationsTo(
        Subject.User(user) +: editable.toSeq.sorted.map(Subject.Group(_)),
      )
    yield found.map(_._2)

  /**
    * The pending invitations sent to each of some users, in order of sending;
    * users with none are absent. In the caller's transaction.
    */
  private[server] def invitationsOf
    (users: Seq[Long])
    : DBIO[Map[Long, List[Invitation]]] = invitationsTo(
    users.distinct.map(Subject.User(_)),
  ).map(_.groupMap(_._1.id)(_._2))

  /**
    * The pending invitations sent to some users and groups, in order of
    * sending, each beside whom it invites.
    */
  private def invitationsTo
    (invitees: Seq[Subject])
    : DBIO[List[(Subject, Invitation)]] =
    val people = invitees.collect { case Subject.User(id) => id }
    val groups = invitees.collect { case Subject.Group(id) => id }
    ifAny(invitees)(List.empty[(Subject, Invitation)]): _ =>
      for
        rows <- tables
          .invitations
          .filter(row =>
            (row.inviteeKind === Subject.userKind &&
            (row.inviteeId inSet people)) ||
            (row.inviteeKind === Subject.groupKind &&
            (row.inviteeId inSet groups)),
          )
          .join(tables.groups)
          .on(_.groupId === _.id)
          .joinLeft(tables.users)
          .on(_._1.inviterId === _.id)
          .sortBy(_._1._1.id)
          .result
        named <- subjects.namesOf(rows.flatMap(_._1._1.invitee))
      yield rows
        .toList
        .flatMap { case ((invitation, group), inviter) =>
          invitation
            .invitee
            .map(invitee =>
              invitee -> Invitation(
                invitation.id,
                group.toGroup,
                NamedSubject(invitee, named.get(invitee)),
                inviter.fold(Gated.Absent)(row => Gated.Shown(row.toUser)),
              ),
            )
        }

  /**
    * Lists the groups a user may ask to join: every public group and every
    * group within one they are a member of, except those they manage, belong to
    * or are invited to. Groups they have asked to join are always included, so
    * they can withdraw the request. Of the groups each is a member of, those
    * the user cannot see are withheld.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the groups by name, each with its owners and whether
    *   the user has asked already.
    */
  def joinable(user: Long): IO[List[JoinableGroup]] = db.run:
    for
      direct   <- subjects.directOf(user)
      nested   <- subjects.within(direct)
      acting   <- subjects.subjectsAt(user)
      managing <- grants.accessibleAt(acting, Resource.groupKind, Action.Edit)
      asked    <- groupsWith(requestPairs, user)
      invited  <- groupsWith(invitationPairs, user)
      found    <- findable(nested ++ asked).sortBy(_.name).result
      joined  = direct.toSet
      offered = found.filterNot(group =>
        joined(group.id) || invited(group.id) || managing(group.id),
      )
      owners <- grants.ownersOf(offered.map(_.id))
      outer  <- groupsIn(memberOfPairs, offered.map(_.id))
      // The groups they joined are within too, as a walk includes its roots.
      seen = nested ++ offered.map(_.id)
    yield offered
      .map(group =>
        JoinableGroup(
          group.toGroup,
          owners.getOrElse(group.id, List.empty),
          asked(group.id),
          outer.getOrElse(group.id, List.empty).filter(above => seen(above.id)),
        ),
      )
      .toList

  private def findable(groups: Set[Long]) = tables
    .groups
    .filter(group => group.public || (group.id inSet groups))

  /**
    * Names groups, for a host to say whom something was addressed to.
    *
    * @param groups
    *   The identifiers of the groups.
    *
    * @return
    *   An effect producing the name of each group that still exists, by
    *   identifier.
    */
  def names(groups: Seq[Long]): IO[Map[Long, String]] =
    db.run(subjects.namesAt(groups))

  /**
    * Creates a group, owned by its creator, and a member from the start of each
    * group its details name.
    *
    * @param user
    *   The identifier of the creator.
    *
    * @param details
    *   The group's name, and the groups it is a member of, each of which the
    *   creator must be able to change.
    *
    * @return
    *   An effect producing the stored group.
    */
  def create(user: Long, details: GroupDetails): IO[Group] =
    val outer = details.memberOf.distinct
    // Locked so that none can be deleted from under its new member. Nothing is
    // within a new group, so it can enclose none of them.
    holding(outer): held =>
      for
        _  <- DBIO.seq(outer.map(ensureOuter(held, user, _))*)
        id <- tables.groups.returning(tables.groups.map(_.id)) +=
          GroupRow(0, details.name)
        _ <- grants.grant(Grant(
          Resource.group(id),
          Subject.User(user),
          Role.Owner,
        ))
        _ <- addMemberGroups(outer.map((_, id)))
      yield Group(id, details.name)

  /**
    * Renames a group.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param id
    *   The identifier of the group.
    *
    * @param name
    *   The group's new name.
    */
  def rename(user: Long, id: Long, name: String): IO[Unit] = managing(user, id):
    tables.groups.filter(_.id === id).map(_.name).update(name).unit

  /**
    * Deletes a group the user owns, with its memberships, invitations,
    * requests, links, grants and the host's rows. Its member groups are not
    * deleted: each becomes a member of every group the deleted group was a
    * member of, so that their members still belong there. Whatever the deleted
    * group alone owned passes to the user, so that nothing is left without an
    * owner.
    *
    * Locks are taken in the order sharing and account deletion take them: the
    * resources the group owns (through `resources`, found before the group is
    * locked, and any found since locked after), then the user's row, then the
    * group and those around it. Ownership is checked again under those locks.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param id
    *   The identifier of the group.
    *
    * @return
    *   An effect producing each resource passed to the user, with everyone its
    *   grants reached before.
    */
  def delete(user: Long, id: Long): IO[List[(Resource, Set[Long])]] = db.run(
    (
      for
        acting  <- subjects.subjectsAt(user)
        guessed <- doomedAt(acting, id)
        locked  <- lockResources(guessed, Set.empty)
        _       <- tables.lockUser(user)
        _       <- lockAround(guessed, Set.empty)
        doomed  <- doomedAt(acting, id)
        _       <- refuseUnless(
          doomed.nonEmpty,
          AuthRefusal.GroupMissing,
        )
        _      <- lockResources(doomed, locked)
        handed <- grants.handOver(
          user,
          doomed.map(Subject.Group(_)),
          named,
        )
        _ <- lift(doomed)
        _ <- deleteGroups(doomed)
      yield handed
    ).transactionally,
  )

  /** The group, if it exists and the subjects may delete it, or nothing. */
  private def doomedAt(subjects: Seq[Subject], group: Long): DBIO[Seq[Long]] =
    for
      level <- grants.actionsHeld(subjects, Resource.group(group))
      found <- tables.groups.filter(_.id === group).exists.result
    yield
      if found && Action.Delete.coveredBy(level) then Seq(group) else Seq.empty

  /**
    * Locks groups about to be deleted with the groups directly around them,
    * their member groups and the groups they are members of, reading those
    * again under the locks until none has joined them since.
    */
  private def lockAround(groups: Seq[Long], locked: Set[Long]): DBIO[Unit] =
    edgesAt(groups).flatMap: edges =>
      val fresh =
        (groups ++ edges.flatMap((outer, member) => Seq(outer, member)))
          .distinct
          .filterNot(locked)
      if fresh.isEmpty then DBIO.unit
      else lock(fresh).flatMap(_ => lockAround(groups, locked ++ fresh))

  /**
    * Every membership of one group in another that some groups are either side
    * of, each the outer group and then its member.
    */
  private def edgesAt(groups: Seq[Long]): DBIO[Seq[(Long, Long)]] =
    ifAny(groups)(Seq.empty): some =>
      memberGroupPairs
        .filter(pair => (pair._1 inSet some) || (pair._2 inSet some))
        .result

  /**
    * Makes every surviving member group of a doomed group a member of each
    * surviving group the doomed one was within through doomed groups alone, so
    * that it keeps its place among those that remain. Callers must hold the
    * doomed groups and those around them locked (see [[lockAround]]).
    */
  private def lift(doomed: Seq[Long]): DBIO[Unit] =
    for
      edges <- edgesAt(doomed)
      lifted = GroupStore.bridged(doomed.toSet, edges)
      held <- ifAny(lifted.map(_._2).toSeq)(Seq.empty[(Long, Long)]): moved =>
        memberGroupPairs.filter(_._2 inSet moved).result
      _ <- addMemberGroups((lifted -- held).toSeq.sorted)
    yield ()

  /**
    * Stores memberships of one group in another, each the outer group and then
    * its member, which the caller has checked are not stored already.
    */
  private def addMemberGroups(pairs: Seq[(Long, Long)]): DBIO[Unit] =
    ifAny(pairs)(()): some =>
      (tables.members ++=
        some.map((group, member) => MemberRow.of(group, Subject.Group(member))))
        .unit

  /**
    * Invites a user or a group to a group. Inviting a member or invitee changes
    * nothing. Inviting anyone the user may agree for (see [[consentsFor]]):
    * themselves, an account or group they may change, joins at once, as does
    * inviting a user who asked to join. An unknown username is refused as such,
    * so callers can tell which names were mistyped; only a group the user can
    * see may be invited (one they manage, belong to, or may ask to join), and
    * any other is missing. A group that encloses the other already would be
    * within itself, and is refused.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    *
    * @param invitee
    *   The user, by username, or the group, by identifier, to invite.
    *
    * @return
    *   An effect producing whom it invited, what came of it, and the invitation
    *   sent, if any.
    */
  def invite(user: Long, group: Long, invitee: Invitee): IO[Offer] = untangled(
    db.run(
      (
        for
          held <- invitee match
            case Invitee.User(_)   => lock(Seq(group))
            case Invitee.Group(id) => lockEnclosing(group, id)
          _     <- ensureMay(held, user, group, Action.Edit)
          named <- invitee match
            case Invitee.User(typed) =>
              val username = typed.trim
              tables
                .users
                .filter(_.usernameKey === Username.key(username))
                .result
                .headOption
                .flatMap(required(_, AuthRefusal.UserMissing(username)))
                .map(GroupStore.namedRow)
            case Invitee.Group(id) =>
              for
                row <- required(
                  held.find(_.id == id),
                  AuthRefusal.GroupMissing,
                )
                seen <- mayName(user, row)
                _    <- refuseUnless(seen, AuthRefusal.GroupMissing)
                _    <- ensureOutside(group, id)
              yield GroupStore.namedGroup(row.toGroup)
          offered <- offer(user, group, named.subject)
        yield Offer(
          InviteResult(named, offered._2),
          offered._1,
        )
      ).transactionally,
    ),
  )

  /**
    * Runs a transaction again, a few times, whenever the database rolled it
    * back to break a deadlock: joins made at once lock the groups above them as
    * they find them, so two may each wait for the other, and the one rolled
    * back then sees what the other did.
    */
  private def untangled[X](run: IO[X], attempts: Int = 5): IO[X] = run
    .recoverWith:
      case error if attempts > 1 && GroupStore.rolledBack(error) =>
        untangled(run, attempts - 1)

  /**
    * Locks a group about to gain a member, as [[lockEnclosing]] does for a
    * group joining it, or the group alone for a user.
    */
  private def lockFor(group: Long, member: Subject): DBIO[Seq[GroupRow]] =
    member match
      case Subject.Group(id) => lockEnclosing(group, id)
      case _                 => lock(Seq(group))

  /**
    * Locks a group about to gain a member group, that member, and every group
    * enclosing the first, reading those again under the locks until none has
    * come to enclose it since. Two changes that would between them put a group
    * within itself then never run at once: each holds the other's member
    * locked, whichever commits first.
    *
    * @return
    *   An action yielding the rows of the two groups that exist.
    */
  private def lockEnclosing(group: Long, member: Long): DBIO[Seq[GroupRow]] =
    def grow(locked: Set[Long]): DBIO[Unit] = subjects
      .enclosure(Seq(group))
      .flatMap: outer =>
        val fresh = ((outer + member) -- locked).toSeq
        if fresh.isEmpty then DBIO.unit
        else lock(fresh).flatMap(_ => grow(locked ++ fresh))
    grow(Set.empty).flatMap(_ => rowsOf(Seq(group, member).distinct))

  /**
    * Whether a user can see a group well enough to invite it: they hold some
    * access over it, or may ask to join it ([[maySee]]).
    */
  private def mayName(user: Long, group: GroupRow): DBIO[Boolean] =
    actionsAt(user, group.id).flatMap(level =>
      if level.nonEmpty then DBIO.successful(true) else maySee(user, group),
    )

  /**
    * Refuses to make a group a member of another it encloses already, or of
    * itself. Callers must hold the groups locked (see [[lockEnclosing]]).
    */
  private def ensureOutside(group: Long, member: Long): DBIO[Unit] = subjects
    .enclosure(Seq(group))
    .flatMap(outer =>
      refuseUnless(
        !outer(member),
        AuthRefusal.GroupInsideItself,
      ),
    )

  /**
    * Refuses to make a member of a group anything that would put it within
    * itself.
    */
  private def ensureFits(group: Long, member: Subject): DBIO[Unit] =
    member match
      case Subject.Group(id) => ensureOutside(group, id)
      case _                 => DBIO.unit

  /**
    * Accepts an invitation, making its invitee a member of the group, for
    * anyone who may agree for the invitee (see [[consentsFor]]); to anyone else
    * it is missing. A group that came to enclose the other meanwhile is
    * refused, and stays invited.
    *
    * @param user
    *   The identifier of the user invited, or of someone who may change the
    *   account or group invited.
    *
    * @param invitation
    *   The identifier of the invitation.
    */
  def accept(user: Long, invitation: Long): IO[Unit] = untangled(db.run((for
    (row, invitee) <- answerableAt(user, invitation)
    _              <- lockFor(row.groupId, invitee)
    // Deleted under the locks, which both rechecks and claims the invitation.
    taken <- tables.invitations.filter(_.id === invitation).delete
    _     <- refuseUnless(
      taken == 1,
      AuthRefusal.InvitationMissing,
    )
    _ <- ensureFits(row.groupId, invitee)
    _ <- enrol(row.groupId, invitee)
  yield ()).transactionally))

  /**
    * Declines an invitation, deleting it. Whoever may accept it may decline it.
    * The deletion is a single statement, so a racing acceptance finds nothing.
    *
    * @param user
    *   The identifier of the user invited, or of someone who may change the
    *   account or group invited.
    *
    * @param invitation
    *   The identifier of the invitation.
    */
  def decline(user: Long, invitation: Long): IO[Unit] = db.run((for
    _       <- answerableAt(user, invitation)
    removed <- tables.invitations.filter(_.id === invitation).delete
    _       <- refuseUnless(
      removed == 1,
      AuthRefusal.InvitationMissing,
    )
  yield ()).transactionally)

  /**
    * The invitation and whom it invites, if the user may answer it (see
    * [[consentsFor]]). Missing otherwise.
    */
  private def answerableAt
    (user: Long, invitation: Long)
    : DBIO[(InvitationRow, Subject)] = tables
    .invitations
    .filter(_.id === invitation)
    .result
    .headOption
    .flatMap(found =>
      required(
        found.flatMap(row => row.invitee.map(row -> _)),
        AuthRefusal.InvitationMissing,
      ),
    )
    .flatMap((row, invitee) =>
      consentsFor(user, invitee).flatMap(may =>
        if may then DBIO.successful((row, invitee))
        else DBIO.failed(AuthProblem(AuthRefusal.InvitationMissing)),
      ),
    )

  /**
    * The group an invitation is to and whom it invites, if the user may answer
    * it (see [[accept]]), or `None`.
    */
  private[server] def answerable
    (user: Long, invitation: Long)
    : IO[Option[(Long, Subject)]] = db
    .run(answerableAt(user, invitation).asTry)
    .map(_.toOption.map((row, invitee) => (row.groupId, invitee)))

  /**
    * Whether a user may agree for a user or group to join a group, or to leave
    * it: as that user, or as someone who may change the resource managing it,
    * the user's account or the group itself ([[Subject.resource]]).
    */
  private def consentsFor(user: Long, subject: Subject): DBIO[Boolean] =
    subject match
      case Subject.User(id) if id == user => DBIO.successful(true)
      case _                              => subject
          .resource
          .fold(DBIO.successful(false))(resource =>
            grants.mayAt(user, resource, Action.Edit),
          )

  /**
    * Whoever may answer an invitation sent to a user or group: the user, and
    * whoever may change their account or the group.
    *
    * @param invitee
    *   The user or group invited.
    *
    * @return
    *   An effect producing the users' identifiers.
    */
  private[server] def answerersFor(invitee: Subject): IO[Set[Long]] = db.run:
    invitee
      .resource
      .fold(DBIO.successful(Set.empty[Long]))(resource =>
        grants
          .grantedAt(
            resource.kind,
            Seq(resource.id),
            Action.Edit,
          )
          .flatMap(holding => subjects.usersOf(holding.map(_.subject).distinct)),
      )
      .map(answerers =>
        invitee match
          case Subject.User(id) => answerers + id
          case _                => answerers,
      )

  /**
    * Whom a change to a group's membership in another concerns: everyone who
    * sees anything of either, among them everyone within the member group, who
    * now belongs to the other or no longer does.
    */
  private[server] def memberGroupsChanged
    (group: Long, member: Long)
    : IO[Affected] = surroundings(Seq(group, member)).map(around =>
    Affected.Groups(
      Audience.People(around.people),
      around.enclosing,
    ),
  )

  /**
    * Makes a user who may change a group a member of it, doing nothing if they
    * are one.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param group
    *   The identifier of the group.
    */
  def join(user: Long, group: Long): IO[Unit] =
    managing(user, group)(enrol(group, Subject.User(user)))

  /**
    * Asks for a user to join a group they can see, for its managers to admit or
    * decline. Asking twice or as a member changes nothing; asking when invited
    * accepts, and asking to join a group one may change joins.
    *
    * @param user
    *   The identifier of the user asking.
    *
    * @param group
    *   The identifier of the group.
    */
  def request(user: Long, group: Long): IO[Unit] = holding(Seq(group)): held =>
    for
      row <- required(
        held.headOption,
        AuthRefusal.GroupMissing,
      )
      level <- actionsAt(user, group)
      ready <-
        if Action.Edit.coveredBy(level) then DBIO.successful(true)
        else invitationTo(group, Subject.User(user)).exists.result
      _ <- if ready then enrol(group, Subject.User(user)) else ask(row, user)
    yield ()

  /**
    * Withdraws a user's request to join a group, doing nothing if there is
    * none.
    *
    * @param user
    *   The identifier of the user.
    *
    * @param group
    *   The identifier of the group.
    */
  def withdraw(user: Long, group: Long): IO[Unit] =
    holding(Seq(group))(_ => requestFrom(group, user).delete.unit)

  /**
    * Admits an applicant to a group. Admitting a member changes nothing, and
    * anyone else who has not asked is refused.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    *
    * @param applicant
    *   The identifier of the applicant.
    */
  def admit(user: Long, group: Long, applicant: Long): IO[Unit] =
    managing(user, group):
      for
        present <- memberRow(group, Subject.User(applicant)).exists.result
        asked   <- requestFrom(group, applicant).exists.result
        _       <-
          if present then DBIO.unit
          else if asked then enrol(group, Subject.User(applicant))
          else DBIO.failed(AuthProblem(AuthRefusal.RequestMissing))
      yield ()

  /**
    * Makes a group public, so anyone can find it and ask to join, or private.
    * Pending requests stand either way.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    *
    * @param public
    *   Whether the group is to be public.
    */
  def setPublic(user: Long, group: Long, public: Boolean): IO[Unit] =
    managing(user, group):
      tables.groups.filter(_.id === group).map(_.public).update(public).unit

  /**
    * Gives a group an invite link unless it has one.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    *
    * @return
    *   An effect producing the link's code.
    */
  def link(user: Long, group: Long): IO[String] =
    managing(user, group)(links.ensure(user, LinkTarget.Joining(group)))

  /**
    * Replaces a group's invite link with one of a new code.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    *
    * @return
    *   An effect producing the new code.
    */
  def relink(user: Long, group: Long): IO[String] =
    managing(user, group)(links.renew(user, LinkTarget.Joining(group)))

  /**
    * Turns off a group's invite link.
    *
    * @param user
    *   The identifier of a user who may change the group.
    *
    * @param group
    *   The identifier of the group.
    */
  def unlink(user: Long, group: Long): IO[Unit] =
    managing(user, group)(links.delete(LinkTarget.Joining(group)))

  /**
    * Enrols a user in the group a link leads to, provided it still does once
    * the group is locked. Composes into the caller's transaction.
    */
  private[server] def follow
    (user: Long, group: Long, code: String)
    : DBIO[Unit] =
    for
      _     <- lock(Seq(group))
      found <- links.find(code)
      _     <-
        if found.flatMap(_._1.target).contains(LinkTarget.Joining(group)) then
          enrol(group, Subject.User(user))
        else DBIO.failed(AuthProblem(AuthRefusal.LinkMissing))
    yield ()

  /** A group's name and whether the user is a member, or `None` if missing. */
  private[server] def glance
    (user: Long, group: Long)
    : DBIO[Option[(String, Boolean)]] = tables
    .groups
    .filter(_.id === group)
    .map(row => (row.name, memberRow(group, Subject.User(user)).exists))
    .result
    .headOption

  /**
    * Who sees anything of some groups and what their members belong to through
    * them. Missing groups concern nobody, so ask before deleting.
    */
  private[server] def surroundings
    (groups: Seq[Long])
    : IO[GroupStore.Surroundings] = db.run:
    for
      rows <- rowsOf(groups.distinct)
      ids = rows.map(_.id)
      holding    <- grants.grantedAt(Resource.groupKind, ids, Action.View)
      managers   <- subjects.usersOf(holding.map(_.subject).distinct)
      enclosing  <- subjects.enclosure(ids)
      enrolled   <- pairsIn(memberPairs, enclosing.toSeq)
      invitees   <- pairsIn(invitationPairs, ids)
      applicants <- pairsIn(requestPairs, ids)
      beneath    <- subjects.membersBeneath(ids)
      direct = ids.toSet
    yield GroupStore.Surroundings(
      managers,
      enrolled.collect { case (group, user) if direct(group) => user }.toSet,
      managers ++ (enrolled ++ invitees ++ applicants).map(_._2) ++ beneath,
      rows.exists(_.public),
      enclosing,
    )

  /**
    * Whom a change to the grants over a resource concerns: for a group,
    * everyone who sees anything of it, as its owners are shown to its members,
    * and otherwise whoever the host decides.
    */
  private[server] def grantsChanged
    (resource: Resource, formerly: Set[Long])
    : IO[Affected] =
    if resource.kind == Resource.groupKind then
      surroundings(Seq(resource.id)).map(around =>
        Affected.Groups(
          Audience.People(around.people ++ formerly),
          around.enclosing,
        ),
      )
    else if resource.kind == Resource.userKind then
      db.run(grants.holding(resource))
        .map(managers => Affected.Accounts(managers ++ formerly + resource.id))
    else IO.pure(Affected.Grants(resource, formerly))

  /**
    * The groups whose surroundings deleting this one would change: the group,
    * its member groups and the groups it is a member of, or nothing if it would
    * fail.
    */
  private[server] def aroundDoomed(user: Long, group: Long): IO[Seq[Long]] = db
    .run:
      for
        acting <- subjects.subjectsAt(user)
        doomed <- doomedAt(acting, group)
        edges  <- edgesAt(doomed)
        // Groups that invited a doomed one lose an invitee.
        inviting <- ifAny(doomed)(Seq.empty[Long])(gone =>
          tables
            .invitations
            .filter(row =>
              row.inviteeKind === Subject.groupKind &&
              (row.inviteeId inSet gone),
            )
            .map(_.groupId)
            .result,
        )
      yield (doomed ++ inviting ++
        edges.flatMap((outer, member) => Seq(outer, member))).distinct

  /**
    * Whom a change to how a user is shown, such as their name, concerns, as far
    * as groups show them: everyone who sees anything of the groups they are in,
    * invited to or asking to join.
    */
  private[server] def acquaintances(user: Long): IO[Affected] = db
    .run(
      for
        joined  <- subjects.directOf(user)
        invited <- groupsWith(invitationPairs, user)
        asked   <- groupsWith(requestPairs, user)
      yield (joined.toSet ++ invited ++ asked).toSeq,
    )
    .flatMap(surroundings)
    .map(around =>
      Affected.Groups(
        Audience.People(around.people + user),
        around.enclosing,
      ),
    )

  /**
    * Whom a change to who is in, invited to or asking to join some groups
    * concerns: the groups' managers and members, that person, and whoever
    * manages the person's account, who sees what awaits it.
    */
  private[server] def membersChanged
    (groups: Seq[Long], person: Long)
    : IO[Affected] =
    for
      around   <- surroundings(groups)
      managers <- db.run(grants.holding(Resource.user(person)))
    yield around.membersChanged(person, managers)

  /**
    * Takes a user or group out of a group, withdrawing any invitation to it or
    * request to join, for whoever may change the group, or may agree for the
    * one removed (see [[consentsFor]]): a user leaving, someone who may change
    * their account, or someone who may change the group removed. Does nothing
    * if it is neither a member, invited nor asking, or the group is missing. To
    * anyone else, the group is missing.
    *
    * @param user
    *   The identifier of someone who may change the group, or may agree for the
    *   one removed.
    *
    * @param group
    *   The identifier of the group.
    *
    * @param member
    *   The user or group to remove.
    */
  def remove(user: Long, group: Long, member: Subject): IO[Unit] =
    val inner = member match
      case Subject.Group(id) => Seq(id)
      case _                 => Seq.empty
    // Whoever may agree for the one removed is answered alike whether the group
    // exists or not, so that removing oneself cannot probe for groups.
    untangled(
      holding((group +: inner).distinct): _ =>
        for
          managing <- actionsAt(user, group).map(Action.Edit.coveredBy)
          agreed   <-
            if managing then DBIO.successful(true)
            else consentsFor(user, member)
          _ <- refuseUnless(agreed, AuthRefusal.GroupMissing)
          _ <- memberRow(group, member).delete
          _ <- invitationTo(group, member).delete
          _ <- member match
            case Subject.User(id) => requestFrom(group, id).delete
            case _                => DBIO.successful(0)
        yield (),
    )

  /**
    * Locks, in ascending order, the resources the given groups own that are not
    * locked already.
    *
    * @return
    *   An action yielding every resource now locked.
    */
  private def lockResources
    (doomed: Seq[Long], locked: Set[Resource])
    : DBIO[Set[Resource]] = grants
    .ownedByAny(doomed.map(Subject.Group(_)))
    .flatMap(owned =>
      val others = owned.filterNot(GroupStore.among(doomed))
      DBIO
        .sequence(others.filterNot(locked).map(named))
        .map(_ => locked ++ others),
    )

  /**
    * Deletes groups the caller already holds locked, and all that goes with
    * them, having lifted their member groups.
    */
  private def deleteGroups(doomed: Seq[Long]): DBIO[Unit] =
    ifAny(doomed)(()): gone =>
      val subjects = gone.map(Subject.Group(_))
      for
        _ <- tables
          .members
          .filter(row =>
            (row.groupId inSet gone) ||
            (row.memberKind === Subject.groupKind && (row.memberId inSet gone)),
          )
          .delete
        _ <- tables
          .invitations
          .filter(row =>
            (row.groupId inSet gone) ||
            (row.inviteeKind === Subject.groupKind &&
            (row.inviteeId inSet gone)),
          )
          .delete
        _ <- tables.requests.filter(_.groupId inSet gone).delete
        _ <- links.deleteToGroups(gone)
        _ <- grants.revokeHeldBy(subjects)
        _ <-
          DBIO.sequence(gone.map(id => grants.revokeOver(Resource.group(id))))
        _ <- cascade(subjects)
        _ <- tables.groups.filter(_.id inSet gone).delete
      yield ()

  /**
    * Removes a user from the groups for their account's deletion: the groups it
    * takes with it ([[GrantStore.soleGroupsOf]]), their memberships,
    * invitations and requests, and every invite link they made.
    */
  private[server] def forget(user: Long, doomed: Seq[Long]): DBIO[Unit] =
    for
      _ <- lockAround(doomed, Set.empty)
      _ <- lift(doomed)
      _ <- deleteGroups(doomed)
      _ <- tables
        .members
        .filter(row =>
          row.memberKind === Subject.userKind && row.memberId === user,
        )
        .delete
      _ <- tables
        .invitations
        .filter(row =>
          row.inviteeKind === Subject.userKind && row.inviteeId === user,
        )
        .delete
      _ <- tables.requests.filter(_.userId === user).delete
      _ <- links.deleteMadeBy(user)
    yield ()

  /**
    * Enrols people in a group the user may change, in the caller's transaction,
    * locking the group first; a group they may not change is missing.
    */
  private[server] def enrolAll
    (user: Long, group: Long, people: Seq[Long])
    : DBIO[Unit] =
    for
      held <- lock(Seq(group))
      _    <- ensureMay(held, user, group, Action.Edit)
      _ <- DBIO.seq(people.map(person => enrol(group, Subject.User(person)))*)
    yield ()

  private def membershipsOf(user: Long) = memberPairs
    .filter(_._2 === user)
    .join(tables.groups)
    .on(_._1 === _.id)

  private def memberRow(group: Long, member: Subject) = tables
    .members
    .filter(row =>
      row.groupId === group && row.memberKind === member.kind &&
      row.memberId === member.id,
    )

  private def invitationTo(group: Long, invitee: Subject) = tables
    .invitations
    .filter(row =>
      row.groupId === group && row.inviteeKind === invitee.kind &&
      row.inviteeId === invitee.id,
    )

  private def requestFrom(group: Long, user: Long) = tables
    .requests
    .filter(asking => asking.groupId === group && asking.userId === user)

  /** Locks groups' rows in ascending order (see [[GroupStore]]). */
  private def lock(groups: Seq[Long]): DBIO[Seq[GroupRow]] =
    ifAny(groups)(Seq.empty): held =>
      tables.locked(tables.groups.filter(_.id inSet held).sortBy(_.id)).result

  /** Hands the change the rows read under the groups' locks. */
  private def holding[X]
    (groups: Seq[Long])
    (change: Seq[GroupRow] => DBIO[X])
    : IO[X] = db.run(lock(groups).flatMap(change).transactionally)

  /** The group is missing to anyone who may not change it. */
  private def managing[X](user: Long, group: Long)(change: DBIO[X]): IO[X] =
    holding(
      Seq(group),
    )(held => ensureMay(held, user, group, Action.Edit).flatMap(_ => change))

  /** The actions a user may take over a group, in the caller's transaction. */
  private def actionsAt(user: Long, group: Long): DBIO[Set[Action]] = subjects
    .subjectsAt(user)
    .flatMap(grants.actionsHeld(_, Resource.group(group)))

  private def ensureMay
    (
      held: Seq[GroupRow],
      user: Long,
      group: Long,
      action: Action,
    )
    : DBIO[Unit] =
    if held.exists(_.id == group) then
      actionsAt(user, group).flatMap(level =>
        refuseUnless(
          action.coveredBy(level),
          AuthRefusal.GroupMissing,
        ),
      )
    else DBIO.failed(AuthProblem(AuthRefusal.GroupMissing))

  /** Whether a group is among the rows held and the user may change it. */
  private def changes
    (
      held: Seq[GroupRow],
      user: Long,
      group: Long,
    )
    : DBIO[Boolean] =
    if held.exists(_.id == group) then
      actionsAt(user, group).map(Action.Edit.coveredBy)
    else DBIO.successful(false)

  /** A group for a new group to be a member of, which its creator changes. */
  private def ensureOuter
    (
      held: Seq[GroupRow],
      user: Long,
      group: Long,
    )
    : DBIO[Unit] = changes(held, user, group).flatMap(
    refuseUnless(_, AuthRefusal.ParentGroupMissing),
  )

  /**
    * Invites a user or group unless it is a member or invited, or enrols it if
    * the inviter may agree for it (see [[consentsFor]]) or it is a user who
    * asked to join, yielding the invitation sent, if any. Callers must hold the
    * locks [[lockFor]] takes.
    */
  private def offer
    (
      inviter: Long,
      group: Long,
      invitee: Subject,
    )
    : DBIO[(Option[Long], InviteStatus)] =
    for
      agreed  <- consentsFor(inviter, invitee)
      present <- memberRow(group, invitee).exists.result
      invited <- invitationTo(group, invitee).exists.result
      asked   <- invitee match
        case Subject.User(id) => requestFrom(group, id).exists.result
        case _                => DBIO.successful(false)
      result <-
        if present then DBIO.successful((None, InviteStatus.Member))
        else if agreed || asked then
          enrol(group, invitee).map(_ => (None, InviteStatus.Joined))
        else if invited then DBIO.successful((None, InviteStatus.Invited))
        else
          (tables.invitations.returning(tables.invitations.map(_.id)) +=
            InvitationRow(
              0,
              group,
              invitee.kind,
              invitee.id,
              inviter,
            )).map(id => (Some(id), InviteStatus.Invited))
    yield result

  /**
    * Records a request to join a group the user can see, unless they are a
    * member or asked already. Callers must hold the group's lock.
    */
  private def ask(group: GroupRow, user: Long): DBIO[Unit] = maySee(user, group)
    .flatMap(refuseUnless(_, AuthRefusal.GroupMissing))
    .flatMap(_ =>
      insertUnless(
        memberRow(group.id, Subject.User(user)).exists ||
        requestFrom(group.id, user).exists,
      )(tables.requests += RequestRow(group.id, user)),
    )

  /**
    * Whether a group is public, or the user is a member of it or of a group
    * enclosing it.
    */
  private def maySee(user: Long, group: GroupRow): DBIO[Boolean] =
    if group.public then DBIO.successful(true)
    else
      for
        direct <- subjects.directOf(user)
        outer  <- subjects.enclosure(Seq(group.id))
      yield direct.exists(outer)

  /**
    * Makes a user or group a member, settling any invitation or request that
    * brought it. Callers must hold the locks [[lockFor]] takes.
    */
  private def enrol(group: Long, member: Subject): DBIO[Unit] =
    for
      _ <- invitationTo(group, member).delete
      _ <- member match
        case Subject.User(id) => requestFrom(group, id).delete
        case _                => DBIO.successful(0)
      _ <- insertUnless(memberRow(group, member).exists)(
        tables.members += MemberRow.of(group, member),
      )
    yield ()

  /** Callers must hold the group's lock, or the check may not hold. */
  private def insertUnless(found: Rep[Boolean])(insert: DBIO[Any]): DBIO[Unit] =
    found.result.flatMap(present => if present then DBIO.unit else insert.unit)

object GroupStore:

  /**
    * Whether a failure is the database rolling a transaction back, as to break
    * a deadlock, recognised by SQLSTATE class `40`, as drivers differ in their
    * exception types.
    */
  private def rolledBack(error: Throwable): Boolean = error match
    case sql: SQLException => Option(sql.getSQLState).exists(_.startsWith("40"))
    case _                 => false

  /** The default lookup of resources, locking nothing and finding each. */
  val everywhere: Resource => DBIO[Option[String]] =
    resource => DBIO.successful(Some(resource.kind))

  /** Whether a resource is one of the given groups. */
  private def among(groups: Seq[Long])(resource: Resource): Boolean =
    resource.kind == Resource.groupKind && groups.contains(resource.id)

  /**
    * The memberships that take the doomed groups' place: each surviving member
    * of a doomed group paired, as its member, with every surviving group the
    * doomed one was within through doomed groups alone.
    *
    * @param doomed
    *   The groups about to be deleted.
    *
    * @param edges
    *   Every membership either side of a doomed group, each the outer group and
    *   then its member.
    */
  private def bridged
    (
      doomed: Set[Long],
      edges: Seq[(Long, Long)],
    )
    : Set[(Long, Long)] =
    val outer = edges.groupMap(_._2)(_._1)
    def survivors(at: Long, seen: Set[Long]): Set[Long] = outer
      .getOrElse(at, Seq.empty)
      .toSet
      .flatMap(above =>
        if !doomed(above) then Set(above)
        else if seen(above) then Set.empty
        else survivors(above, seen + above),
      )
    for
      (group, member) <- edges.toSet if doomed(group) && !doomed(member)
      above           <- survivors(group, Set(group))
    yield (above, member)

  /** The system first, then people, then groups, each by name. */
  private def namedUser(user: User): NamedSubject = NamedSubject(
    Subject.User(user.id),
    Some(user.username),
  )

  private def namedRow(row: UserRow): NamedSubject = namedUser(row.toUser)

  private def namedGroup(group: Group): NamedSubject = NamedSubject(
    Subject.Group(group.id),
    Some(group.name),
  )

  /**
    * Who sees anything of some groups, and what their members belong to through
    * them.
    *
    * @param managers
    *   Everyone holding at least `View` over the groups.
    *
    * @param members
    *   The direct members of the groups.
    *
    * @param people
    *   Everyone who sees anything of the groups: managers, direct members,
    *   invitees, applicants, the members of every enclosing group, and everyone
    *   within the groups, who belongs to them.
    *
    * @param public
    *   Whether any of the groups is public.
    *
    * @param enclosing
    *   The groups, with every group enclosing them.
    */
  private[server] final case class Surroundings
    (
      managers: Set[Long],
      members: Set[Long],
      people: Set[Long],
      public: Boolean,
      enclosing: Set[Long],
    ):

    /**
      * Whom a change to the groups' members concerns, given whoever manages the
      * person's account.
      */
    def membersChanged(person: Long, accountManagers: Set[Long]): Affected =
      Affected.Groups(
        Audience.People(managers ++ members ++ accountManagers + person),
        enclosing,
      )

  private def groupsBy(pairs: Seq[(Long, GroupRow)]): Map[Long, List[Group]] =
    pairs
      .groupMap(_._1)(pair => Group(pair._2.id, pair._2.name))
      .view
      .mapValues(_.sortBy(_.name).toList)
      .toMap

  private def byGroup(pairs: Seq[(Long, UserRow)]): Map[Long, List[User]] =
    pairs
      .groupMap(_._1)(_._2.toUser)
      .view
      .mapValues(_.sortBy(_.username).toList)
      .toMap

  /**
    * The groups enclosing one, each before every group it encloses, so that a
    * chain reads outermost first; groups as far out as one another are in
    * ascending order.
    *
    * @param id
    *   The group.
    *
    * @param outer
    *   Each group mapped to the groups it is directly a member of.
    */
  private def above(id: Long, outer: Map[Long, Set[Long]]): List[Long] =
    // A group is as far out as its longest climb, which a level-by-level walk
    // finds last. No climb is longer than the map, so a cycle ends.
    def climb
      (
        level: Set[Long],
        depth: Int,
        depths: Map[Long, Int],
      )
      : Map[Long, Int] =
      if level.isEmpty || depth > outer.size then depths
      else
        climb(
          level.flatMap(outer.getOrElse(_, Set.empty)) - id,
          depth + 1,
          depths ++ level.map(_ -> depth),
        )
    climb(
      outer.getOrElse(id, Set.empty) - id,
      1,
      Map.empty,
    ).toList.sortBy((group, depth) => (-depth, group)).map(_._1)
