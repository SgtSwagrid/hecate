package com.alecdorrington.hecate
package model

import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class ActionSuite extends FunSuite:

  private val view = Action.View

  test("actions go by codes, sharing nested in them, and back"):
    List(
      view                                       -> "view",
      Action.Share(view)                         -> "share(view)",
      Action.ShareAll(view)                      -> "share*(view)",
      Action.Share(Action.ShareAll(Action.Edit)) -> "share(share*(edit))",
    ).foreach((action, code) =>
      assertEquals(action.code, code)
      assertEquals(Action.fromCode(code), Some(action))
      assertEquals(action.asJson, Json.fromString(code)),
    )
    List(
      "",
      "share(",
      "share()",
      "vi(ew",
      "share*view",
      "a*b",
    ).foreach(code => assertEquals(Action.fromCode(code), None, code))
    assert(Json.fromString("share(").as[Action].isLeft)

  test("sharing at any depth covers sharing at every depth, and itself"):
    val held = Set(Action.ShareAll(view))
    assert(Action.Share(view).coveredBy(held))
    assert(Action.Share(Action.Share(view)).coveredBy(held))
    assert(Action.Share(Action.ShareAll(view)).coveredBy(held))
    assert(Action.ShareAll(view).coveredBy(held))
    // Sharing is not taking the action, nor sharing another.
    assert(!view.coveredBy(held))
    assert(!Action.Share(Action.Edit).coveredBy(held))
    assert(Action.ShareAll(Action.Share(view)).coveredBy(held))
    assert(Action.Share(Action.ShareAll(Action.Share(view))).coveredBy(held))
    assert(!Action.ShareAll(Action.Share(Action.Edit)).coveredBy(held))

  test("sharing once covers only itself"):
    val held = Set(view, Action.Share(view))
    assert(view.coveredBy(held))
    assert(Action.Share(view).coveredBy(held))
    assert(!Action.Share(Action.Share(view)).coveredBy(held))
    assert(!Action.ShareAll(view).coveredBy(held))

  test("a role goes by its name"):
    assertEquals(
      Role.Editor.asJson,
      Json.fromString("editor"),
    )
    assertEquals(
      Json.fromString("editor").as[Role],
      Right(Role.Editor),
    )
    assert(Json.fromString("").as[Role].isLeft)
