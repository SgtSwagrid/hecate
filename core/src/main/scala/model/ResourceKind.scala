package com.alecdorrington.hecate
package model

/**
  * A kind of resource, and the roles it accepts: which of its actions each role
  * means over a resource of this kind. A grant of any other role over it
  * confers nothing. Kinds are defined in code, and given to the server when it
  * starts.
  *
  * Whoever holds [[Action.Share]] of every action of a role may grant it, and
  * may withdraw a grant only they could have made. Every resource keeps someone
  * holding [[Action.ShareAll]] of every action its kind names: its owners.
  *
  * @param name
  *   The name of the kind (e.g. `document`), as resources of it name it.
  *
  * @param roles
  *   The roles accepted, from the least to the most, each with the actions it
  *   means.
  */
final case class ResourceKind
  (
    name: String,
    roles: List[(Role, Set[Action])],
  ):

  /**
    * The actions a role means over resources of this kind.
    *
    * @param role
    *   The role.
    *
    * @return
    *   The actions, or none if this kind does not accept the role.
    */
  def actionsOf(role: Role): Set[Action] = roles
    .collectFirst { case (`role`, actions) => actions }
    .getOrElse(Set.empty)

  /**
    * Checks whether this kind accepts a role.
    *
    * @param role
    *   The role.
    *
    * @return
    *   Whether resources of this kind may be granted the role.
    */
  def accepts(role: Role): Boolean = roles.exists(_._1 == role)

  /** The actions this kind names itself, apart from sharing. */
  def named: Set[Action] = roles.flatMap(_._2).flatMap(Action.namedIn).toSet

  /**
    * The roles whose actions cover an action.
    *
    * @param action
    *   The action.
    *
    * @return
    *   The roles that let their holder do it.
    */
  def rolesWith(action: Action): List[Role] = roles.collect:
    case (role, actions) if action.coveredBy(actions) => role

  /** The roles whose holders own a resource of this kind (see [[owns]]). */
  def owning: List[Role] = roles.collect:
    case (role, actions) if owns(actions) => role

  /**
    * Checks whether some actions own a resource of this kind: they cover
    * [[Action.ShareAll]] of every action it names.
    *
    * @param held
    *   The actions held.
    *
    * @return
    *   Whether they own it.
    */
  def owns(held: Set[Action]): Boolean =
    named.forall(action => Action.ShareAll(action).coveredBy(held))

  /**
    * Checks whether some actions let their holder grant a role over a resource
    * of this kind: they cover [[Action.Share]] of every action it means.
    *
    * @param held
    *   The actions held.
    *
    * @param role
    *   The role to grant.
    *
    * @return
    *   Whether they may grant it, never for a role this kind does not accept.
    */
  def mayGrant(held: Set[Action], role: Role): Boolean = accepts(role) &&
    actionsOf(role).forall(action => Action.Share(action).coveredBy(held))

  /**
    * The rank of a role, its place among [[roles]], the most first in an
    * ordering by descending rank.
    *
    * @param role
    *   The role.
    *
    * @return
    *   Its place from the least, or `-1` if this kind does not accept it.
    */
  def rank(role: Role): Int = roles.indexWhere(_._1 == role)

object ResourceKind:

  /**
    * A kind with the roles of most resources: [[Role.Viewer]] sees one,
    * [[Role.Editor]] also changes it, and [[Role.Owner]] also deletes it, with
    * any further actions given, and shares all of them at any depth.
    *
    * @param name
    *   The name of the kind.
    *
    * @param owned
    *   Further actions only owners take.
    *
    * @return
    *   The kind.
    */
  def standard(name: String, owned: Action*): ResourceKind =
    val all = Set(Action.View, Action.Edit, Action.Delete) ++ owned
    ResourceKind(
      name,
      List(
        Role.Viewer -> Set(Action.View),
        Role.Editor -> Set(Action.View, Action.Edit),
        Role.Owner  -> (all ++ all.map(Action.ShareAll(_))),
      ),
    )

  /**
    * The kind of groups: a viewer sees who is in one, an editor changes that
    * and the group itself, and an owner deletes it and shares it.
    */
  val Group: ResourceKind = standard(Resource.groupKind)

  /**
    * The kind of accounts: a viewer sees one, an editor renames it, sets its
    * password, suspends it and answers its invitations, and an owner deletes
    * it, stops managing it, and shares it.
    */
  val User: ResourceKind = standard(Resource.userKind)
