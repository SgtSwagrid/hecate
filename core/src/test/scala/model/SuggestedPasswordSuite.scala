package com.alecdorrington.hecate
package model

import munit.FunSuite

class SuggestedPasswordSuite extends FunSuite:

  /** Every byte in turn, for ever: a source as even as a random one. */
  private def everyByte: Iterator[Int] = Iterator
    .continually(Iterator.range(0, 256))
    .flatten

  test("a suggestion is three groups of four characters, joined by hyphens"):
    assertEquals(
      SuggestedPassword.from(everyByte),
      "abcd-efgh-jkmn",
    )
    assertEquals(SuggestedPassword.length(0), 14)

  test("the alphabet holds no look-alikes, and nothing twice"):
    assertEquals(SuggestedPassword.alphabet.length, 31)
    assertEquals(
      SuggestedPassword.alphabet.distinct,
      SuggestedPassword.alphabet,
    )
    assert(!SuggestedPassword.alphabet.exists("ilo01".contains(_)))
    assert(
      SuggestedPassword
        .alphabet
        .forall(character =>
          ('a' to 'z').contains(character) || character.isDigit,
        ),
    )

  test("a suggestion is always as long as the rules ask, in whole groups"):
    (-5 to 300).foreach: minLength =>
      val password = SuggestedPassword.from(everyByte, minLength)
      val groups   = password.split('-').toList
      assert(password.length >= minLength, password)
      assertEquals(
        password.length,
        SuggestedPassword.length(minLength),
      )
      assertEquals(
        groups.size,
        SuggestedPassword.groups(minLength),
      )
      assert(groups.size >= SuggestedPassword.fewestGroups)
      assert(
        groups.forall(group =>
          group.length == SuggestedPassword.groupLength &&
          group.forall(SuggestedPassword.alphabet.contains(_)),
        ),
        password,
      )

  test("no more groups are made than the length asked for needs"):
    assertEquals(SuggestedPassword.groups(14), 3)
    assertEquals(SuggestedPassword.groups(15), 4)
    assertEquals(SuggestedPassword.groups(19), 4)
    assertEquals(SuggestedPassword.groups(20), 5)
    assertEquals(
      SuggestedPassword.groups(Int.MinValue),
      3,
    )
    assert(SuggestedPassword.length(Int.MaxValue - 8) >= Int.MaxValue - 8)

  test("every character is as likely as any other, given every byte once"):
    val drawn = SuggestedPassword.characters(Iterator.range(0, 256)).toList
    assertEquals(drawn.size, 248)
    assertEquals(
      drawn.groupMapReduce(identity)(_ => 1)(_ + _),
      SuggestedPassword.alphabet.map(_ -> 8).toMap,
    )

  test("signed bytes are read as unsigned ones, never out of the alphabet"):
    assertEquals(
      SuggestedPassword.characters(Iterator.range(-128, 128)).toList.sorted,
      SuggestedPassword.characters(Iterator.range(0, 256)).toList.sorted,
    )
    assertEquals(
      SuggestedPassword.characters(Iterator(-1, 255, 248, -8)).toList,
      List.empty,
    )
    assertEquals(
      SuggestedPassword.characters(Iterator(-256, 0, 31, 247, -9)).mkString,
      "aaa99",
    )

  test("a byte that would favour a character is passed over, not wrapped"):
    assertEquals(
      SuggestedPassword.from(
        Iterator.continually(List(255, 250, 0, 248, 30)).flatten,
      ),
      "a9a9-a9a9-a9a9",
    )

  test("a source that runs out is refused, not answered with less"):
    intercept[IllegalArgumentException](
      SuggestedPassword.from(Iterator.fill(11)(0)),
    )
    assertEquals(
      SuggestedPassword.from(Iterator.fill(12)(0)),
      "aaaa-aaaa-aaaa",
    )
