package com.alecdorrington.hecate
package model

import io.circe.syntax.*
import munit.FunSuite

class PermittedSuite extends FunSuite:

  private val permitted = Permitted(
    Grant(
      Resource("document", 7),
      Subject.Group(3),
      Role.Owner,
    ),
    Set(Action.View, Action.Share(Action.Edit)),
  )

  test("a permitted value is sent with the reader's actions by code, and back"):
    assertEquals(
      permitted.asJson.hcursor.downField("actions").as[Set[String]],
      Right(Set("view", "share(edit)")),
    )
    assert(permitted.may(Action.Share(Action.Edit)))
    assert(!permitted.may(Action.Edit))
    assertEquals(
      permitted.asJson.as[Permitted[Grant]],
      Right(permitted),
    )
