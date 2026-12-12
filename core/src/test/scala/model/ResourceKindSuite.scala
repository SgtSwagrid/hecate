package com.alecdorrington.hecate
package model

import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class ResourceKindSuite extends FunSuite:

  private type Standard = Action[Action.Standard]

  private val standard = ResourceKind.standard("document")

  private val reviewer = Role("reviewer")

  /** Essays, which a reviewer sees and comments on, and an owner publishes. */
  private val essays = ResourceKind.of("essay")(
    reviewer.means(EssayAction.View, EssayAction.Comment),
    Role.Owner.owning(EssayAction.values*),
  )

  test("a standard kind's roles mean seeing, changing, then owning"):
    assertEquals(
      standard.actionsOf(Role.Viewer),
      Set[Standard](Action.View),
    )
    assertEquals(
      standard.actionsOf(Role.Editor),
      Set[Standard](Action.View, Action.Edit),
    )
    assert(standard.owns(standard.actionsOf(Role.Owner)))
    assertEquals(standard.owning, List(Role.Owner))
    assertEquals(
      standard.actionsOf(reviewer),
      Set.empty[Standard],
    )
    assert(!standard.accepts(reviewer))
    assertEquals(
      standard.rolesWith(Action.Edit),
      List(Role.Editor, Role.Owner),
    )
    assert(standard.rank(Role.Owner) > standard.rank(Role.Viewer))
    assertEquals(standard.rank(reviewer), -1)

  test("a role may be granted by whoever shares each of its actions"):
    val owner = standard.actionsOf(Role.Owner)
    assert(standard.mayGrant(owner, Role.Owner))
    assert(standard.mayGrant(owner, Role.Editor))
    val sharer = Set[Standard](Action.View, Action.Share(Action.View))
    assert(standard.mayGrant(sharer, Role.Viewer))
    assert(!standard.mayGrant(sharer, Role.Editor))
    // Taking an action is not sharing it.
    assert(
      !standard.mayGrant(
        standard.actionsOf(Role.Editor),
        Role.Viewer,
      ),
    )
    assert(!standard.mayGrant(owner, reviewer))

  test("a kind of the host's own names its own actions and roles"):
    assertEquals(
      essays.named,
      Set[Action.Named[EssayAction]](
        EssayAction.View,
        EssayAction.Comment,
        EssayAction.Publish,
      ),
    )
    assertEquals(essays.owning, List(Role.Owner))
    assertEquals(
      essays.rolesWith(EssayAction.Comment),
      List(reviewer, Role.Owner),
    )
    assertEquals(
      essays.rolesWith(EssayAction.Publish),
      List(Role.Owner),
    )
    // Sharing comments without seeing passes on no reviewer.
    assert(
      !essays.mayGrant(
        Set(Action.Share(EssayAction.Comment)),
        reviewer,
      ),
    )
    assert(essays.mayGrant(
      Set(
        Action.Share(EssayAction.Comment),
        Action.Share(EssayAction.View),
      ),
      reviewer,
    ))

  test("a role declared as owning takes and shares each action at any depth"):
    assertEquals(
      Role.Owner.owning(EssayAction.View, EssayAction.Comment),
      Role.Owner -> Set[Action[EssayAction]](
        EssayAction.View,
        EssayAction.Comment,
        Action.ShareAll(EssayAction.View),
        Action.ShareAll(EssayAction.Comment),
      ),
    )
    assertEquals(
      reviewer.means(EssayAction.View),
      reviewer -> Set[Action[EssayAction]](EssayAction.View),
    )

  test("a kind makes its resources and recognises them, and no other's"):
    val essay: Resource[EssayAction] = essays(7)
    assertEquals(essay.kind, "essay")
    assertEquals(essay.id, 7L)
    val found: Resource[?] = essay
    found match
      case standard(_) => fail("An essay was taken for a document.")
      case essays(id)  => assertEquals(id, 7L)
      case _           => fail("An essay was not recognised.")
    assertEquals(essays.of(found), Some(essay))
    assertEquals(standard.of(found), None)
    assertEquals(essays.unapply(standard(7)), None)
    assertEquals(
      ResourceKind.Group(3),
      Resource.group(3),
    )
    assertEquals(
      ResourceKind.User.of(Resource.user(4)),
      Some(Resource.user(4)),
    )
    assertEquals(
      ResourceKind.Group.of(Resource.user(4)),
      None,
    )

  test("a kind's actions are an enumeration of its own, and nothing else"):
    assertEquals(
      compileErrors(
        """ResourceKind.of("x")(Role.Owner.owning(EssayAction.View))""",
      ),
      "",
    )
    assert(compileErrors("""ResourceKind.of[String]("x")()""").nonEmpty)
    assert(compileErrors("""ResourceKind[String]("x", Nil)""").nonEmpty)
    // An action of one kind is no action of another.
    assert(compileErrors("essays.rolesWith(Action.View)").nonEmpty)
    assert(
      compileErrors("Role.Viewer.means(Action.View, EssayAction.View)").nonEmpty,
    )

  test("a resource is sent by its kind's name and its id, and back"):
    val sent = Json.obj("kind" -> "essay".asJson, "id" -> 7.asJson)
    assertEquals(essays.codec(essays(7)), sent)
    assertEquals(
      sent.as(using essays.codec),
      Right(essays(7)),
    )
    // A kind reads none but its own, even one of the same actions: an account
    // named in a document's place is refused, never taken for a document.
    val account = Json.obj("kind" -> "user".asJson, "id" -> 7.asJson)
    assert(account.as(using standard.codec).isLeft)
    assert(account.as(using essays.codec).isLeft)
    assertEquals(
      account.as(using ResourceKind.User.codec),
      Right(Resource.user(7)),
    )
    // Nothing reads a resource as of a kind without that kind.
    assert(compileErrors("sent.as[Resource[EssayAction]]").nonEmpty)
    // One of a kind yet unknown is recognised by its kind once read.
    val read = sent.as[Resource[?]]
    assertEquals(read.map(_.kind), Right("essay"))
    assertEquals(
      read.toOption.flatMap(essays.of),
      Some(essays(7)),
    )
    assertEquals(
      read.toOption.flatMap(standard.of),
      None,
    )
    assertEquals(read.map(Resource.any(_)), Right(sent))
