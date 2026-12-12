package com.alecdorrington.hecate
package model

import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class PermittedSuite extends FunSuite:

  private val document = ResourceKind.standard("document")

  private val permitted = Permitted[Grant, Action.Standard](
    Grant(
      document(7),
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
      permitted.asJson.as[Permitted[Grant, Action.Standard]],
      Right(permitted),
    )

  test("a permitted value's actions are read as its kind's own alone"):
    val essay = Permitted[String, EssayAction](
      "An essay",
      Set(
        EssayAction.Comment,
        Action.ShareAll(EssayAction.Publish),
      ),
    )
    assertEquals(
      essay.asJson,
      Json.obj(
        "value"   -> "An essay".asJson,
        "actions" -> Set("comment", "share*(release)").asJson,
      ),
    )
    assertEquals(
      essay.asJson.as[Permitted[String, EssayAction]],
      Right(essay),
    )
    assert(essay.may(Action.Share(EssayAction.Publish)))
    assert(!essay.may(EssayAction.Publish))
    // Actions of another kind are no actions of this one: read as it, the
    // value lets its reader do nothing, as a set leaves out what is unknown.
    assertEquals(
      essay.asJson.as[Permitted[String, Action.Standard]].map(_.actions),
      Right(Set.empty[Action[Action.Standard]]),
    )
