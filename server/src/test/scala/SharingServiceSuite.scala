package com.alecdorrington.hecate
package server

import Fixtures.{cheap, enrol, grant}
import cats.effect.{IO, Ref}
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, Grant, Group, GroupDetails, InviteCode, Resource, Role,
  Subject, User,
}
import munit.CatsEffectSuite
import slick.dbio.DBIO

/**
  * Tests of what [[SharingService]] answers: who may see and change who holds a
  * resource, whom it may be shared with, and its invite link, with a resource
  * never left without an owner.
  */
class SharingServiceSuite extends CatsEffectSuite:

  import SharingServiceSuite.*

  test("an owner shares with someone they may address, and withdraws it"):
    served(): world =>
      for
        owner   <- world.owner
        reader  <- world.signUp("reader")
        club    <- world.groups.create(owner.id, GroupDetails("Book club"))
        _       <- enrol(world.groups, owner, club.id, reader)
        _       <- world.service.grant(owner, book, reader.person, Role.Viewer)
        _       <- world.service.grant(owner, book, reader.person, Role.Editor)
        raised  <- world.reported
        shared  <- world.service.list(owner, book)
        _       <- world.service.grant(owner, book, reader.person, Role.Viewer)
        lowered <- world.reported
        _       <- world.service.revoke(owner, book, reader.person)
        after   <- world.service.list(owner, book)
        told    <- world.reported
      yield
        assertEquals(
          shared.map(_.map(grant => grant.subject -> grant.role).toSet),
          Right(Set(
            owner.person  -> Role.Owner,
            reader.person -> Role.Editor,
          )),
        )
        assertEquals(
          after.map(_.map(_.subject)),
          Right(List(owner.person)),
        )
        // Those reached before are told only of a change taking access.
        assertEquals(
          raised,
          List(
            Affected.Grants(book),
            Affected.Grants(book),
          ),
        )
        assertEquals(
          lowered,
          List(Affected.Grants(book, Set(owner.id, reader.id))),
        )
        assertEquals(
          told,
          List(Affected.Grants(book, Set(owner.id, reader.id))),
        )

  test("only an owner sees who holds a resource, and others find it missing"):
    served(): world =>
      for
        owner    <- world.owner
        reader   <- world.signUp("reader")
        stranger <- world.signUp("stranger")
        _ <- grant(world.grants, world.db)(book, reader.person, Role.Editor)
        edited <- world.service.list(reader, book)
        unseen <- world.service.list(stranger, book)
        taken  <- world.service.grant(reader, book, reader.person, Role.Owner)
        held   <- world.service.list(owner, book)
      yield
        assertEquals(
          edited,
          Left(AuthRefusal.MayNotShare(TestDb.Book.name)),
        )
        assertEquals(
          unseen,
          Left(AuthRefusal.ResourceMissing(TestDb.Book.name)),
        )
        assertEquals(
          taken,
          Left(AuthRefusal.MayNotShare(TestDb.Book.name)),
        )
        assertEquals(held.map(_.size), Right(2))

  test("a host's own access decides who may see a resource, kind by kind"):
    served(access =
      Seq(
        SharingService.Access(
          TestDb.Book,
          (_, id) => IO.pure(if id == book.id then Set(Action.View) else Set()),
        ),
        SharingService.Access(
          TestDb.Report,
          (_, _) =>
            IO.pure(Set(
              ReportAction.Read,
              ReportAction.Publish,
            )),
        ),
      ),
    ): world =>
      for
        owner    <- world.owner
        stranger <- world.signUp("stranger")
        _      <- grant(world.grants, world.db)(essay, owner.person, Role.Owner)
        seen   <- world.service.list(stranger, book)
        other  <- world.service.list(stranger, lost)
        read   <- world.service.list(stranger, report)
        stored <- world.service.list(stranger, essay)
        // The host's resolution stands in place of the stored grants.
        owned <- world.service.list(owner, book)
        kept  <- world.service.list(owner, essay)
      yield
        assertEquals(
          seen,
          Left(AuthRefusal.MayNotShare(TestDb.Book.name)),
        )
        assertEquals(
          other,
          Left(AuthRefusal.ResourceMissing(TestDb.Book.name)),
        )
        assertEquals(
          read,
          Left(AuthRefusal.MayNotShare(TestDb.Report.name)),
        )
        // A kind the host resolves nothing for goes by the stored grants.
        assertEquals(
          stored,
          Left(AuthRefusal.ResourceMissing(TestDb.Essay.name)),
        )
        assertEquals(
          owned,
          Left(AuthRefusal.MayNotShare(TestDb.Book.name)),
        )
        assertEquals(kept.map(_.size), Right(1))

  test("access is resolved once per kind, and only for kinds registered"):
    def made(access: SharingService.Access[?]*): IO[Boolean] = TestDb
      .open("sharing-access")
      .use(db =>
        IO(SharingService(
          LinkStore(TestDb.tables),
          TestDb.groupStore(db),
          db,
          named,
          access = access,
        )).attempt.map(_.isLeft),
      )
    val books   = SharingService.Access(TestDb.Book, (_, _) => IO.pure(Set()))
    val planets = SharingService.Access(TestDb.Planet, (_, _) => IO.pure(Set()))
    val reports = SharingService.Access(TestDb.Report, (_, _) => IO.pure(Set()))
    for
      fine         <- made(books, reports)
      twice        <- made(books, reports, books)
      unregistered <- made(books, planets)
    yield
      assert(!fine)
      assert(twice)
      assert(unregistered)

  test("a kind whose every role shares has no link to give"):
    served(): world =>
      for
        owner <- world.signUp("owner")
        _     <- grant(world.grants, world.db)(vault, owner.person, Role.Owner)
        renewed <- world.service.relink(owner, vault)
        set     <- world.service.setLink(owner, vault, Role.Owner)
        viewer  <- world.service.setLink(owner, vault, Role.Viewer)
        link    <- world.service.link(owner, vault)
      yield
        assertEquals(
          renewed,
          Left(AuthRefusal.SharingByLink),
        )
        assertEquals(set, Left(AuthRefusal.SharingByLink))
        // A role the kind does not accept is none its owner may grant.
        assertEquals(
          viewer,
          Left(AuthRefusal.MayNotShare(TestDb.Vault.name)),
        )
        assertEquals(link, Right(None))

  test("a resource is never left without an owner"):
    served(): world =>
      for
        owner   <- world.owner
        partner <- world.signUp("partner")
        club    <- world.groups.create(owner.id, GroupDetails("Book club"))
        _       <- enrol(world.groups, owner, club.id, partner)
        leaving <- world.service.revoke(owner, book, owner.person)
        lowered <- world.service.grant(owner, book, owner.person, Role.Editor)
        _       <- world.service.grant(owner, book, partner.person, Role.Owner)
        handed  <- world.service.revoke(owner, book, owner.person)
        held    <- world.service.list(partner, book)
      yield
        assertEquals(
          leaving,
          Left(AuthRefusal.LastOwner(TestDb.Book.name)),
        )
        assertEquals(
          lowered,
          Left(AuthRefusal.LastOwner(TestDb.Book.name)),
        )
        assertEquals(handed, Right(()))
        assertEquals(
          held.map(_.map(_.subject)),
          Right(List(partner.person)),
        )

  test("nothing is shared with someone the owner may not address"):
    served(): world =>
      for
        owner    <- world.owner
        stranger <- world.signUp("stranger")
        refused  <- world
          .service
          .grant(
            owner,
            book,
            stranger.person,
            Role.Viewer,
          )
        foreign <- world
          .service
          .grant(
            owner,
            book,
            Subject.Group(404),
            Role.Viewer,
          )
        held <- world.service.list(owner, book)
      yield
        assertEquals(
          refused,
          Left(AuthRefusal.SubjectMissing),
        )
        assertEquals(
          foreign,
          Left(AuthRefusal.SubjectMissing),
        )
        assertEquals(held.map(_.size), Right(1))

  test("a link grants the access asked for, keeps its code, and never owns"):
    served(): world =>
      for
        owner <- world.owner
        _     <- grant(world.grants, world.db)(lost, owner.person, Role.Owner)
        made  <- world.service.setLink(owner, lost, Role.Viewer)
        shownLost <- world.service.link(owner, lost)
        first     <- world.service.setLink(owner, book, Role.Viewer)
        edited    <- world.service.setLink(owner, book, Role.Editor)
        owning    <- world.service.setLink(owner, book, Role.Owner)
        renewed   <- world.service.relink(owner, book)
        shown     <- world.service.link(owner, book)
        _         <- world.service.unlink(owner, book)
        gone      <- world.service.link(owner, book)
      yield
        assertEquals(first.map(_.role), Right(Role.Viewer))
        assertEquals(
          first.toOption.flatMap(link => InviteCode.parse(link.code)),
          first.toOption.map(_.code),
        )
        assertEquals(edited.map(_.code), first.map(_.code))
        assertEquals(
          owning,
          Left(AuthRefusal.SharingByLink),
        )
        assertEquals(
          renewed.map(_.role),
          Right(Role.Editor),
        )
        assertNotEquals(renewed.map(_.code), first.map(_.code))
        assertEquals(shown, renewed.map(Some(_)))
        assertEquals(gone, Right(None))
        // Nothing links to a resource that no longer exists.
        assertEquals(
          made,
          Left(AuthRefusal.ResourceMissing(TestDb.Book.name)),
        )
        assertEquals(shownLost, Right(None))

  test("what a deleted group alone owned passes to whoever deleted it"):
    served(): world =>
      for
        owner  <- world.owner
        reader <- world.signUp("reader")
        club   <- world.groups.create(owner.id, GroupDetails("Book club"))
        _      <- enrol(world.groups, owner, club.id, reader)
        _      <- world.service.grant(owner, book, club.subject, Role.Owner)
        _      <- world.service.revoke(owner, book, owner.person)
        _      <- world.reported
        gone   <- world.groupService.delete(owner, club.id)
        held   <- world.service.list(owner, book)
        told   <- world.reported
      yield
        assertEquals(gone, Right(()))
        assertEquals(
          held.map(_.map(grant => grant.subject -> grant.role)),
          Right(List(owner.person -> Role.Owner)),
        )
        assert(
          told.contains(Affected.Grants(book, Set(reader.id))),
          clue(told),
        )

  test("what groups owned between them passes to their owner"):
    served(): world =>
      for
        owner <- world.owner
        club  <- world.groups.create(owner.id, GroupDetails("Book club"))
        panel <- world
          .groups
          .create(
            owner.id,
            GroupDetails("Panel", List(club.id)),
          )
        _    <- world.service.grant(owner, book, club.subject, Role.Owner)
        _    <- world.service.grant(owner, book, panel.subject, Role.Owner)
        _    <- world.service.revoke(owner, book, owner.person)
        _    <- world.groups.delete(owner.id, panel.id)
        kept <- world.service.list(owner, book)
        _    <- world.groups.delete(owner.id, club.id)
        held <- world.service.list(owner, book)
      yield
        assertEquals(
          kept,
          Left(AuthRefusal.ResourceMissing(TestDb.Book.name)),
        )
        assertEquals(
          held.map(_.map(grant => grant.subject -> grant.role)),
          Right(List(owner.person -> Role.Owner)),
        )

  test("a deleted group's resources pass to nobody while another owns them"):
    served(): world =>
      for
        owner   <- world.owner
        partner <- world.signUp("partner")
        club    <- world.groups.create(owner.id, GroupDetails("Book club"))
        _       <- enrol(world.groups, owner, club.id, partner)
        _       <- world.service.grant(owner, book, club.subject, Role.Owner)
        _       <- world.service.grant(owner, book, partner.person, Role.Owner)
        _       <- world.service.revoke(owner, book, owner.person)
        // A resource that no longer exists passes to nobody either.
        _      <- grant(world.grants, world.db)(lost, club.subject, Role.Owner)
        handed <- world.groups.delete(owner.id, club.id)
        held   <- world.service.list(partner, book)
        gone   <- world.grants.over(lost)
      yield
        assertEquals(handed, List.empty)
        assertEquals(
          held.map(_.map(_.subject)),
          Right(List(partner.person)),
        )
        assertEquals(gone, List.empty)

  test(
    "a role is granted, replaced or withdrawn only by who shares its actions",
  ):
    served(): world =>
      import world.service
      for
        owner  <- world.signUp("owner")
        _      <- grant(world.grants, world.db)(essay, owner.person, Role.Owner)
        sharer <- world.signUp("sharer")
        curator <- world.signUp("curator")
        reader  <- world.signUp("reader")
        club    <- world.groups.create(owner.id, GroupDetails("Essayists"))
        _       <- enrol(world.groups, owner, club.id, sharer)
        _       <- enrol(world.groups, owner, club.id, curator)
        _       <- enrol(world.groups, owner, club.id, reader)
        // Those who change the club may address its members.
        _ <- grant(world.grants, world.db)(
          Resource.group(club.id),
          sharer.person,
          Role.Editor,
        )
        _ <- grant(world.grants, world.db)(
          Resource.group(club.id),
          curator.person,
          Role.Editor,
        )
        // Granted by the owner, the sharer and curator may share in part.
        _ <- service.grant(
          owner,
          essay,
          sharer.person,
          TestDb.sharer,
        )
        _ <- service.grant(
          owner,
          essay,
          curator.person,
          TestDb.curator,
        )
        // The sharer passes on seeing, and nothing more, nor their own role.
        seen <- service.grant(
          sharer,
          essay,
          reader.person,
          Role.Viewer,
        )
        edits <- service.grant(
          sharer,
          essay,
          reader.person,
          Role.Editor,
        )
        passedOn <- service.grant(
          sharer,
          essay,
          reader.person,
          TestDb.sharer,
        )
        // The curator raises the reader to an editor, which the sharer could
        // not have granted, so may neither withdraw nor lower it.
        raised <- service.grant(
          curator,
          essay,
          reader.person,
          Role.Editor,
        )
        withdrawn <- service.revoke(sharer, essay, reader.person)
        lowered   <- service.grant(
          sharer,
          essay,
          reader.person,
          Role.Viewer,
        )
        // Nor may the curator touch the owner's grant, nor grant ownership.
        unowned <- service.revoke(curator, essay, owner.person)
        owning  <- service.grant(
          curator,
          essay,
          reader.person,
          Role.Owner,
        )
        // A role the kind does not accept cannot be granted at all.
        unknown <- service.grant(
          owner,
          essay,
          reader.person,
          TestDb.admin,
        )
        // Whoever takes no action they may share sees no grants.
        unseen <- service.list(reader, essay)
        held   <- service.list(sharer, essay)
        // Anyone gives up their own grant, though they could not have made it.
        _    <- service.revoke(curator, essay, curator.person)
        left <- service.list(owner, essay)
      yield
        assertEquals(seen, Right(()))
        assertEquals(
          edits,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          passedOn,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(raised, Right(()))
        assertEquals(
          withdrawn,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          lowered,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          unowned,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          owning,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          unknown,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          unseen,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          held.map(_.map(grant => grant.subject -> grant.role).toSet),
          Right(Set(
            owner.person   -> Role.Owner,
            sharer.person  -> TestDb.sharer,
            curator.person -> TestDb.curator,
            reader.person  -> Role.Editor,
          )),
        )
        assert(
          left.exists(!_.exists(_.subject == curator.person)),
          left,
        )

  test("a link grants a role its maker could grant, which lets nobody share"):
    served(): world =>
      import world.service
      for
        owner  <- world.signUp("owner")
        _      <- grant(world.grants, world.db)(essay, owner.person, Role.Owner)
        sharer <- world.signUp("sharer")
        _ <- grant(world.grants, world.db)(essay, sharer.person, TestDb.sharer)
        // With no link yet, a new code grants the least role sharing nothing.
        first   <- service.relink(sharer, essay)
        sharing <- service.setLink(owner, essay, TestDb.sharer)
        editing <- service.setLink(sharer, essay, Role.Editor)
        viewing <- service.setLink(sharer, essay, Role.Viewer)
        raised  <- service.setLink(owner, essay, Role.Editor)
        // The sharer could not have made the editor's link, so leaves it be.
        renewed  <- service.relink(sharer, essay)
        ended    <- service.unlink(sharer, essay)
        lowered  <- service.setLink(sharer, essay, Role.Viewer)
        unlinked <- service.unlink(owner, essay)
      yield
        assertEquals(first.map(_.role), Right(Role.Viewer))
        assertEquals(
          sharing,
          Left(AuthRefusal.SharingByLink),
        )
        assertEquals(
          editing,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          viewing.map(_.role),
          Right(Role.Viewer),
        )
        assertEquals(raised.map(_.role), Right(Role.Editor))
        assertEquals(
          renewed,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          ended,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(
          lowered,
          Left(AuthRefusal.MayNotShare(TestDb.Essay.name)),
        )
        assertEquals(unlinked, Right(()))

  test("a resource of a kind the grants do not register is missing"):
    served(): world =>
      val unknown = TestDb.Planet(1)
      for
        owner <- world.signUp("owner")
        made <- IO(world.grants.grant(Grant(unknown, owner.person, Role.Owner)))
        stored <- world.db.run(made).attempt
        seen   <- world.service.list(owner, unknown)
      yield
        assert(stored.isLeft, stored)
        assertEquals(
          seen,
          Left(AuthRefusal.ResourceMissing(TestDb.Planet.name)),
        )

object SharingServiceSuite:

  /** The resource the tests share, a book. */
  private val book = TestDb.Book(1)

  /** A book that has been deleted, though a grant over it remains. */
  private val lost = TestDb.Book(2)

  /** An essay, whose roles share without owning (see [[TestDb.Essay]]). */
  private val essay = TestDb.Essay(1)

  /** A report, whose actions are its kind's own (see [[TestDb.Report]]). */
  private val report = TestDb.Report(1)

  /** A vault, whose only role owns it (see [[TestDb.Vault]]). */
  private val vault = TestDb.Vault(1)

  /** The names of the host's resources that still exist. */
  private val names = Map[Resource[?], String](
    (book, "Dune"),
    (essay, "On roles"),
    (report, "Earnings"),
    (vault, "Gringotts"),
  )

  /** The host's lookup of a resource's name, which would lock its row. */
  private val named: Resource[?] => DBIO[Option[String]] =
    resource => DBIO.successful(names.get(resource))

  extension (user: User)

    /** The user as a subject. */
    private def person: Subject = Subject.User(user.id)

  extension (group: Group)

    /** The group as a subject. */
    private def subject: Subject = Subject.Group(group.id)

  /**
    * The service under test and the stores beneath it, over one fresh database,
    * with whatever it reported as affected.
    */
  private final class World
    (
      val db: TestDb,
      val groups: GroupStore,
      val service: SharingService,
      auth: AuthService,
      told: Ref[IO, List[Affected]],
    ):

    val grants = TestDb.grantStore(db)

    /** The group service, telling whom its changes concern as the service does. */
    val groupService = GroupService(
      groups,
      affected = change => told.update(change :: _),
    )

    /** Registers a user through the auth service. */
    def signUp(name: String): IO[User] = Fixtures.signUp(auth, name).map(_._1)

    /** Registers the owner of [[book]]. */
    def owner: IO[User] = signUp("owner").flatTap(owner =>
      grant(grants, db)(book, owner.person, Role.Owner),
    )

    /** Everything reported as affected since last asked, oldest first. */
    def reported: IO[List[Affected]] = told.getAndSet(List.empty).map(_.reverse)

  /** Runs a check against the service over a fresh database. */
  private def served
    (access: Seq[SharingService.Access[?]] = Seq.empty)
    (check: World => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"sharing-${ java.util.UUID.randomUUID }")
    .use: db =>
      Ref
        .of[IO, List[Affected]](List.empty)
        .flatMap: told =>
          val groups = GroupStore(
            TestDb.tables,
            db,
            TestDb.grantStore(db),
            resources = named,
          )
          val grants = TestDb.grantStore(db)
          check(World(
            db,
            groups,
            SharingService(
              LinkStore(TestDb.tables),
              groups,
              db,
              named,
              access = access,
              affected = change => told.update(change :: _),
            ),
            AuthService(UserStore(TestDb.tables, db), cheap),
            told,
          ))
