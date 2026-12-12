package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder}

/**
  * Something a user may do to a resource. A kind of resource names its own
  * actions ([[Action.Named]]); sharing them is an action too, and so is sharing
  * that, without end: [[Action.Share]] lets its holder grant one action to
  * others, and [[Action.ShareAll]] lets them grant it, the power to share it,
  * and so on at any depth.
  *
  * Actions are stored and sent by [[code]]: a named action by its name (e.g.
  * `view`), sharing as `share(view)`, and sharing at any depth as
  * `share*(view)`.
  */
enum Action:

  /**
    * A named action of a kind of resource, such as seeing or changing it.
    *
    * @param name
    *   The name of the action (e.g. `view`), which must never change once
    *   stored, and holds no parentheses.
    */
  case Named(name: String)

  /**
    * A grant of another action to others.
    *
    * @param action
    *   The action shared.
    */
  case Share(action: Action)

  /**
    * A grant of another action to others, and of the power to share it, at any
    * depth: whoever holds it holds [[Share]] of the action, of that, and so on,
    * and may share this too.
    *
    * @param action
    *   The action shared.
    */
  case ShareAll(action: Action)

  /** The code this action is stored and sent as (e.g. `share(view)`). */
  def code: String = this match
    case Named(name)      => name
    case Share(action)    => s"share(${ action.code })"
    case ShareAll(action) => s"share*(${ action.code })"

  /**
    * Checks whether holding some actions lets their holder do this one: as one
    * of them, or as sharing that a [[ShareAll]] among them covers.
    *
    * @param held
    *   The actions held.
    *
    * @return
    *   Whether this action is among them or covered by them.
    */
  def coveredBy(held: Set[Action]): Boolean = held(this) || held.exists:
    case ShareAll(shared) => Action.reaches(shared, this)
    case _                => false

object Action:

  /** The action of seeing a resource. */
  val View: Action = Named("view")

  /** The action of changing a resource. */
  val Edit: Action = Named("edit")

  /** The action of deleting a resource. */
  val Delete: Action = Named("delete")

  /**
    * Finds an action by its [[Action.code]].
    *
    * @param code
    *   The stored code of the action (e.g. `share(view)`).
    *
    * @return
    *   The action, or `None` if the code names none.
    */
  def fromCode(code: String): Option[Action] =
    def inner(prefix: String) = Option
      .when(code.startsWith(prefix) && code.endsWith(")"))(
        code.substring(prefix.length, code.length - 1),
      )
      .flatMap(fromCode)
    inner("share(")
      .map(Share(_))
      .orElse(inner("share*(").map(ShareAll(_)))
      .orElse(Option.when(code.nonEmpty && !code.exists("()*".contains(_)))(
        Named(code),
      ))

  /**
    * Finds the action some action names, apart from sharing: itself, or what it
    * shares.
    *
    * @param action
    *   The action.
    *
    * @return
    *   The named action within it.
    */
  def namedIn(action: Action): Option[Action] = action match
    case Named(_)        => Some(action)
    case Share(inner)    => namedIn(inner)
    case ShareAll(inner) => namedIn(inner)

  given Codec[Action] = Codec.from(
    Decoder
      .decodeString
      .emap(code => fromCode(code).toRight(s"Unknown action `$code`.")),
    Encoder.encodeString.contramap(_.code),
  )

  // Whether sharing `shared` at any depth covers `action`: sharing it, or
  // sharing (at one depth or any) anything it covers already.
  private def reaches(shared: Action, action: Action): Boolean = action match
    case Share(inner)    => inner == shared || reaches(shared, inner)
    case ShareAll(inner) => inner == shared || reaches(shared, inner)
    case Named(_)        => false
