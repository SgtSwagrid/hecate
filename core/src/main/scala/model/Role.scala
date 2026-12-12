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
final case class Role(name: String)

object Role:

  /** Sees a resource. */
  val Viewer: Role = Role("viewer")

  /** Sees and changes a resource. */
  val Editor: Role = Role("editor")

  /** Does anything to a resource, and shares any of it at any depth. */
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
