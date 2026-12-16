package com.alecdorrington.hecate
package model

/**
  * A generator of passwords to suggest: to someone setting a password for
  * another person, who then reads it out or writes it down, or to a form that
  * offers to make one up. A suggestion is groups of four characters joined by
  * hyphens (`k7mq-x2hd-9fpw`), drawn from 31 lower-case letters and digits,
  * none mistaken for another (no `i`, `l`, `o`, `0` or `1`). Each character
  * carries just under five bits (the base-2 logarithm of 31, about 4.95), so
  * the three groups of the shortest suggestion carry about 59, and each further
  * group about 20 more.
  *
  * It is pure: the randomness is whatever bytes it is given, a
  * `java.security.SecureRandom`'s on a server and the browser's `crypto`'s in a
  * client, and a suggestion is only as unpredictable as they are.
  */
object SuggestedPassword:

  /** The characters a suggestion is drawn from, none mistaken for another. */
  val alphabet: String = "abcdefghjkmnpqrstuvwxyz23456789"

  /** The number of characters in each group. */
  val groupLength: Int = 4

  /** The fewest groups a suggestion has, whatever length is asked for. */
  val fewestGroups: Int = 3

  /** The character between two groups. */
  val separator: Char = '-'

  // The bytes below this are as many for each character of the alphabet, so a
  // byte at or above it is drawn again rather than favouring the first few.
  private val unbiased = 256 - 256 % alphabet.length

  /**
    * Counts the groups of a suggestion.
    *
    * @param minLength
    *   The fewest characters the password may have, hyphens included, as
    *   [[AuthRules.minPasswordLength]] tells.
    *
    * @return
    *   The number of groups: the fewest making it that long, and at least
    *   [[fewestGroups]].
    */
  def groups(minLength: Int): Int = math.max(
    fewestGroups,
    ((minLength.toLong + groupLength + 1) / (groupLength + 1)).toInt,
  )

  /**
    * Measures a suggestion.
    *
    * @param minLength
    *   The fewest characters the password may have, hyphens included.
    *
    * @return
    *   The number of characters of a suggestion, hyphens included, never fewer
    *   than `minLength`.
    */
  def length(minLength: Int): Int = groups(minLength) * (groupLength + 1) - 1

  /**
    * Draws characters of the [[alphabet]], each as likely as any other, by
    * rejection sampling: a byte that would favour some characters is passed
    * over, so about one byte in thirty-two is.
    *
    * @param bytes
    *   The random bytes, of which only the low eight bits of each are read, so
    *   that signed bytes (`-128` to `127`) and unsigned (`0` to `255`) serve
    *   alike.
    *
    * @return
    *   The characters drawn, one for each byte not passed over.
    */
  def characters(bytes: Iterator[Int]): Iterator[Char] = bytes
    .map(_ & 0xFF)
    .filter(_ < unbiased)
    .map(byte => alphabet.charAt(byte % alphabet.length))

  /**
    * Suggests a password.
    *
    * @param bytes
    *   The random bytes to draw it from, as [[characters]] reads them: an
    *   endless source, cryptographically secure wherever the password is to be
    *   used. A source that runs out is refused with an
    *   `IllegalArgumentException` rather than answered with a shorter password.
    *
    * @param minLength
    *   The fewest characters the password may have, hyphens included.
    *
    * @return
    *   A password of [[groups]] groups, so of [[length]] characters.
    */
  def from(bytes: Iterator[Int], minLength: Int = 0): String =
    val drawn = characters(bytes).take(groups(minLength) * groupLength).toList
    require(
      drawn.size == groups(minLength) * groupLength,
      "The source of random bytes ran out.",
    )
    drawn.grouped(groupLength).map(_.mkString).mkString(separator.toString)
