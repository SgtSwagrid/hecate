package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, register}
import TestDb.tables.profile.api.*
import cats.effect.IO
import cats.syntax.all.*
import com.alecdorrington.hecate.model.{
  Action, GroupDetails, Invitee, Resource, Role, Subject,
}
import munit.CatsEffectSuite

class AccountStoreSuite extends CatsEffectSuite:

  import AccountStoreSuite.*

  test("deleting an account removes the user and everything that is theirs"):
    var cascaded                                          = List.empty[Subject]
    val cascade: GrantStore => Seq[Subject] => DBIO[Unit] =
      _ => subjects => DBIO.unit.map(_ => cascaded = cascaded ++ subjects)
    withAccounts("delete", cascade): (users, groups, grants, accounts, db) =>
      for
        alice <- register(users, "alice")
        bob   <- register(users, "bob")
        _     <- users.openSession("alice-token", alice.id, soon)
        _     <- users.openSession("bob-token", bob.id, soon)
        _     <- users.replaceRecoveryCodes(alice.id, List("one", "two"))
        hers  <- groups.create(alice.id, GroupDetails("Alice's team"))
        his   <- groups.create(bob.id, GroupDetails("Bob's team"))
        _     <- enrol(groups, bob, his.id, alice)
        _     <- groups.invite(alice.id, hers.id, Invitee.User("bob"))
        // A co-owner may delete their account, as the other owner remains.
        _ <- grant(grants, db)(
          document,
          Subject.User(alice.id),
          Role.Owner,
        )
        _ <- grant(grants, db)(
          document,
          Subject.Group(hers.id),
          Role.Viewer,
        )
        _ <- grant(grants, db)(
          document,
          Subject.User(bob.id),
          Role.Owner,
        )
        // Something nobody owns, which the account may only edit.
        _ <- grant(grants, db)(
          unowned,
          Subject.User(alice.id),
          Role.Editor,
        )
        _ <- grant(grants, db)(
          unowned,
          Subject.User(bob.id),
          Role.Viewer,
        )
        _        <- accounts.delete(alice.id)
        gone     <- users.find(alice.id)
        session  <- users.sessionUser("alice-token")
        still    <- users.sessionUser("bob-token")
        codes    <- users.recoveryCodesLeft(alice.id)
        bobsView <- groups.managed(bob.id)
        invited  <- groups.invitations(bob.id)
        left     <- grants.over(document)
        viewed   <- grants.over(unowned)
      yield
        assertEquals(gone, None)
        assertEquals(session, None)
        assertEquals(still, Some(bob))
        assertEquals(codes, 0)
        assertEquals(bobsView.map(_.group), List(his))
        assertEquals(
          bobsView.flatMap(_.members),
          List.empty,
        )
        assertEquals(invited, List.empty)
        assertEquals(
          left.map(_.subject),
          List(Subject.User(bob.id)),
        )
        assertEquals(
          viewed.map(_.subject),
          List(Subject.User(bob.id)),
        )
        assertEquals(
          cascaded.toSet,
          Set(
            Subject.Group(hers.id),
            Subject.User(alice.id),
          ),
        )

  test("the only owner of something cannot delete their account"):
    withAccounts("sole-owner"): (users, groups, grants, accounts, db) =>
      for
        alice <- register(users, "alice")
        hers  <- groups.create(alice.id, GroupDetails("Alice's team"))
        _     <- users.openSession("alice-token", alice.id, soon)
        _     <- grant(grants, db)(
          document,
          Subject.User(alice.id),
          Role.Owner,
        )
        refused <- accounts.delete(alice.id).attempt
        still   <- users.find(alice.id)
        session <- users.sessionUser("alice-token")
        view    <- groups.managed(alice.id)
        left    <- grants.over(document)
      yield
        assertEquals(
          refused.left.toOption.map(_.getMessage),
          Some(
            "You're the only owner of 1 thing. Give them to someone else, " +
              "or delete them, before deleting your account.",
          ),
        )
        assertEquals(still.map(_.toUser), Some(alice))
        assertEquals(session, Some(alice))
        assertEquals(view.map(_.group), List(hers))
        assertEquals(
          left.map(_.subject),
          List(Subject.User(alice.id)),
        )

  test(
    "what the host's cascade deletes with an account is no reason to refuse",
  ):
    // The host deletes the draft with its owner; the report outlives her.
    val draft                                             = TestDb.Document(1)
    val report                                            = TestDb.Document(2)
    val cascade: GrantStore => Seq[Subject] => DBIO[Unit] =
      grants => _ => grants.revokeOver(draft)
    withAccounts("cascaded", cascade): (users, _, grants, accounts, db) =>
      for
        alice <- register(users, "alice")
        _     <- List(draft, report).traverse(
          grant(grants, db)(_, Subject.User(alice.id), Role.Owner),
        )
        refused <- accounts.delete(alice.id).attempt
        kept    <- grants.over(draft)
        _       <- db.run(grants.revokeOver(report))
        _       <- accounts.delete(alice.id)
        gone    <- users.find(alice.id)
      yield
        assert(refused.isLeft, refused)
        // A refusal rolls back what the cascade did, too.
        assertEquals(
          kept.map(_.subject),
          List(Subject.User(alice.id)),
        )
        assertEquals(gone, None)

object AccountStoreSuite:

  private val soon = System.currentTimeMillis + 60000

  private val document = TestDb.Document(1)

  private val unowned = TestDb.Document(3)

  private def withAccounts
    (
      name: String,
      cascade: GrantStore => Seq[Subject] => DBIO[Unit] = _ => _ => DBIO.unit,
    )
    (
      check: (
        UserStore,
        GroupStore,
        GrantStore,
        AccountStore,
        TestDb,
      ) => IO[Unit],
    )
    : IO[Unit] = TestDb
    .open(s"accounts-$name")
    .use: db =>
      val users  = UserStore(TestDb.tables, db)
      val grants = TestDb.grantStore(db)
      val groups = GroupStore(
        TestDb.tables,
        db,
        TestDb.grantStore(db),
        cascade(grants),
      )
      check(
        users,
        groups,
        grants,
        AccountStore(
          TestDb.tables,
          db,
          users,
          groups,
          cascade(grants),
        ),
        db,
      )
