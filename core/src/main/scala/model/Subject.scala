package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder, JsonObject}
import io.circe.syntax.*

/**
  * A user, a group or the system, any of which a role may be granted to. A role
  * granted to a group reaches the members of it and of every group within it,
  * never of the groups enclosing it; one granted to the system reaches every
  * user the host names as acting for it. Stored and sent as its [[kind]] and
  * [[id]].
  *
  * @param kind
  *   The name this kind of subject is stored and sent as (e.g. `user`). Rows
  *   hold it, so a change needs an upgrade of them (see `AuthTables`).
  */
enum Subject(val kind: String):

  /**
    * A user.
    *
    * @param id
    *   The identifier of the user.
    */
  case User(override val id: Long) extends Subject(Subject.userKind)

  /**
    * A group.
    *
    * @param id
    *   The identifier of the group.
    */
  case Group(override val id: Long) extends Subject(Subject.groupKind)

  // Its kind is a literal, as the companion's strings are not yet set when an
  // enum's singleton case is made.
  /**
    * The system itself, which nobody signs in as: the users the host names act
    * for it. It is told apart by its kind, never by a name.
    */
  case System extends Subject("system")

  /**
    * The identifier of the user or group, unique only within its kind: user `7`
    * and group `7` are different subjects. The system's is `0`.
    */
  def id: Long = 0

  /**
    * The resource managing this subject: the account of a user, or a group
    * itself. Whoever may change it may agree on the subject's behalf.
    *
    * @return
    *   The resource, or `None` for the system, which nobody manages.
    */
  def resource: Option[Resource[Action.Standard]] = this match
    case User(id)  => Some(Resource.user(id))
    case Group(id) => Some(Resource.group(id))
    case System    => None

object Subject:

  /** The stored name of the kind of a [[Subject.User]]. */
  val userKind: String = "user"

  /** The stored name of the kind of a [[Subject.Group]]. */
  val groupKind: String = "group"

  /** The stored name of the kind of [[Subject.System]]. */
  val systemKind: String = System.kind

  /**
    * Restores a subject from the kind and identifier it is stored as.
    *
    * @param kind
    *   The stored name of the kind of subject (e.g. `user`).
    *
    * @param id
    *   The identifier of the user or group, `0` for the system.
    *
    * @return
    *   A subject of the given kind, or `None` if there is no such kind.
    */
  def of(kind: String, id: Long): Option[Subject] = kind match
    case `userKind`              => Some(User(id))
    case `groupKind`             => Some(Group(id))
    case `systemKind` if id == 0 => Some(System)
    case _                       => None

  given Codec.AsObject[Subject] = Codec
    .AsObject
    .from(
      Decoder
        .forProduct2[(String, Long), String, Long]("kind", "id")((_, _))
        .emap((kind, id) =>
          of(kind, id).toRight(s"Unknown kind of subject `$kind`."),
        ),
      Encoder
        .AsObject
        .instance(subject =>
          JsonObject(
            "kind" -> subject.kind.asJson,
            "id"   -> subject.id.asJson,
          ),
        ),
    )
