package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, reach, register}
import TestDb.tables.profile.api.*
import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, Grant, GroupDetails, Invitee, Resource, ResourceKind, Role, Subject,
}
import munit.CatsEffectSuite

/** An action whose case holds the letter locales lower differently. */
enum Localised extends Action.Named[Localised] derives Action.Names:
  case Invite

/** Actions sent by names of the tests' choosing, some of them unsound. */
enum Misnamed
  (override val name: String)
  extends Action.Named[Misnamed] derives Action.Names:

  case Read    extends Misnamed("read")
  case Write   extends Misnamed("write")
  case Peruse  extends Misnamed("read")
  case Unnamed extends Misnamed("")
  case Shared  extends Misnamed("share(read)")
  case Starred extends Misnamed("re*ad")

class GrantStoreSuite extends CatsEffectSuite:

  private val admin = TestDb.admin

  private val document      = TestDb.Document(1)
  private val otherDocument = TestDb.Document(2)

  private def withStore
    (name: String)
    (check: (GrantStore, TestDb) => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"grants-$name")
    .use(db => check(TestDb.grantStore(db), db))

  test("access is the highest grant reaching one's subjects, and no other"):
    withStore("access"): (grants, db) =>
      val unreadable = TestDb.Document(3)
      for
        _ <- grant(grants, db)(document, Subject.User(1), Role.Viewer)
        _ <- grant(grants, db)(document, Subject.Group(10), Role.Owner)
        // A stored level this version cannot read confers nothing.
        _ <- db.run(
          TestDb.tables.grants += GrantRow(
            0,
            TestDb.Document.name,
            unreadable.id,
            Subject.userKind,
            1,
            admin.name,
          ),
        )
        highest <- db
          .run(grants.actionsHeld(reach(1, 10), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        personal <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        member <- db
          .run(grants.actionsHeld(reach(2, 10), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        outside <- db
          .run(grants.actionsHeld(reach(2, 11), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        namesake <- db
          .run(grants.actionsHeld(reach(10), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        ungranted <- db
          .run(grants.actionsHeld(reach(1, 10), otherDocument))
          .map(TestDb.roleOf(TestDb.Document, _))
        unread <- db
          .run(grants.actionsHeld(reach(1), unreadable))
          .map(TestDb.roleOf(TestDb.Document, _))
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
          List(Grant(unreadable, Subject.User(1), admin)),
        )

  test("a kind's roles mean its actions, and sharing at any depth covers all"):
    withStore("actions"): (grants, db) =>
      val essay = TestDb.Essay(1)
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
        editable <- grants.accessible(1, TestDb.Essay, Action.Edit)
        over     <- grants.actionsOver(1, TestDb.Essay)
      yield
        assertEquals(
          curated,
          TestDb.Essay.actionsOf(TestDb.curator),
        )
        assert(mayShare)
        assert(!deeper)
        assert(owned)
        assertEquals(sharers, Set(1L, 2L))
        assertEquals(deleters, Set(2L))
        assertEquals(editable, Set(1L))
        assertEquals(over, Map(1L -> curated))

  test("a kind's own actions are checked over its resources, and no other's"):
    withStore("own-actions"): (grants, db) =>
      val report = TestDb.Report(1)
      for
        _ <- grant(grants, db)(
          report,
          Subject.User(1),
          TestDb.publisher,
        )
        _         <- grant(grants, db)(report, Subject.User(2), Role.Viewer)
        _         <- grant(grants, db)(report, Subject.Group(3), Role.Owner)
        publishes <- grants.may(1, report, ReportAction.Publish)
        reads     <- grants.may(2, report, ReportAction.Read)
        barred    <- grants.may(2, report, ReportAction.Publish)
        shares    <- grants.may(
          1,
          report,
          Action.Share(ReportAction.Read),
        )
        held        <- grants.actions(1, report)
        publishable <- grants.accessible(1, TestDb.Report, ReportAction.Publish)
        unpublishable <-
          grants.accessible(2, TestDb.Report, ReportAction.Publish)
        publishers <- grants.holders(report, ReportAction.Publish)
        everyone   <- grants.holders(report)
        over       <- grants.actionsOver(2, TestDb.Report)
        listed     <- grants.overAll(TestDb.Report, List(1L))
      yield
        assert(publishes && reads)
        assert(!barred && !shares)
        assertEquals(
          held,
          Set[Action[ReportAction]](
            ReportAction.Read,
            ReportAction.Publish,
          ),
        )
        assertEquals(publishable, Set(1L))
        assertEquals(unpublishable, Set.empty[Long])
        assertEquals(publishers, Set(1L))
        assertEquals(everyone, Set(1L, 2L))
        assertEquals(
          over,
          Map(1L -> Set[Action[ReportAction]](ReportAction.Read)),
        )
        assertEquals(listed.size, 3)
        // An action is asked of a resource only if its kind names it.
        assertEquals(
          compileErrors("grants.may(1, report, ReportAction.Read)"),
          "",
        )
        assert(compileErrors("grants.may(1, report, Action.Edit)").nonEmpty)
        assert(
          compileErrors("grants.may(1, document, ReportAction.Read)").nonEmpty,
        )
        assert(
          compileErrors("grants.accessible(1, TestDb.Report, Action.View)")
            .nonEmpty,
        )

  test("a kind confers nothing unless it is the one registered by its name"):
    withStore("registered"): (grants, db) =>
      // Reports as some other code might declare them, never registered.
      val impostor = ResourceKind.of(TestDb.Report.name)(
        Role.Owner.owning(ReportAction.Read),
      )
      for
        _ <- grant(grants, db)(
          TestDb.Report(1),
          Subject.User(1),
          Role.Owner,
        )
        real     <- grants.accessible(1, TestDb.Report, ReportAction.Read)
        other    <- grants.accessible(1, impostor, ReportAction.Read)
        over     <- grants.actionsOver(1, impostor)
        unknown  <- grants.accessible(1, TestDb.Planet, Action.View)
        unlisted <- grants.overAll(TestDb.Planet, List(1L))
      yield
        assertEquals(real, Set(1L))
        assertEquals(other, Set.empty[Long])
        assertEquals(over, Map.empty)
        assertEquals(unknown, Set.empty[Long])
        assertEquals(unlisted, List.empty)
        assert(grants.accepts(TestDb.Report, TestDb.publisher))
        assert(!grants.accepts(TestDb.Report, TestDb.curator))
        assert(!grants.accepts(impostor, Role.Owner))
        assert(!grants.accepts(TestDb.Planet, Role.Owner))
        assertEquals(
          grants.kind(TestDb.Report.name),
          Some(TestDb.Report),
        )
        assertEquals(grants.kind(TestDb.Planet.name), None)

  test("a role is raised only to more, and a role not accepted is refused"):
    withStore("raise"): (grants, db) =>
      val essay = TestDb.Essay(1)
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
        refused <- db.run(grants.grant(Grant(essay, one, admin))).attempt
        unknown <- db
          .run(grants.raise(Grant(TestDb.Planet(1), one, Role.Owner)))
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
        def made(kinds: ResourceKind[?]*) =
          IO(GrantStore(TestDb.tables, db, kinds)).attempt.map(_.isLeft)
        val owner = Role.Owner.owning(Action.View, Action.Edit, Action.Delete)
        for
          twice <- made(
            ResourceKind.standard("x"),
            ResourceKind.standard("x"),
          )
          builtIn <- made(ResourceKind.standard(Resource.groupKind))
          account <- made(ResourceKind.standard(Resource.userKind))
          former  <-
            made(ResourceKind.of("x")(Role("view").means(Action.View), owner))
          unowned  <- made(ResourceKind.of("x")(Role.Viewer.means(Action.View)))
          repeated <- made(ResourceKind.of("x")(owner, owner))
          unnamed  <- made(ResourceKind.standard(""))
          // A kind's name is a path segment where its sharing is served, and
          // never where groups' or accounts' is.
          pathed   <- made(ResourceKind.standard("x/y"))
          spaced   <- made(ResourceKind.standard("x y"))
          groups   <- made(ResourceKind.standard("groups"))
          accounts <- made(ResourceKind.standard("accounts"))
          hyphened <- made(ResourceKind.standard("x-y_2"))
          fine     <- made(ResourceKind.standard("x"))
        yield
          assert(twice && builtIn && account && former && unowned && repeated)
          assert(unnamed)
          assert(pathed && spaced && groups && accounts)
          assert(!hyphened)
          assert(!fine)

  test("an action's name is its case's alike in every locale"):
    // Lower case by the default locale would name `Invite` with a dotless i
    // here, and a browser, which has no such locale, otherwise.
    val before = java.util.Locale.getDefault
    try
      java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
      assertEquals(Localised.Invite.name, "invite")
      assertEquals(
        Action.Share(Localised.Invite).code,
        "share(invite)",
      )
    finally java.util.Locale.setDefault(before)

  test("kinds are refused whose actions' names clash or read as sharing"):
    TestDb
      .open("grants-actions")
      .use: db =>
        def made(actions: Misnamed*) = IO(GrantStore(
          TestDb.tables,
          db,
          Seq(ResourceKind.of("x")(Role.Owner.owning(actions*))),
        )).attempt.map(_.left.toOption.map(_.getMessage))
        for
          fine    <- made(Misnamed.Read, Misnamed.Write)
          alike   <- made(Misnamed.Read, Misnamed.Peruse)
          unnamed <- made(Misnamed.Read, Misnamed.Unnamed)
          shared  <- made(Misnamed.Shared)
          starred <- made(Misnamed.Write, Misnamed.Starred)
        yield
          assertEquals(fine, None)
          assert(
            alike.exists(_.contains("two actions alike")),
            alike,
          )
          List(unnamed, shared, starred).foreach(refused =>
            assert(
              refused.exists(_.contains("name an action")),
              refused,
            ),
          )

  test("regranting replaces one's access, and revoking it spares others"):
    withStore("regrant"): (grants, db) =>
      for
        _      <- grant(grants, db)(document, Subject.User(1), Role.Owner)
        _      <- grant(grants, db)(document, Subject.User(1), Role.Viewer)
        _      <- grant(grants, db)(document, Subject.User(2), Role.Editor)
        access <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        all  <- grants.over(document)
        _    <- db.run(grants.revoke(document, Subject.User(1)))
        gone <- db
          .run(grants.actionsHeld(reach(1), document))
          .map(TestDb.roleOf(TestDb.Document, _))
        kept <- db
          .run(grants.actionsHeld(reach(2), document))
          .map(TestDb.roleOf(TestDb.Document, _))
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
      val thirdDocument = TestDb.Document(3)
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
          TestDb.Document(3),
          Subject.User(2),
          Role.Owner,
        )
        _ <- grant(grants, db)(
          TestDb.Folder(1),
          Subject.User(3),
          Role.Owner,
        )
        both <- grants.overAll(TestDb.Document, List(1L, 2L, 2L))
        none <- grants.overAll(TestDb.Document, Nil)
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
          TestDb.Folder(3),
          Subject.User(1),
          Role.Owner,
        )
        held <- db
          .run(grants.actionsOverOf(reach(1, 10), TestDb.Document))
          .map(_.view.mapValues(TestDb.role(TestDb.Document, _)).toMap)
        owns <- db.run(grants.accessibleAt(
          reach(1, 10),
          TestDb.Document,
          Action.Delete,
        ))
        edits <- db.run(grants.accessibleAt(
          reach(1, 10),
          TestDb.Document,
          Action.Edit,
        ))
        views <-
          db.run(grants.accessibleAt(reach(1), TestDb.Document, Action.View))
        others <-
          db.run(grants.accessibleAt(reach(2), TestDb.Document, Action.View))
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
            .map(TestDb.roleOf(TestDb.Document, _))
          up <- grants
            .actions(outer.id, otherDocument)
            .map(TestDb.roleOf(TestDb.Document, _))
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
            .map(TestDb.roleOf(TestDb.Document, _))
          invited  <- groups.invitations(employee.id)
          _        <- groups.decline(employee.id, invited.head.id)
          declined <- grants
            .actions(employee.id, document)
            .map(TestDb.roleOf(TestDb.Document, _))
          _ <- groups.invite(
            owner.id,
            team.id,
            Invitee.User(employee.username),
          )
          again    <- groups.invitations(employee.id)
          _        <- groups.accept(employee.id, again.head.id)
          accepted <- grants
            .actions(employee.id, document)
            .map(TestDb.roleOf(TestDb.Document, _))
        yield
          assertEquals(pending, None)
          assertEquals(declined, None)
          assertEquals(accepted, Some(Role.Viewer))

  test("one owns solely what nobody else owns, and alone what nobody holds"):
    withStore("sole"): (grants, db) =>
      val give_         = grant(grants, db)
      val thirdDocument = TestDb.Document(3)
      val notes         = TestDb.Note(1)
      val shared        = TestDb.Folder(7)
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
          TestDb.Folder(5),
          Subject.User(1),
          Role.Editor,
        )
        _ <- give_(
          TestDb.Folder(6),
          Subject.User(3),
          Role.Owner,
        )
        // A group holding Own counts as another owner.
        _     <- give_(shared, Subject.User(1), Role.Owner)
        _     <- give_(shared, Subject.Group(1), Role.Owner)
        _     <- give_(notes, Subject.User(1), Role.Owner)
        sole  <- db.run(grants.ownedSolelyBy(Seq(Subject.User(1))))
        alone <- db.run(grants.ownedAlone(1, TestDb.Document).result)
        none  <- db.run(grants.ownedAlone(2, TestDb.Document).result)
      yield
        assertEquals(
          sole.toSet,
          Set[Resource[?]](document, thirdDocument, notes),
        )
        assertEquals(alone, Seq(document.id))
        assertEquals(none, Seq.empty)

  test("a transaction reads the grants over a resource, its own included"):
    withStore("granted"): (grants, db) =>
      val third = TestDb.Document(3)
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
