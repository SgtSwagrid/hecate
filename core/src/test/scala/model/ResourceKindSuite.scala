package com.alecdorrington.hecate
package model

import munit.FunSuite

class ResourceKindSuite extends FunSuite:

  private val standard = ResourceKind.standard("document")

  private val share = Action.Share(_)

  test("a standard kind's roles mean seeing, changing, then owning"):
    assertEquals(
      standard.actionsOf(Role.Viewer),
      Set(Action.View),
    )
    assertEquals(
      standard.actionsOf(Role.Editor),
      Set(Action.View, Action.Edit),
    )
    assert(standard.owns(standard.actionsOf(Role.Owner)))
    assertEquals(standard.owning, List(Role.Owner))
    assertEquals(
      standard.actionsOf(Role("reviewer")),
      Set.empty,
    )
    assert(!standard.accepts(Role("reviewer")))
    assertEquals(
      standard.rolesWith(Action.Edit),
      List(Role.Editor, Role.Owner),
    )
    assert(standard.rank(Role.Owner) > standard.rank(Role.Viewer))
    assertEquals(standard.rank(Role("reviewer")), -1)

  test("a role may be granted by whoever shares each of its actions"):
    val owner = standard.actionsOf(Role.Owner)
    assert(standard.mayGrant(owner, Role.Owner))
    assert(standard.mayGrant(owner, Role.Editor))
    val sharer = Set(Action.View, share(Action.View))
    assert(standard.mayGrant(sharer, Role.Viewer))
    assert(!standard.mayGrant(sharer, Role.Editor))
    // Taking an action is not sharing it.
    assert(
      !standard.mayGrant(
        standard.actionsOf(Role.Editor),
        Role.Viewer,
      ),
    )
    assert(!standard.mayGrant(owner, Role("reviewer")))

  test("a kind of the host's own names its own actions and roles"):
    val comment  = Action.Named("comment")
    val reviewer = Role("reviewer")
    val kind     = ResourceKind(
      "essay",
      List(
        reviewer   -> Set(Action.View, comment),
        Role.Owner -> Set(Action.View, comment).flatMap(action =>
          Set(action, Action.ShareAll(action)),
        ),
      ),
    )
    assertEquals(kind.named, Set(Action.View, comment))
    assertEquals(kind.owning, List(Role.Owner))
    assertEquals(
      kind.rolesWith(comment),
      List(reviewer, Role.Owner),
    )
    // Sharing comments without seeing passes on no reviewer.
    assert(!kind.mayGrant(Set(share(comment)), reviewer))
    assert(kind.mayGrant(
      Set(share(comment), share(Action.View)),
      reviewer,
    ))
