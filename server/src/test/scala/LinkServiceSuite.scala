package com.alecdorrington.hecate
package server

import Fixtures.{cheap, grant}
import TestDb.tables.profile.api.*
import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, GroupDetails, InviteCode, LinkTarget, NamedSubject,
  Resource, Role, Subject, User,
}
import java.util.Locale
import munit.CatsEffectSuite

class LinkServiceSuite extends CatsEffectSuite:

  import LinkServiceSuite.*

  test("following a group's link joins it, once the preview has named it"):
    served(): world =>
      for
        owner    <- world.signUp("owner")
        reader   <- world.signUp("reader")
        team     <- world.groups.create(owner.id, GroupDetails("Book club"))
        code     <- world.groups.link(owner.id, team.id)
        before   <- world.service.preview(reader, code.toUpperCase(Locale.ROOT))
        followed <- world.service.follow(reader, code)
        after    <- world.service.preview(reader, code)
        members  <- world.groups.managed(owner.id)
      yield
        assertEquals(
          before.map(preview =>
            (preview.name, preview.inviter.id, preview.already),
          ),
          Right(("Book club", owner.id, false)),
        )
        assertEquals(
          followed,
          Right(LinkTarget.Joining(team.id)),
        )
        assertEquals(after.map(_.already), Right(true))
        assertEquals(
          members.flatMap(_.members.map(_.subject.id)),
          List(reader.id),
        )

  test("a link granting a role its kind does not accept leads nowhere"):
    served(): world =>
      for
        owner     <- world.signUp("owner")
        reader    <- world.signUp("reader")
        code      <- world.share(owner, TestDb.admin)
        previewed <- world.service.preview(reader, code)
        followed  <- world.service.follow(reader, code)
        held      <- world.roleOf(reader)
      yield
        assertEquals(
          previewed.map(_ => ()),
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(
          followed.map(_ => ()),
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(held, None)

  test("a replaced or turned-off link, or text that is no code, leads nowhere"):
    served(): world =>
      for
        owner   <- world.signUp("owner")
        reader  <- world.signUp("reader")
        team    <- world.groups.create(owner.id, GroupDetails("Book club"))
        old     <- world.groups.link(owner.id, team.id)
        fresh   <- world.groups.relink(owner.id, team.id)
        stale   <- world.service.follow(reader, old)
        _       <- world.groups.unlink(owner.id, team.id)
        off     <- world.service.follow(reader, fresh)
        members <- world.groups.managed(owner.id)
        wrong   <- world.service.preview(reader, "ab-12")
        short   <- world.service.preview(reader, "abc")
        long    <- world.service.preview(reader, "abcd1" * 1000)
      yield
        assertEquals(stale, Left(AuthRefusal.LinkMissing))
        assertEquals(off, Left(AuthRefusal.LinkMissing))
        assertEquals(
          members.flatMap(_.members),
          List.empty[NamedSubject],
        )
        List(
          "malformed" -> wrong,
          "short"     -> short,
          "long"      -> long,
        ).foreach((text, preview) =>
          assertEquals(
            preview.map(_.name),
            Left(AuthRefusal.LinkMissing),
            text,
          ),
        )

  test(
    "a link stored under a code no longer valid is no link, and is replaced",
  ):
    served(): world =>
      val old = "k3x9q"
      for
        owner  <- world.signUp("owner")
        reader <- world.signUp("reader")
        team   <- world.groups.create(owner.id, GroupDetails("Book club"))
        _      <- world
          .db
          .run(
            TestDb.tables.inviteLinks += InviteLinkRow.of(
              old,
              owner.id,
              LinkTarget.Joining(team.id),
            ),
          )
        _ <- world
          .db
          .run(
            TestDb.tables.inviteLinks += InviteLinkRow.of(
              old + "2",
              owner.id,
              LinkTarget.Sharing(book, Role.Viewer),
            ),
          )
        followed <- world.service.follow(reader, old)
        before   <- world.groups.managed(owner.id)
        shown    <- world.db.run(world.links.over(book))
        fresh    <- world.groups.link(owner.id, team.id)
        stored   <- world
          .db
          .run(
            TestDb
              .tables
              .inviteLinks
              .filter(_.groupId === team.id)
              .map(_.code)
              .result,
          )
      yield
        assertEquals(
          followed,
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(before.map(_.inviteCode), List(None))
        assertEquals(shown, None)
        assertEquals(stored, Seq(fresh))
        assertEquals(InviteCode.parse(fresh), Some(fresh))

  test("following a resource's link grants its access, and never lowers any"):
    served(): world =>
      for
        owner  <- world.signUp("owner")
        reader <- world.signUp("reader")
        editor <- world.signUp("editor")
        _      <- grant(world.grants, world.db)(
          book,
          Subject.User(editor.id),
          Role.Editor,
        )
        code    <- world.share(owner, Role.Viewer)
        preview <- world.service.preview(reader, code)
        _       <- world.service.follow(reader, code)
        _       <- world.service.follow(editor, code)
        readers <- world.roleOf(reader)
        editors <- world.roleOf(editor)
      yield
        assertEquals(
          preview.map(found => (found.name, found.target, found.already)),
          Right(("Dune", LinkTarget.Sharing(book, Role.Viewer), false)),
        )
        assertEquals(readers, Some(Role.Viewer))
        assertEquals(editors, Some(Role.Editor))

  test("a link to a resource gone, or that nobody holds, leads nowhere"):
    served(): world =>
      for
        owner    <- world.signUp("owner")
        reader   <- world.signUp("reader")
        code     <- world.share(owner, Role.Viewer, TestDb.Book(404))
        followed <- world.service.follow(reader, code)
        held     <- world.roleOf(reader, TestDb.Book(404))
        // Withdrawing every grant over a resource turns its link off.
        withdrawn <- world.share(owner, Role.Viewer)
        _         <- world.db.run(world.grants.revokeOver(book))
        off       <- world.service.follow(reader, withdrawn)
      yield
        assertEquals(
          followed,
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(held, None)
        assertEquals(off, Left(AuthRefusal.LinkMissing))

  test(
    "someone who tries too many codes that lead nowhere is refused every one",
  ):
    served(guesses = 2): world =>
      for
        owner   <- world.signUp("owner")
        guesser <- world.signUp("guesser")
        other   <- world.signUp("reader")
        team    <- world.groups.create(owner.id, GroupDetails("Book club"))
        code    <- world.groups.link(owner.id, team.id)
        wrong = otherThan(code)
        _          <- world.service.preview(guesser, wrong)
        _          <- world.service.preview(guesser, wrong)
        blocked    <- world.service.preview(guesser, code)
        unaffected <- world.service.preview(other, code)
      yield
        assertEquals(
          blocked.map(_.name),
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(
          unaffected.map(_.name),
          Right("Book club"),
        )

  test("a stranger follows a link as a guest, signed in to what it leads to"):
    served(): world =>
      for
        owner <- world.signUp("owner")
        team  <- world.groups.create(owner.id, GroupDetails("Book club"))
        code  <- world.groups.link(owner.id, team.id)
        made  <- world
          .service
          .welcome(
            code.toUpperCase(Locale.ROOT),
            "Reader",
          )
        (guest, target, session) = made.toOption.get
        found   <- world.auth.current(Some(session.token))
        members <- world.groups.managed(owner.id)
        shared  <- world.share(owner, Role.Editor)
        sharer  <- world.service.welcome(shared, "Editor")
        held    <- world.roleOf(sharer.toOption.get._1)
      yield
        assertEquals(
          (guest.username, guest.guest, target),
          ("Reader", true, LinkTarget.Joining(team.id)),
        )
        assertEquals(found, Right(Some(guest)))
        assertEquals(
          members.flatMap(_.members.map(_.subject.id)),
          List(guest.id),
        )
        assertEquals(
          sharer.map(_._2),
          Right(LinkTarget.Sharing(book, Role.Editor)),
        )
        assertEquals(held, Some(Role.Editor))

  test("a link that leads nowhere, or to nothing, makes no guest"):
    served(): world =>
      for
        owner <- world.signUp("owner")
        code  <- world.share(owner, Role.Viewer)
        wrong = otherThan(code)
        gone     <- world.share(owner, Role.Viewer, TestDb.Book(404))
        missing  <- world.service.welcome(wrong, "Reader")
        orphaned <- world.service.welcome(gone, "Reader")
        found    <- world.users.findByUsername("Reader")
      yield
        assertEquals(
          missing.map(_._1),
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(
          orphaned.map(_._1),
          Left(AuthRefusal.LinkMissing),
        )
        assertEquals(found, None)

  test("strangers past their own allowance of misses pause guests alone"):
    served(guesses = 1, strangerGuesses = 3): world =>
      for
        owner <- world.signUp("owner")
        other <- world.signUp("reader")
        code  <- world.share(owner, Role.Viewer)
        wrong = otherThan(code)
        _          <- world.service.welcome(wrong, "Guesser")
        _          <- world.service.welcome(wrong, "Guesser")
        within     <- world.service.welcome(code, "Reader")
        _          <- world.service.welcome(wrong, "Guesser")
        paused     <- world.service.welcome(code, "Reader")
        unaffected <- world.service.follow(other, code)
      yield
        // Strangers are held to their own allowance, never to a user's.
        assertEquals(
          within.map(_._2),
          Right(LinkTarget.Sharing(book, Role.Viewer)),
        )
        assertEquals(
          paused.map(_._1),
          Left(AuthRefusal.GuestsPaused),
        )
        assertEquals(
          unaffected,
          Right(LinkTarget.Sharing(book, Role.Viewer)),
        )

  test("nobody follows a link as a guest where guests are not let in"):
    served(guests = false): world =>
      for
        owner   <- world.signUp("owner")
        code    <- world.share(owner, Role.Viewer)
        refused <- world.service.welcome(code, "Reader")
      yield
        assertEquals(
          refused.map(_._1),
          Left(AuthRefusal.NoGuests),
        )
        assert(!world.service.welcoming)

object LinkServiceSuite:

  private val book = TestDb.Book(1)

  /** The name of each of the host's resources that exists. */
  private def named(resource: Resource[?]): Option[String] =
    Option.when(resource == book)("Dune")

  private def otherThan(code: String): String =
    if code == "aaaaa1" then "bbbbb1" else "aaaaa1"

  private final class World
    (
      val db: TestDb,
      val service: LinkService,
      val auth: AuthService,
    ):

    val users = UserStore(TestDb.tables, db)

    val groups = TestDb.groupStore(db)
    val grants = TestDb.grantStore(db)
    val links  = LinkStore(TestDb.tables)

    def signUp(name: String): IO[User] = Fixtures.signUp(auth, name).map(_._1)

    def share
      (
        creator: User,
        role: Role,
        resource: Resource[?] = book,
      )
      : IO[String] = db.run(links.ensure(
      creator.id,
      LinkTarget.Sharing(resource, role),
    ))

    /** The role the user holds over a resource by a grant of their own. */
    def roleOf(user: User, resource: Resource[?] = book): IO[Option[Role]] =
      grants
        .over(resource)
        .map(_.find(_.subject == Subject.User(user.id)).map(_.role))

  /** Runs a check over a fresh database, letting guests in by default. */
  private def served
    (
      guesses: Int = 20,
      strangerGuesses: Int = 100,
      guests: Boolean = true,
    )
    (check: World => IO[Unit])
    : IO[Unit] = TestDb
    .open("links")
    .use: db =>
      val auth = AuthService(
        UserStore(TestDb.tables, db),
        cheap.copy(guests = guests),
      )
      check(World(
        db,
        LinkService(
          LinkStore(TestDb.tables),
          TestDb.groupStore(db),
          db,
          resource => DBIO.successful(named(resource)),
          guesses = guesses,
          guests = Some(auth),
          strangerGuesses = strangerGuesses,
        ),
        auth,
      ))
