package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder}

/**
  * A kind of resource, and the roles it accepts: which of its actions each role
  * means over a resource of this kind. A grant of any other role over it
  * confers nothing. Kinds are declared in code, each once, and given to the
  * server when it starts:
  * {{{
  * val Document = ResourceKind.of("document")(
  *   Role.Viewer.means(DocumentAction.View),
  *   Role.Editor.means(DocumentAction.View, DocumentAction.Edit),
  *   Role.Owner.owning(DocumentAction.values*),
  * )
  * }}}
  * A kind makes its resources (`Document(id)`) and recognises them (`case
  * Document(id)`), so its name is written nowhere else.
  *
  * Whoever holds [[Action.Share]] of every action of a role may grant it, and
  * may withdraw a grant only they could have made. Every resource keeps someone
  * holding [[Action.ShareAll]] of every action its kind names: its owners.
  *
  * @tparam A
  *   The kind's enumeration of named actions ([[Action.Named]]).
  *
  * @param name
  *   The name of the kind (e.g. `document`), which grants over its resources
  *   are stored by, and so must never change.
  *
  * @param roles
  *   The roles accepted, from the least to the most, each with the actions it
  *   means.
  */
final case class ResourceKind[A <: Action.Named[A]]
  (
    name: String,
    roles: List[(Role, Set[Action[A]])],
  ):

  /**
    * Names a resource of this kind.
    *
    * @param id
    *   The identifier of the resource among those of this kind.
    *
    * @return
    *   The resource.
    */
  def apply(id: Long): Resource[A] = Resource(name, id)

  /**
    * Recognises a resource of this kind, as a pattern (`case Document(id)`).
    *
    * @param resource
    *   A resource of any kind.
    *
    * @return
    *   The resource's identifier, or `None` if it is of another kind.
    */
  def unapply(resource: Resource[?]): Option[Long] =
    Option.when(resource.kind == name)(resource.id)

  /**
    * Recognises a resource of this kind, by its kind's name.
    *
    * @param resource
    *   A resource of any kind.
    *
    * @return
    *   The resource as one of this kind, or `None` if it is of another.
    */
  def of(resource: Resource[?]): Option[Resource[A]] =
    unapply(resource).map(apply)

  /**
    * The codec of a resource of this kind, which reads no resource of any
    * other: give it wherever a request or a reply names one (`given
    * Codec[Resource[DocumentAction]] = Document.codec`), so that a request
    * naming a group or an account in a document's place is refused.
    */
  def codec: Codec.AsObject[Resource[A]] = Codec
    .AsObject
    .from(
      Decoder[Resource[?]].emap(resource =>
        of(resource).toRight(s"Not a resource of kind `$name`."),
      ),
      Encoder.AsObject[Resource[?]].contramapObject(resource => resource),
    )

  /**
    * The actions a role means over resources of this kind.
    *
    * @param role
    *   The role.
    *
    * @return
    *   The actions, or none if this kind does not accept the role.
    */
  def actionsOf(role: Role): Set[Action[A]] = roles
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
  def named: Set[Action.Named[A]] = roles
    .flatMap(_._2)
    .map(Action.namedIn)
    .toSet

  /**
    * The roles whose actions cover an action.
    *
    * @param action
    *   The action.
    *
    * @return
    *   The roles that let their holder do it.
    */
  def rolesWith(action: Action[A]): List[Role] = roles.collect:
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
  def owns(held: Set[Action[A]]): Boolean =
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
  def mayGrant(held: Set[Action[A]], role: Role): Boolean = accepts(role) &&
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
    * Declares a kind of resource by the roles it accepts.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param name
    *   The name of the kind, which must never change once grants are stored.
    *
    * @param roles
    *   The roles accepted, from the least to the most, each with the actions it
    *   means (see [[Role.means]] and [[Role.owning]]).
    *
    * @return
    *   The kind.
    */
  def of[A <: Action.Named[A]]
    (name: String)
    (roles: (Role, Set[Action[A]])*)
    : ResourceKind[A] = ResourceKind(name, roles.toList)

  /**
    * Declares a kind with the roles of most resources: [[Role.Viewer]] sees
    * one, [[Role.Editor]] also changes it, and [[Role.Owner]] also deletes it,
    * and shares all of that at any depth.
    *
    * @param name
    *   The name of the kind, which must never change once grants are stored.
    *
    * @return
    *   The kind.
    */
  def standard(name: String): ResourceKind[Action.Standard] = of(name)(
    Role.Viewer.means(Action.View),
    Role.Editor.means(Action.View, Action.Edit),
    Role.Owner.owning(Action.View, Action.Edit, Action.Delete),
  )

  /**
    * The kind of groups: a viewer sees who is in one, an editor changes that
    * and the group itself, and an owner deletes it and shares it.
    */
  val Group: ResourceKind[Action.Standard] = standard(Resource.groupKind)

  /**
    * The kind of accounts: a viewer sees one, an editor renames it, sets its
    * password, suspends it and answers its invitations, and an owner deletes
    * it, stops managing it, and shares it.
    */
  val User: ResourceKind[Action.Standard] = standard(Resource.userKind)
