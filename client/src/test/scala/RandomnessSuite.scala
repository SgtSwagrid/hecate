package com.alecdorrington.hecate
package client

import com.alecdorrington.hecate.model.{AuthRules, SuggestedPassword}
import munit.FunSuite

class RandomnessSuite extends FunSuite:

  test("the browser's bytes are unsigned, and go on past one batch"):
    val bytes = Randomness.bytes.take(1000).toList
    assertEquals(bytes.size, 1000)
    assert(bytes.forall(byte => byte >= 0 && byte <= 255))
    // A thousand bytes all below 128 would be a sign bit lost, not chance.
    assert(bytes.exists(_ > 127))

  test("a password suggested for the rules is long enough for them"):
    List(0, 8, 14, 15, 40).foreach: minLength =>
      val password = AccountsState.suggestedPassword(
        AuthRules(minLength, false, false, false),
      )
      assertEquals(
        password.length,
        SuggestedPassword.length(minLength),
      )
      assert(password.length >= minLength)
      assert(password.forall(character =>
        SuggestedPassword.alphabet.contains(character) ||
        character == SuggestedPassword.separator,
      ))

  test("two suggestions differ"):
    val rules = AuthRules(8, false, false, false)
    assertNotEquals(
      AccountsState.suggestedPassword(rules),
      AccountsState.suggestedPassword(rules),
    )
