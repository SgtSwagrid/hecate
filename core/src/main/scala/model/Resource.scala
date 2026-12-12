package com.alecdorrington.hecate
package model

import io.circe.Codec

/**
  * A resource that access may be granted over: one of a kind the host declares
  * ([[ResourceKind]]), or a group or an account, whose kinds the library
  * declares itself. One is made by its kind (`Document(id)`) and recognised by
  * it again (`case Document(id)`), so that its kind's name is written once,
  * where the kind is declared; a resource read from a request or the database
  * is a `Resource[?]` until its kind recognises it.
  *
  * @tparam A
  *   The enumeration of named actions of the resource's kind.
  *
  * @param kind
  *   The name of the resource's kind (e.g. `document`).
  *
  * @param id
  *   The identifier of the resource among those of its kind.
  */
final case class Resource[A <: Action.Named[A]] private[hecate] (
  kind: String,
  id: Long,
)

object Resource:

  /**
    * The name of the kind of groups ([[ResourceKind.Group]]). Reserved: a host
    * must not name a kind of its own this.
    */
  val groupKind: String = "group"

  /**
    * The name of the kind of accounts ([[ResourceKind.User]]). Reserved: a host
    * must not name a kind of its own this.
    */
  val userKind: String = "user"

  /**
    * Names a group as a resource, over which access decides who manages it.
    *
    * @param id
    *   The identifier of the group.
    *
    * @return
    *   The group as a resource.
    */
  def group(id: Long): Resource[Action.Standard] = Resource(groupKind, id)

  /**
    * Names an account as a resource, over which access decides who manages it:
    * its user, who owns it from the start, and anyone else granted a role over
    * it.
    *
    * @param id
    *   The identifier of the account's user.
    *
    * @return
    *   The account as a resource.
    */
  def user(id: Long): Resource[Action.Standard] = Resource(userKind, id)

  /**
    * Names a resource by the name of its kind, as one is stored and sent, for
    * its kind to recognise.
    */
  private[hecate] def of(kind: String, id: Long): Resource[?] =
    // The type of its actions is unknown until its kind recognises it, so
    // the one given here stands for none, and is forgotten at once.
    Resource[Action.Standard](kind, id)

  /** The codec of a resource whose kind is yet to recognise it. */
  given any: Codec.AsObject[Resource[?]] = Codec.forProduct2("kind", "id")(of)(
    resource => (resource.kind, resource.id),
  )

  // There is no codec for a `Resource[A]` of any `A`: one of a known kind is
  // read and written by that kind alone ([[ResourceKind.codec]]), which
  // refuses another kind's name, where a codec for any would take a group or
  // an account for a document.
