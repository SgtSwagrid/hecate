package com.alecdorrington.hecate
package client

import com.alecdorrington.hecate.model.SuggestedPassword
import munit.FunSuite

class RandomnessSuite extends FunSuite:

  test("the browser's bytes are unsigned, and go on past one batch"):
    val bytes = Randomness.bytes.take(1000).toList
    assertEquals(bytes.size, 1000)
    assert(bytes.forall(byte => byte >= 0 && byte <= 255))
    // A thousand bytes all below 128 would be a sign bit lost, not chance.
    assert(bytes.exists(_ > 127))

  test("a password is suggested from the browser's bytes"):
    assert(SuggestedPassword.from(Randomness.bytes, 40).length >= 40)
    assertNotEquals(
      SuggestedPassword.from(Randomness.bytes),
      SuggestedPassword.from(Randomness.bytes),
    )
