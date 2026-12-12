package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, reach, register}
import TestDb.tables.profile.api.*
import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Access, Grant, GroupDetails, Invitee, Resource, Subject,
}
import munit.CatsEffectSuite

class GrantStoreSuite extends CatsEffectSuite:

  private val document      = Resource("document", 1)
  private val otherDocument = Resource("document", 2)

  private def withStore
    (name: String)
    (check: (GrantStore, TestDb) => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"grants-$name")
    .use(db => check(GrantStore(TestDb.tables, db), db))

  test("access is the highest grant reaching one's subjects, and no other"):
    withStore("access"): (grants, db) =>
      val unreadable = Resource("document", 3)
      for
        _ <- grant(grants, db)(document, Subject.User(1), Access.View)
        _ <- grant(grants, db)(document, Subject.Group(10), Access.Own)
        // A stored level this version cannot read confers nothing.
        _ <- db.run(
          TestDb.tables.grants += GrantRow(
            0,
            "document",
            unreadable.id,
            "user",
            1,
            "admin",
          ),
        )
        highest   <- db.run(grants.accessOf(reach(1, 10), document))
        personal  <- db.run(grants.accessOf(reach(1), document))
        member    <- db.run(grants.accessOf(reach(2, 10), document))
        outside   <- db.run(grants.accessOf(reach(2, 11), document))
        namesake  <- db.run(grants.accessOf(reach(10), document))
        ungranted <- db.run(grants.accessOf(reach(1, 10), otherDocument))
        unread    <- db.run(grants.accessOf(reach(1), unreadable))
        over      <- grants.over(unreadable)
      yield
        assertEquals(highest, Some(Access.Own))
        assertEquals(personal, Some(Access.View))
        assertEquals(member, Some(Access.Own))
        // A user and a group sharing an identifier are not confused.
        assertEquals(
          (outside, namesake, ungranted, unread),
          (None, None, None, None),
        )
        assertEquals(over, List.empty)

  test("regranting replaces one's access, and revoking it spares others"):
    withStore("regrant"): (grants, db) =>
      for
        _      <- grant(grants, db)(document, Subject.User(1), Access.Own)
        _      <- grant(grants, db)(document, Subject.User(1), Access.View)
        _      <- grant(grants, db)(document, Subject.User(2), Access.Edit)
        access <- db.run(grants.accessOf(reach(1), document))
        all    <- grants.over(document)
        _      <- db.run(grants.revoke(document, Subject.User(1)))
        gone   <- db.run(grants.accessOf(reach(1), document))
        kept   <- db.run(grants.accessOf(reach(2), document))
      yield
        assertEquals(access, Some(Access.View))
        assertEquals(
          all.toSet,
          Set(
            Grant(document, Subject.User(1), Access.View),
            Grant(document, Subject.User(2), Access.Edit),
          ),
        )
        assertEquals(gone, None)
        assertEquals(kept, Some(Access.Edit))

  test("revoking over a resource, or what subjects hold, spares the rest"):
    withStore("revoke"): (grants, db) =>
      val thirdDocument = Resource("document", 3)
      for
        _ <- grant(grants, db)(
          document,
          Subject.Group(10),
          Access.View,
        )
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Access.Edit,
        )
        _ <- grant(grants, db)(
          document,
          Subject.Group(11),
          Access.View,
        )
        _ <- grant(grants, db)(document, Subject.User(10), Access.Edit)
        _ <- grant(grants, db)(
          thirdDocument,
          Subject.User(1),
          Access.Own,
        )
        _         <- db.run(grants.revokeHeldBy(List.empty))
        untouched <- grants.over(document)
        _         <- db.run(grants.revokeHeldBy(List(Subject.Group(10))))
        held      <- grants.over(document)
        other     <- grants.over(otherDocument)
        _         <- db.run(grants.revokeOver(document))
        gone      <- grants.over(document)
        kept      <- grants.over(thirdDocument)
      yield
        assertEquals(untouched.size, 3)
        assertEquals(
          held.map(_.subject).toSet,
          Set(Subject.Group(11), Subject.User(10)),
        )
        assertEquals(other, List.empty)
        assertEquals(gone, List.empty)
        assertEquals(
          kept.map(_.subject),
          List(Subject.User(1)),
        )

  test("the grants over several resources are read in one, and no others"):
    withStore("over-all"): (grants, db) =>
      for
        _ <- grant(grants, db)(document, Subject.User(1), Access.Own)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Access.View,
        )
        _ <- grant(grants, db)(
          Resource("document", 3),
          Subject.User(2),
          Access.Own,
        )
        _ <- grant(grants, db)(
          Resource("folder", 1),
          Subject.User(3),
          Access.Own,
        )
        both <- grants.overAll("document", List(1L, 2L, 2L))
        none <- grants.overAll("document", Nil)
      yield
        assertEquals(
          both.toSet,
          Set(
            Grant(document, Subject.User(1), Access.Own),
            Grant(
              otherDocument,
              Subject.Group(10),
              Access.View,
            ),
          ),
        )
        assertEquals(none, Nil)

  test("a kind's resources are listed by the highest access held over each"):
    withStore("accessible"): (grants, db) =>
      for
        _ <- grant(grants, db)(document, Subject.User(1), Access.View)
        _ <- grant(grants, db)(document, Subject.Group(10), Access.Own)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Access.Edit,
        )
        _ <- grant(grants, db)(
          Resource("folder", 3),
          Subject.User(1),
          Access.Own,
        )
        held <- db.run(grants.levelsOf(reach(1, 10), "document"))
        owns <-
          db.run(grants.accessibleAt(reach(1, 10), "document", Access.Own))
        edits <-
          db.run(grants.accessibleAt(reach(1, 10), "document", Access.Edit))
        views  <- db.run(grants.accessibleAt(reach(1), "document", Access.View))
        others <- db.run(grants.accessibleAt(reach(2), "document", Access.View))
      yield
        assertEquals(
          held,
          Map(1L -> Access.Own, 2L -> Access.Edit),
        )
        assertEquals(owns, Set(1L))
        assertEquals(edits, Set(1L, 2L))
        assertEquals(views, Set(1L))
        assertEquals(others, Set.empty[Long])

  test(
    "a grant to a group reaches its member groups' members, not the reverse",
  ):
    TestDb
      .open("grants-within")
      .use: db =>
        val groups = GroupStore(TestDb.tables, db)
        val users  = UserStore(TestDb.tables, db)
        val grants = GrantStore(TestDb.tables, db)
        for
          owner <- register(users, "manager")
          inner <- register(users, "inner")
          outer <- register(users, "outer")
          dept  <- groups.create(owner.id, GroupDetails("Sales"))
          team  <- groups.create(
            owner.id,
            GroupDetails("Retail", List(dept.id)),
          )
          _ <- enrol(groups, owner, team.id, inner)
          _ <- enrol(groups, owner, dept.id, outer)
          _ <- grant(grants, db)(
            document,
            Subject.Group(dept.id),
            Access.View,
          )
          _ <- grant(grants, db)(
            otherDocument,
            Subject.Group(team.id),
            Access.Edit,
          )
          down <- grants.access(inner.id, document)
          up   <- grants.access(outer.id, otherDocument)
        yield
          assertEquals(down, Some(Access.View))
          assertEquals(up, None)

  test("an invitation, pending or declined, never satisfies a group grant"):
    TestDb
      .open("grants-invited")
      .use: db =>
        val groups = GroupStore(TestDb.tables, db)
        val users  = UserStore(TestDb.tables, db)
        val grants = GrantStore(TestDb.tables, db)
        for
          owner    <- register(users, "manager")
          employee <- register(users, "employee")
          team     <- groups.create(owner.id, GroupDetails("Retail"))
          _        <- grant(grants, db)(
            document,
            Subject.Group(team.id),
            Access.View,
          )
          _ <- groups.invite(
            owner.id,
            team.id,
            Invitee.User(employee.username),
          )
          pending  <- grants.access(employee.id, document)
          invited  <- groups.invitations(employee.id)
          _        <- groups.decline(employee.id, invited.head.id)
          declined <- grants.access(employee.id, document)
          _        <- groups.invite(
            owner.id,
            team.id,
            Invitee.User(employee.username),
          )
          again    <- groups.invitations(employee.id)
          _        <- groups.accept(employee.id, again.head.id)
          accepted <- grants.access(employee.id, document)
        yield
          assertEquals(pending, None)
          assertEquals(declined, None)
          assertEquals(accepted, Some(Access.View))

  test("one owns solely what nobody else owns, and alone what nobody holds"):
    withStore("sole"): (grants, db) =>
      val give_         = grant(grants, db)
      val thirdDocument = Resource("document", 3)
      val notes         = Resource("note", 1)
      val shared        = Resource("folder", 7)
      for
        _ <- give_(document, Subject.User(1), Access.Own)
        _ <- give_(
          otherDocument,
          Subject.User(1),
          Access.Own,
        )
        _ <- give_(
          otherDocument,
          Subject.User(2),
          Access.Own,
        )
        _ <- give_(
          thirdDocument,
          Subject.User(1),
          Access.Own,
        )
        _ <- give_(
          thirdDocument,
          Subject.Group(2),
          Access.View,
        )
        _ <- give_(
          Resource("folder", 5),
          Subject.User(1),
          Access.Edit,
        )
        _ <- give_(
          Resource("folder", 6),
          Subject.User(3),
          Access.Own,
        )
        // A group holding Own counts as another owner.
        _     <- give_(shared, Subject.User(1), Access.Own)
        _     <- give_(shared, Subject.Group(1), Access.Own)
        _     <- give_(notes, Subject.User(1), Access.Own)
        sole  <- db.run(grants.ownedSolelyBy(Seq(Subject.User(1))))
        alone <- db.run(grants.ownedAlone(1, "document").result)
        none  <- db.run(grants.ownedAlone(2, "document").result)
      yield
        assertEquals(
          sole.toSet,
          Set(document, thirdDocument, notes),
        )
        assertEquals(alone, Seq(document.id))
        assertEquals(none, Seq.empty)

  test("a transaction reads the grants over a resource, its own included"):
    withStore("granted"): (grants, db) =>
      val third = Resource("document", 3)
      val write = grants.grant(Grant(third, Subject.User(1), Access.Edit))
      for
        _ <- grant(grants, db)(document, Subject.User(1), Access.Own)
        _ <- grant(grants, db)(document, Subject.Group(2), Access.View)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.User(3),
          Access.Edit,
        )
        inside   <- db.run(grants.granted(document))
        beside   <- grants.over(document)
        composed <- db.run(write.andThen(grants.granted(third)).transactionally)
      yield
        assertEquals(inside.toSet, beside.toSet)
        assertEquals(
          inside.map(_.subject).toSet,
          Set(Subject.User(1), Subject.Group(2)),
        )
        assertEquals(
          composed.map(_.access),
          List(Access.Edit),
        )
