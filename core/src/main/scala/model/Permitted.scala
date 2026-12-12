package com.alecdorrington.hecate
package model

import io.circe.Codec

/**
  * A value with the actions its reader may take over it, resolved per reader
  * and request, and never stored.
  *
  * @tparam X
  *   The type of the value.
  *
  * @param value
  *   The value.
  *
  * @param actions
  *   The actions the reader may take over the value.
  */
final case class Permitted[+X]
  (value: X, actions: Set[Action])
  derives Codec.AsObject:

  /**
    * Checks whether the reader may take an action.
    *
    * @param action
    *   The action.
    *
    * @return
    *   Whether the actions held cover it.
    */
  def may(action: Action): Boolean = action.coveredBy(actions)
