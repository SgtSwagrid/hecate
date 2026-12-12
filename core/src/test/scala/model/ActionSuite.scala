package com.alecdorrington.hecate
package model

import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

/** The actions of the essays these tests name, one sent by a name of its own. */
enum EssayAction extends Action.Named[EssayAction] derives Action.Names:

  case View, Comment

  case Publish

  override def name: String = this match
    case Publish => "release"
    case _       => toString.toLowerCase

class ActionSuite extends FunSuite:

  private type Standard = Action[Action.Standard]

  private val view: Standard = Action.View

  test("actions go by codes, sharing nested in them, and back"):
    List[(Standard, String)](
      view                                       -> "view",
      Action.Share(view)                         -> "share(view)",
      Action.ShareAll(view)                      -> "share*(view)",
      Action.Share(Action.ShareAll(Action.Edit)) -> "share(share*(edit))",
    ).foreach((action, code) =>
      assertEquals(action.code, code)
      assertEquals(
        Action.fromCode[Action.Standard](code),
        Some(action),
      )
      assertEquals(action.asJson, Json.fromString(code))
      assertEquals(
        Json.fromString(code).as[Standard],
        Right(action),
      ),
    )
    List(
      "",
      "share(",
      "share()",
      "vi(ew",
      "share*view",
      "a*b",
      "comment",
      "View",
    ).foreach(code =>
      assertEquals(
        Action.fromCode[Action.Standard](code),
        None,
        code,
      ),
    )
    assert(Json.fromString("share(").as[Standard].isLeft)
    assert(Json.fromString("comment").as[Standard].isLeft)

  test("an enumeration's cases are its kind's named actions, by name"):
    assertEquals(
      summon[Action.Names[EssayAction]].values,
      List[Action.Named[EssayAction]](
        EssayAction.View,
        EssayAction.Comment,
        EssayAction.Publish,
      ),
    )
    assertEquals(EssayAction.Comment.name, "comment")
    assertEquals(EssayAction.Comment.code, "comment")
    assertEquals(EssayAction.Publish.code, "release")

  test("an enumeration names the actions of itself alone"):
    // A slip naming another kind's enumeration is caught where it is made.
    assert(
      compileErrors(
        "enum Slip extends Action.Named[EssayAction] { case Approve }",
      ).nonEmpty,
    )

  test("a set of actions is read without those its reader does not know"):
    val sent = Json.arr(
      "view".asJson,
      "share(comment)".asJson,
      "archive".asJson,
      "share*(archive)".asJson,
    )
    assertEquals(
      sent.as[Set[Action[EssayAction]]],
      Right(Set[Action[EssayAction]](
        EssayAction.View,
        Action.Share(EssayAction.Comment),
      )),
    )
    assertEquals(
      Json
        .obj("value" -> 1.asJson, "actions" -> sent)
        .as[Permitted[Int, EssayAction]]
        .map(_.actions.size),
      Right(2),
    )
    // One action alone is still read strictly.
    assert("archive".asJson.as[Action[EssayAction]].isLeft)

  test("an action is read back from its code among its kind's own alone"):
    List[Action[EssayAction]](
      EssayAction.View,
      EssayAction.Comment,
      EssayAction.Publish,
      Action.Share(EssayAction.Comment),
      Action.ShareAll(EssayAction.Publish),
      Action.Share(Action.ShareAll(Action.Share(EssayAction.View))),
    ).foreach(action =>
      assertEquals(
        Action.fromCode[EssayAction](action.code),
        Some(action),
        action.code,
      )
      assertEquals(
        action.asJson.as[Action[EssayAction]],
        Right(action),
      ),
    )
    assertEquals(
      Action.Share(Action.ShareAll(EssayAction.Publish)).code,
      "share(share*(release))",
    )
    // Another kind's action, a case's own name once another is given, and
    // sharing what the kind never names.
    List(
      "edit",
      "publish",
      "Comment",
      "share(edit)",
      "share*(share(delete))",
    ).foreach(code =>
      assertEquals(
        Action.fromCode[EssayAction](code),
        None,
        code,
      ),
    )
    assertEquals(
      Action.fromCode[Action.Standard]("comment"),
      None,
    )

  test("the action a share names is found at any depth"):
    assertEquals(
      Action.namedIn(Action.Share(Action.ShareAll(EssayAction.Comment))),
      EssayAction.Comment,
    )
    assertEquals(Action.namedIn(view), Action.View)

  test("sharing at any depth covers sharing at every depth, and itself"):
    val held = Set[Standard](Action.ShareAll(view))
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
