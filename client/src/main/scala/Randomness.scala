package com.alecdorrington.hecate
package client

import org.scalajs.dom
import scala.scalajs.js.typedarray.Uint8Array

/**
  * The browser's cryptographically secure randomness
  * (`crypto.getRandomValues`), as
  * [[com.alecdorrington.hecate.model.SuggestedPassword]] draws from it.
  */
object Randomness:

  // Enough for a suggested password in one request of the browser.
  private val batch = 64

  /**
    * Draws random bytes, a batch at a time as they are asked for.
    *
    * @return
    *   An endless source of bytes, each from `0` to `255`.
    */
  def bytes: Iterator[Int] = Iterator.continually(fresh).flatten

  private def fresh: Iterator[Int] =
    val drawn = new Uint8Array(batch)
    dom.crypto.getRandomValues(drawn)
    Iterator.tabulate(batch)(drawn(_).toInt)
