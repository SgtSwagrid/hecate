package com.alecdorrington.hecate
package model

import io.circe.{Codec, Decoder, Encoder}

/**
  * A value with the actions its reader may take over it, resolved per reader
  * and request, and never stored.
  *
  * @tparam X
  *   The type of the value.
  *
  * @tparam A
  *   The enumeration of named actions of the value's kind of resource.
  *
  * @param value
  *   The value.
  *
  * @param actions
  *   The actions the reader may take over the value.
  */
final case class Permitted[+X, A <: Action.Named[A]]
  (value: X, actions: Set[Action[A]]):

  /**
    * Checks whether the reader may take an action.
    *
    * @param action
    *   The action.
    *
    * @return
    *   Whether the actions held cover it.
    */
  def may(action: Action[A]): Boolean = action.coveredBy(actions)

object Permitted:

  given [
    X : Encoder : Decoder,
    A <: Action.Named[A] : Action.Names,
  ]: Codec.AsObject[Permitted[X, A]] = Codec.forProduct2("value", "actions")(
    Permitted[X, A](_, _),
  )(permitted => (permitted.value, permitted.actions))
