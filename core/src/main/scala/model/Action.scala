package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder}
import scala.compiletime.summonAll
import scala.deriving.Mirror

/**
  * Something a user may do to a resource of one kind. A kind of resource names
  * its own actions, the cases of an enumeration ([[Action.Named]]), and an
  * action is tied to its kind by that type, so that asking whether a user may
  * do to a resource an action of another kind's enumeration does not compile
  * (kinds sharing one enumeration, as those of [[Action.Standard]] do, are not
  * told apart by it). Sharing an action is an action too, and so is sharing
  * that, without end: [[Action.Share]] lets its holder grant one action to
  * others, and [[Action.ShareAll]] lets them grant it, the power to share it,
  * and so on at any depth.
  *
  * Actions are sent by [[code]], and never stored: a named action by its name
  * (e.g. `view`), sharing as `share(view)`, and sharing at any depth as
  * `share*(view)`.
  *
  * @tparam A
  *   The kind's enumeration of named actions, each an [[Action.Named]] of it.
  */
sealed trait Action[A <: Action.Named[A]]:

  /** The code this action is sent as (e.g. `share(view)`). */
  final def code: String = this match
    case named: Action.Named[A]  => named.name
    case Action.Share(action)    => s"share(${ action.code })"
    case Action.ShareAll(action) => s"share*(${ action.code })"

  /**
    * Checks whether holding some actions lets their holder do this one: as one
    * of them, or as sharing that a [[Action.ShareAll]] among them covers.
    *
    * @param held
    *   The actions held.
    *
    * @return
    *   Whether this action is among them or covered by them.
    */
  final def coveredBy(held: Set[Action[A]]): Boolean = held(this) ||
    held.exists:
      case Action.ShareAll(shared) => Action.reaches(shared, this)
      case _                       => false

object Action:

  /**
    * A named action of a kind of resource, such as seeing or changing it. A
    * kind's named actions are the cases of one enumeration extending this:
    * {{{
    * enum DocumentAction extends Action.Named[DocumentAction] derives Action.Names:
    *   case View, Edit, Delete, Publish
    * }}}
    *
    * @tparam A
    *   The enumeration itself.
    */
  trait Named[A <: Named[A]] extends Action[A]:
    self: A =>

    /**
      * The name the action is sent by: unless overridden, that of its case with
      * its capitals `A` to `Z` in lower case (e.g. `view`), alike in every
      * locale and in a browser. It holds no parentheses or asterisks.
      */
    def name: String = toString.map(letter =>
      if letter >= 'A' && letter <= 'Z' then (letter + ('a' - 'A')).toChar
      else letter,
    )

  /**
    * A grant of another action to others.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param action
    *   The action shared.
    */
  final case class Share[A <: Named[A]](action: Action[A]) extends Action[A]

  /**
    * A grant of another action to others, and of the power to share it, at any
    * depth: whoever holds it holds [[Share]] of the action, of that, and so on,
    * and may share this too.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param action
    *   The action shared.
    */
  final case class ShareAll[A <: Named[A]](action: Action[A]) extends Action[A]

  /**
    * The named actions of a kind of resource, all of them, by which an action
    * sent by its code is read again. Derived for an enumeration of them
    * (`derives Action.Names`).
    *
    * @tparam A
    *   The enumeration of named actions.
    *
    * @param values
    *   Every named action.
    */
  final class Names[A <: Named[A]](val values: List[Named[A]])

  object Names:

    /**
      * Lists the cases of an enumeration of named actions.
      *
      * @tparam A
      *   The enumeration, each case a value of its own.
      *
      * @param mirror
      *   The enumeration's cases.
      *
      * @return
      *   The named actions.
      */
    inline def derived[A <: Named[A]](using mirror: Mirror.SumOf[A]): Names[A] =
      Names(
        summonAll[Tuple.Map[mirror.MirroredElemTypes, ValueOf]]
          .toList
          .map(_.asInstanceOf[ValueOf[Named[A]]].value),
      )

  /**
    * The named actions of most kinds of resource, and of groups and accounts:
    * seeing a resource, changing it, and deleting it.
    */
  enum Standard extends Named[Standard]:

    /** The action of seeing a resource. */
    case View

    /** The action of changing a resource. */
    case Edit

    /** The action of deleting a resource. */
    case Delete

  object Standard:

    given Names[Standard] = Names(Standard.values.toList)

  export Standard.{Delete, Edit, View}

  /**
    * Finds an action by its [[Action.code]].
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param code
    *   The code of the action (e.g. `share(view)`).
    *
    * @param names
    *   The named actions of the kind.
    *
    * @return
    *   The action, or `None` if the code names none.
    */
  def fromCode[A <: Named[A]]
    (code: String)
    (using names: Names[A])
    : Option[Action[A]] =
    def inner(prefix: String) = Option
      .when(code.startsWith(prefix) && code.endsWith(")"))(
        code.substring(prefix.length, code.length - 1),
      )
      .flatMap(fromCode[A])
    inner("share(")
      .map(Share(_))
      .orElse(inner("share*(").map(ShareAll(_)))
      .orElse(names.values.find(_.name == code))

  /**
    * Finds the action some action names, apart from sharing: itself, or what it
    * shares.
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param action
    *   The action.
    *
    * @return
    *   The named action within it.
    */
  def namedIn[A <: Named[A]](action: Action[A]): Named[A] = action match
    case named: Named[A] => named
    case Share(inner)    => namedIn(inner)
    case ShareAll(inner) => namedIn(inner)

  given [A <: Named[A]](using Names[A]): Codec[Action[A]] = Codec.from(
    Decoder
      .decodeString
      .emap(code => fromCode[A](code).toRight(s"Unknown action `$code`.")),
    Encoder.encodeString.contramap(_.code),
  )

  /**
    * Reads the actions a reader may take, leaving out any it does not know: a
    * browser still running an earlier version is sent an action named since,
    * and may go on with those it has, as holding fewer permits nothing more.
    */
  given [A <: Named[A]](using Names[A]): Decoder[Set[Action[A]]] = Decoder
    .decodeList[String]
    .map(_.flatMap(fromCode[A]).toSet)

  // Whether sharing `shared` at any depth covers `action`: sharing it, or
  // sharing (at one depth or any) anything it covers already.
  private def reaches[A <: Named[A]]
    (shared: Action[A], action: Action[A])
    : Boolean = action match
    case Share(inner)    => inner == shared || reaches(shared, inner)
    case ShareAll(inner) => inner == shared || reaches(shared, inner)
    case _: Named[A]     => false
