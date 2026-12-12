package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder}

/**
  * A named set of actions to grant at once, such as seeing a resource or owning
  * it. A role is named once for every kind of resource; each kind declares
  * which roles it accepts and which of its own actions each means there (see
  * [[ResourceKind]]). Roles are stored and sent by [[name]].
  *
  * @param name
  *   The name of the role (e.g. `viewer`), which must never change once stored.
  */
final case class Role(name: String):

  /**
    * Declares what this role means over resources of a kind.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param actions
    *   The actions the role lets its holder take.
    *
    * @return
    *   The role with those actions, for [[ResourceKind.of]].
    */
  def means[A <: Action.Named[A]](actions: Action[A]*): (Role, Set[Action[A]]) =
    this -> actions.toSet

  /**
    * Declares that this role owns resources of a kind: its holder takes each of
    * the actions, and shares each at any depth.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param actions
    *   The actions the kind names, all of them.
    *
    * @return
    *   The role with those actions and [[Action.ShareAll]] of each, for
    *   [[ResourceKind.of]].
    */
  def owning[A <: Action.Named[A]]
    (actions: Action[A]*)
    : (Role, Set[Action[A]]) = this ->
    (actions.toSet ++ actions.map(Action.ShareAll(_)))

object Role:

  /** The role that sees a resource. */
  val Viewer: Role = Role("viewer")

  /** The role that sees and changes a resource. */
  val Editor: Role = Role("editor")

  /** The role that does anything to a resource, and shares all of it. */
  val Owner: Role = Role("owner")

  given Codec[Role] = Codec.from(
    Decoder
      .decodeString
      .emap(name =>
        Either.cond(
          name.nonEmpty,
          Role(name),
          "An empty role.",
        ),
      ),
    Encoder.encodeString.contramap(_.name),
  )
