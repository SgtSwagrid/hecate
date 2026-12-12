package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, reach, register}
import TestDb.tables.profile.api.*
import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, Grant, GroupDetails, Invitee, Resource, ResourceKind, Role, Subject,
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
    .use(db => check(TestDb.grantStore(db), db))

  test("access is the highest grant reaching one's subjects, and no other"):
    withStore("access"): (grants, db) =>
      val unreadable = Resource("document", 3)
      for
        _ <- grant(grants, db)(document, Subject.User(1), Role.Viewer)
        _ <- grant(grants, db)(document, Subject.Group(10), Role.Owner)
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
        highest <- db
          .run(grants.actionsHeld(reach(1, 10), document))
          .map(TestDb.roleOf(document.kind, _))
        personal <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(document.kind, _))
        member <- db
          .run(grants.actionsHeld(reach(2, 10), document))
          .map(TestDb.roleOf(document.kind, _))
        outside <- db
          .run(grants.actionsHeld(reach(2, 11), document))
          .map(TestDb.roleOf(document.kind, _))
        namesake <- db
          .run(grants.actionsHeld(reach(10), document))
          .map(TestDb.roleOf(document.kind, _))
        ungranted <- db
          .run(grants.actionsHeld(reach(1, 10), otherDocument))
          .map(TestDb.roleOf(otherDocument.kind, _))
        unread <- db
          .run(grants.actionsHeld(reach(1), unreadable))
          .map(TestDb.roleOf(unreadable.kind, _))
        over     <- grants.over(unreadable)
        stranded <- grants.unaccepted
      yield
        assertEquals(highest, Some(Role.Owner))
        assertEquals(personal, Some(Role.Viewer))
        assertEquals(member, Some(Role.Owner))
        // A user and a group sharing an identifier are not confused.
        assertEquals(
          (outside, namesake, ungranted, unread),
          (None, None, None, None),
        )
        assertEquals(over, List.empty)
        // The host finds what confers nothing when it starts.
        assertEquals(
          stranded,
          List(Grant(
            unreadable,
            Subject.User(1),
            Role("admin"),
          )),
        )

  test("a kind's roles mean its actions, and sharing at any depth covers all"):
    withStore("actions"): (grants, db) =>
      val essay = Resource("essay", 1)
      for
        _        <- grant(grants, db)(essay, Subject.User(1), TestDb.curator)
        _        <- grant(grants, db)(essay, Subject.User(2), Role.Owner)
        curated  <- grants.actions(1, essay)
        mayShare <- grants.may(1, essay, Action.Share(Action.Edit))
        deeper   <- grants.may(
          1,
          essay,
          Action.Share(Action.Share(Action.Edit)),
        )
        owned <- grants.may(
          2,
          essay,
          Action.Share(Action.Share(Action.Edit)),
        )
        sharers  <- grants.holders(essay, Action.Share(Action.View))
        deleters <- grants.holders(essay, Action.Delete)
        editable <- grants.accessible(1, "essay", Action.Edit)
        over     <- grants.actionsOver(1, "essay")
      yield
        assertEquals(
          curated,
          TestDb.essays.actionsOf(TestDb.curator),
        )
        assert(mayShare)
        assert(!deeper)
        assert(owned)
        assertEquals(sharers, Set(1L, 2L))
        assertEquals(deleters, Set(2L))
        assertEquals(editable, Set(1L))
        assertEquals(over, Map(1L -> curated))

  test("a role is raised only to more, and a role not accepted is refused"):
    withStore("raise"): (grants, db) =>
      val essay = Resource("essay", 1)
      val one   = Subject.User(1)
      for
        _      <- db.run(grants.raise(Grant(essay, one, TestDb.curator)))
        _      <- db.run(grants.raise(Grant(essay, one, Role.Editor)))
        kept   <- grants.over(essay)
        _      <- db.run(grants.raise(Grant(essay, one, Role.Owner)))
        raised <- grants.over(essay)
        // Neither of a sharer and an editor covers the other: nothing changes.
        _ <- db.run(grants.grant(Grant(essay, Subject.User(2), TestDb.sharer)))
        _ <- db.run(grants.raise(Grant(essay, Subject.User(2), Role.Editor)))
        apart   <- grants.over(essay)
        refused <- db
          .run(grants.grant(Grant(essay, one, Role("admin"))))
          .attempt
        unknown <- db
          .run(grants.raise(Grant(Resource("planet", 1), one, Role.Owner)))
          .attempt
      yield
        assertEquals(kept.map(_.role), List(TestDb.curator))
        assertEquals(raised.map(_.role), List(Role.Owner))
        assertEquals(
          apart.map(grant => grant.subject -> grant.role).toSet,
          Set(
            one             -> Role.Owner,
            Subject.User(2) -> TestDb.sharer,
          ),
        )
        assert(refused.isLeft, refused)
        assert(unknown.isLeft, unknown)

  test("kinds are refused that clash, name a former level, or have no owner"):
    TestDb
      .open("grants-kinds")
      .use: db =>
        def made(kinds: ResourceKind*) =
          IO(GrantStore(TestDb.tables, db, kinds)).attempt.map(_.isLeft)
        val owner = ResourceKind.standard("x").roles.last
        for
          twice <- made(
            ResourceKind.standard("x"),
            ResourceKind.standard("x"),
          )
          builtIn <- made(ResourceKind.standard("group"))
          former  <- made(ResourceKind(
            "x",
            List(Role("view") -> Set(Action.View), owner),
          ))
          unowned <- made(ResourceKind(
            "x",
            List(Role.Viewer -> Set(Action.View)),
          ))
          repeated <- made(ResourceKind("x", List(owner, owner)))
          fine     <- made(ResourceKind.standard("x"))
        yield
          assert(twice && builtIn && former && unowned && repeated)
          assert(!fine)

  test("regranting replaces one's access, and revoking it spares others"):
    withStore("regrant"): (grants, db) =>
      for
        _      <- grant(grants, db)(document, Subject.User(1), Role.Owner)
        _      <- grant(grants, db)(document, Subject.User(1), Role.Viewer)
        _      <- grant(grants, db)(document, Subject.User(2), Role.Editor)
        access <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(document.kind, _))
        all  <- grants.over(document)
        _    <- db.run(grants.revoke(document, Subject.User(1)))
        gone <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(document.kind, _))
        kept <- db
          .run(grants.actionsHeld(reach(2), document))
          .map(TestDb.roleOf(document.kind, _))
      yield
        assertEquals(access, Some(Role.Viewer))
        assertEquals(
          all.toSet,
          Set(
            Grant(document, Subject.User(1), Role.Viewer),
            Grant(document, Subject.User(2), Role.Editor),
          ),
        )
        assertEquals(gone, None)
        assertEquals(kept, Some(Role.Editor))

  test("revoking over a resource, or what subjects hold, spares the rest"):
    withStore("revoke"): (grants, db) =>
      val thirdDocument = Resource("document", 3)
      for
        _ <- grant(grants, db)(
          document,
          Subject.Group(10),
          Role.Viewer,
        )
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Role.Editor,
        )
        _ <- grant(grants, db)(
          document,
          Subject.Group(11),
          Role.Viewer,
        )
        _ <- grant(grants, db)(document, Subject.User(10), Role.Editor)
        _ <- grant(grants, db)(
          thirdDocument,
          Subject.User(1),
          Role.Owner,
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
        _ <- grant(grants, db)(document, Subject.User(1), Role.Owner)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Role.Viewer,
        )
        _ <- grant(grants, db)(
          Resource("document", 3),
          Subject.User(2),
          Role.Owner,
        )
        _ <- grant(grants, db)(
          Resource("folder", 1),
          Subject.User(3),
          Role.Owner,
        )
        both <- grants.overAll("document", List(1L, 2L, 2L))
        none <- grants.overAll("document", Nil)
      yield
        assertEquals(
          both.toSet,
          Set(
            Grant(document, Subject.User(1), Role.Owner),
            Grant(
              otherDocument,
              Subject.Group(10),
              Role.Viewer,
            ),
          ),
        )
        assertEquals(none, Nil)

  test("a kind's resources are listed by the highest access held over each"):
    withStore("accessible"): (grants, db) =>
      for
        _ <- grant(grants, db)(document, Subject.User(1), Role.Viewer)
        _ <- grant(grants, db)(document, Subject.Group(10), Role.Owner)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.Group(10),
          Role.Editor,
        )
        _ <- grant(grants, db)(
          Resource("folder", 3),
          Subject.User(1),
          Role.Owner,
        )
        held <- db
          .run(grants.actionsOverOf(reach(1, 10), "document"))
          .map(_.view.mapValues(TestDb.role("document", _)).toMap)
        owns <-
          db.run(grants.accessibleAt(reach(1, 10), "document", Action.Delete))
        edits <-
          db.run(grants.accessibleAt(reach(1, 10), "document", Action.Edit))
        views  <- db.run(grants.accessibleAt(reach(1), "document", Action.View))
        others <- db.run(grants.accessibleAt(reach(2), "document", Action.View))
      yield
        assertEquals(
          held,
          Map(1L -> Role.Owner, 2L -> Role.Editor),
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
        val groups = TestDb.groupStore(db)
        val users  = UserStore(TestDb.tables, db)
        val grants = TestDb.grantStore(db)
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
            Role.Viewer,
          )
          _ <- grant(grants, db)(
            otherDocument,
            Subject.Group(team.id),
            Role.Editor,
          )
          down <- grants
            .actions(inner.id, document)
            .map(TestDb.roleOf(document.kind, _))
          up <- grants
            .actions(outer.id, otherDocument)
            .map(TestDb.roleOf(otherDocument.kind, _))
        yield
          assertEquals(down, Some(Role.Viewer))
          assertEquals(up, None)

  test("an invitation, pending or declined, never satisfies a group grant"):
    TestDb
      .open("grants-invited")
      .use: db =>
        val groups = TestDb.groupStore(db)
        val users  = UserStore(TestDb.tables, db)
        val grants = TestDb.grantStore(db)
        for
          owner    <- register(users, "manager")
          employee <- register(users, "employee")
          team     <- groups.create(owner.id, GroupDetails("Retail"))
          _        <- grant(grants, db)(
            document,
            Subject.Group(team.id),
            Role.Viewer,
          )
          _ <- groups.invite(
            owner.id,
            team.id,
            Invitee.User(employee.username),
          )
          pending <- grants
            .actions(employee.id, document)
            .map(TestDb.roleOf(document.kind, _))
          invited  <- groups.invitations(employee.id)
          _        <- groups.decline(employee.id, invited.head.id)
          declined <- grants
            .actions(employee.id, document)
            .map(TestDb.roleOf(document.kind, _))
          _ <- groups.invite(
            owner.id,
            team.id,
            Invitee.User(employee.username),
          )
          again    <- groups.invitations(employee.id)
          _        <- groups.accept(employee.id, again.head.id)
          accepted <- grants
            .actions(employee.id, document)
            .map(TestDb.roleOf(document.kind, _))
        yield
          assertEquals(pending, None)
          assertEquals(declined, None)
          assertEquals(accepted, Some(Role.Viewer))

  test("one owns solely what nobody else owns, and alone what nobody holds"):
    withStore("sole"): (grants, db) =>
      val give_         = grant(grants, db)
      val thirdDocument = Resource("document", 3)
      val notes         = Resource("note", 1)
      val shared        = Resource("folder", 7)
      for
        _ <- give_(document, Subject.User(1), Role.Owner)
        _ <- give_(
          otherDocument,
          Subject.User(1),
          Role.Owner,
        )
        _ <- give_(
          otherDocument,
          Subject.User(2),
          Role.Owner,
        )
        _ <- give_(
          thirdDocument,
          Subject.User(1),
          Role.Owner,
        )
        _ <- give_(
          thirdDocument,
          Subject.Group(2),
          Role.Viewer,
        )
        _ <- give_(
          Resource("folder", 5),
          Subject.User(1),
          Role.Editor,
        )
        _ <- give_(
          Resource("folder", 6),
          Subject.User(3),
          Role.Owner,
        )
        // A group holding Own counts as another owner.
        _     <- give_(shared, Subject.User(1), Role.Owner)
        _     <- give_(shared, Subject.Group(1), Role.Owner)
        _     <- give_(notes, Subject.User(1), Role.Owner)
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
      val write = grants.grant(Grant(third, Subject.User(1), Role.Editor))
      for
        _ <- grant(grants, db)(document, Subject.User(1), Role.Owner)
        _ <- grant(grants, db)(document, Subject.Group(2), Role.Viewer)
        _ <- grant(grants, db)(
          otherDocument,
          Subject.User(3),
          Role.Editor,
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
        assertEquals(composed.map(_.role), List(Role.Editor))
