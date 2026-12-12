package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.Subject
import slick.dbio.DBIO

/**
  * A resolver of the subjects users act as: each user themself, every group
  * they belong to, directly or through groups that are members of other groups,
  * and the system ([[Subject.System]]) for its operators. Every other store and
  * service works out a user's subjects here ([[subjectsOf]]), and expands
  * subjects back into the users they reach here ([[usersOf]]), so that both
  * always agree.
  *
  * A group's members belong to every group enclosing it, and never the reverse.
  * Every walk over groups visits each group once, so that it ends whatever the
  * memberships.
  *
  * @param tables
  *   The tables the groups and their members are stored in.
  *
  * @param db
  *   The database to run queries against.
  *
  * @param operators
  *   The email addresses of the users who act for the system, matched in any
  *   case, and only once confirmed.
  */
final class Subjects
  (
    tables: AuthTables,
    db: Transactor,
    operators: Set[String] = Set.empty,
  ):

  import tables.profile.api.*

  private type Pairs = Query[(Rep[Long], Rep[Long]), (Long, Long), Seq]

  // Each group paired with its members of one kind.
  private def membersOfKind(kind: String): Pairs = tables
    .members
    .filter(_.memberKind === kind)
    .map(row => (row.groupId, row.memberId))

  /** Each group paired with its members who are users. */
  private[server] val memberPairs: Pairs = membersOfKind(Subject.userKind)

  /** Each group paired with its member groups. */
  private[server] val memberGroupPairs: Pairs = membersOfKind(Subject.groupKind)

  /** Each member group paired with a group it is a member of. */
  private[server] val memberOfPairs: Pairs =
    memberGroupPairs.map(pair => (pair._2, pair._1))

  private val acting = operators.map(EmailAddress.normalise)

  /**
    * Lists the subjects a user acts as: themselves, every group they belong to
    * ([[enclosing]]), and [[Subject.System]] if their confirmed email address
    * is among the operators'.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the subjects, the user first.
    */
  def subjectsOf(user: Long): IO[List[Subject]] = db.run(subjectsAt(user))

  /** As [[subjectsOf]], in the caller's transaction. */
  private[server] def subjectsAt(user: Long): DBIO[List[Subject]] =
    for
      groups <- enclosingAt(user)
      system <- actsForSystem(user)
    yield (Subject.User(user) :: groups.map(Subject.Group(_))) ++
      Option.when(system)(Subject.System)

  private[server] def actsForSystem(user: Long): DBIO[Boolean] =
    if acting.isEmpty then DBIO.successful(false)
    else
      tables
        .users
        .filter(_.id === user)
        .map(_.email)
        .result
        .headOption
        .map(_.flatten.exists(acting))

  /**
    * Finds every user some subjects reach: the people themselves, the members
    * of the groups or of any group within them, and everyone acting for the
    * system. In the caller's transaction.
    */
  private[server] def usersOf(subjects: Seq[Subject]): DBIO[Set[Long]] =
    for
      members <- membersBeneath(subjects.collect { case Subject.Group(id) =>
        id
      })
      system <-
        if subjects.contains(Subject.System) then operatorIds
        else DBIO.successful(Set.empty[Long])
    yield members.toSet ++ system ++ subjects.collect { case Subject.User(id) =>
      id
    }

  private def operatorIds: DBIO[Set[Long]] =
    ifAny(acting.toSeq)(Set.empty[Long]): addresses =>
      tables.users.filter(_.email inSet addresses).map(_.id).result.map(_.toSet)

  /** The existing groups a user is directly a member of. */
  private[server] def directOf(user: Long): DBIO[Seq[Long]] = memberPairs
    .filter(_._2 === user)
    .join(tables.groups)
    .on(_._1 === _.id)
    .map(_._2.id)
    .result

  /**
    * Lists every group a user effectively belongs to: their memberships plus
    * every group enclosing those, which they are members of directly or through
    * other groups. Membership propagates upwards only, so anything addressed to
    * a group reaches the members of the groups within it, and never the
    * reverse. Invitations and requests count for nothing.
    *
    * @param user
    *   The identifier of the user.
    *
    * @return
    *   An effect producing the groups' identifiers in ascending order.
    */
  def enclosing(user: Long): IO[List[Long]] = db.run(enclosingAt(user))

  private[server] def enclosingAt(user: Long): DBIO[List[Long]] = directOf(user)
    .flatMap(enclosure)
    .map(_.toList.sorted)

  /**
    * The groups with every group enclosing them, which they are members of
    * directly or through other groups.
    */
  private[server] def enclosure(groups: Seq[Long]): DBIO[Set[Long]] =
    reached(memberOfPairs, groups)

  /**
    * The groups with every group within them, their member groups and those
    * groups' own.
    */
  private[server] def within(groups: Seq[Long]): DBIO[Set[Long]] =
    reached(memberGroupPairs, groups)

  /**
    * The groups with every group the pairs lead to from them, one level per
    * query, asking for each group once, so that a cycle ends.
    */
  private def reached(pairs: Pairs, groups: Seq[Long]): DBIO[Set[Long]] =
    def walk(frontier: Set[Long], seen: Set[Long]): DBIO[Set[Long]] =
      pairsIn(pairs, frontier.toSeq).flatMap: found =>
        val fresh = found.map(_._2).toSet -- seen
        if fresh.isEmpty then DBIO.successful(seen)
        else walk(fresh, seen ++ fresh)
    walk(groups.toSet, groups.toSet)

  /**
    * Every given group, and each group enclosing one, mapped to the groups it
    * is directly a member of, climbing one level per query and asking for each
    * group once.
    */
  private[server] def climbs(groups: Seq[Long]): DBIO[Map[Long, Set[Long]]] =
    def climb
      (
        wanted: Set[Long],
        known: Map[Long, Set[Long]],
      )
      : DBIO[Map[Long, Set[Long]]] =
      ifAny((wanted -- known.keySet).toSeq)(known): asked =>
        pairsIn(memberOfPairs, asked).flatMap: found =>
          val outer = found.groupMap(_._1)(_._2)
          climb(
            found.map(_._2).toSet,
            known ++ asked.map(id => id -> outer.getOrElse(id, Seq.empty).toSet),
          )
    climb(groups.toSet, Map.empty)

  /**
    * Lists every member of some groups or of any group within them: the reverse
    * of [[enclosing]].
    *
    * @param groups
    *   The identifiers of the groups.
    *
    * @return
    *   An effect producing the users' identifiers in ascending order.
    */
  def membersWithin(groups: Seq[Long]): IO[List[Long]] =
    if groups.isEmpty then IO.pure(List.empty)
    else db.run(membersBeneath(groups))

  /** As [[membersWithin]], in the caller's transaction. */
  private[server] def membersBeneath(groups: Seq[Long]): DBIO[List[Long]] =
    ifAny(groups)(List.empty[Long]): some =>
      for
        reached <- within(some)
        members <- memberPairs
          .filter(_._1 inSet reached)
          .map(_._2)
          .distinct
          .sortBy(identity)
          .result
      yield members.toList

  private[server] def usernames(users: Seq[Long]): DBIO[Map[Long, String]] =
    ifAny(users.distinct)(Map.empty[Long, String]): wanted =>
      tables
        .users
        .filter(_.id inSet wanted)
        .map(user => (user.id, user.username))
        .result
        .map(_.toMap)

  /** The usernames of users and names of groups, where they exist. */
  private[server] def namesOf
    (subjects: Seq[Subject])
    : DBIO[Map[Subject, String]] =
    for
      people <- usernames(subjects.collect { case Subject.User(id) => id })
      groups <- namesAt(subjects.collect { case Subject.Group(id) => id })
    yield people.map((id, name) => Subject.User(id) -> name) ++
      groups.map((id, name) => Subject.Group(id) -> name)

  /** The names of the groups that exist, by identifier. */
  private[server] def namesAt(groups: Seq[Long]): DBIO[Map[Long, String]] =
    ifAny(groups.distinct)(Map.empty[Long, String]): wanted =>
      tables
        .groups
        .filter(_.id inSet wanted)
        .map(group => (group.id, group.name))
        .result
        .map(_.toMap)

  /** Never asks the database about no groups. */
  private def pairsIn
    (pairs: Pairs, groups: Seq[Long])
    : DBIO[Seq[(Long, Long)]] =
    ifAny(groups)(Seq.empty)(shown => pairs.filter(_._1 inSet shown).result)
