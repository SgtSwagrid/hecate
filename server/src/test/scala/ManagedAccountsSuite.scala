package com.alecdorrington.hecate
package server

import Fixtures.{cheap, enrol}
import cats.effect.{IO, Ref}
import com.alecdorrington.hecate.model.{
  AccountCreation, Action, AuthRefusal, CreatedAccount, Credentials, Gated,
  GroupDetails, Invitee, NamedSubject, NewAccount, Password, PasswordChange,
  PasswordReplacement, PasswordSet, Permitted, Recovery, Resource, ResourceKind,
  Role, Subject, User, UsernameChange,
}
import munit.CatsEffectSuite
import slick.dbio.DBIO

/**
  * Tests of accounts managed by others: created in bulk, then renamed, given
  * passwords, suspended, given away and deleted by whoever holds a grant over
  * them, while their own users keep their passwords and never manage their own
  * accounts through a grant.
  */
class ManagedAccountsSuite extends CatsEffectSuite:

  import ManagedAccountsSuite.*

  test("created accounts join the group at once, owned by their creator"):
    served("create"): world =>
      import world.*
      for
        coach <- signUp("coach")
        team  <- groups.create(coach.id, GroupDetails("Team"))
        made  <- service.create(
          coach,
          AccountCreation(
            List(
              NewAccount("Ada"),
              NewAccount("Ben", Some("chosen-secret")),
            ),
            team.id,
          ),
        )
        created = made.toOption.get
        listed <- service.list(coach)
        inside <- groups.managed(coach.id)
        signed <- created.traverseSignIn(auth)
        owned  <- created.traverseReplace(auth)
        told   <- reported
      yield
        assertEquals(
          created.map(_.user.username),
          List("Ada", "Ben"),
        )
        assertEquals(created(1).password, "chosen-secret")
        // A generated password has room to spare over the policy's minimum.
        assert(created(0).password.length >= cheap.minPasswordLength)
        assertEquals(
          listed.map(_.map(account =>
            (account.user, TestDb.role(ResourceKind.User, account.actions)),
          )),
          Right(created.map(_.user -> Role.Owner)),
        )
        assertEquals(
          listed.map(_.flatMap(_.managers)),
          Right(List.fill(2)(Permitted(
            NamedSubject(Subject.User(coach.id), Some("coach")),
            ResourceKind.User.actionsOf(Role.Owner),
          ))),
        )
        assertEquals(
          inside.flatMap(_.members).flatMap(_.name).toSet,
          Set("Ada", "Ben"),
        )
        // Each must first choose a password of its own.
        assertEquals(signed, List(false, false))
        assertEquals(owned, List(true, true))
        assertEquals(
          listed.map(_.map(_.temporaryPassword)),
          Right(List(true, true)),
        )
        assert(told.contains(
          Affected.Accounts(Set(coach.id) ++ created.map(_.user.id)),
        ))

  test("creation refuses taken and repeated names, and groups not changeable"):
    served("refusals"): world =>
      import world.*
      for
        coach    <- signUp("coach")
        stranger <- signUp("stranger")
        theirs   <- groups.create(stranger.id, GroupDetails("Theirs"))
        taken    <- createIn(
          coach,
          NewAccount("STRANGER"),
          NewAccount("Cy"),
        )
        repeated <- createIn(
          coach,
          NewAccount("Dee"),
          NewAccount("dee "),
        )
        tooMany <- createIn(
          coach,
          List.tabulate(201)(n => NewAccount(s"n$n"))*,
        )
        grouped <- service.create(
          coach,
          AccountCreation(List(NewAccount("Eve")), theirs.id),
        )
        mine  <- groups.create(coach.id, GroupDetails("Mine"))
        owned <- service.create(
          coach,
          AccountCreation(
            List(NewAccount("Fay")),
            mine.id,
            owner = Some(Subject.User(stranger.id)),
          ),
        )
        short <- createIn(coach, NewAccount("Gus", Some("short")))
        none  <- service.list(coach)
      yield
        assertEquals(
          taken,
          Left(AuthRefusal.UsernamesTaken(List("STRANGER"))),
        )
        assertEquals(
          repeated,
          Left(AuthRefusal.UsernamesTaken(List("Dee"))),
        )
        assertEquals(
          tooMany,
          Left(AuthRefusal.TooManyAccounts(200)),
        )
        assertEquals(
          grouped,
          Left(AuthRefusal.GroupMissing),
        )
        assertEquals(
          owned,
          Left(AuthRefusal.SubjectMissing),
        )
        assertEquals(
          short,
          Left(AuthRefusal.PasswordTooShort(8)),
        )
        // Nothing was created by any of them.
        assertEquals(none, Right(List.empty))

  test("a guest creates no accounts, and nobody more than an hour allows"):
    served(
      "limits",
      AuthPolicy(hashIterations = 1000, accountsPerHour = 3),
    ): world =>
      import world.*
      for
        coach <- signUp("coach")
        guest = User(coach.id + 100, "Visitor", guest = true)
        refused <- service.create(guest, AccountCreation(Nil, 1))
        first   <- createIn(
          coach,
          NewAccount("Ada"),
          NewAccount("Ben"),
        )
        second <- createIn(
          coach,
          NewAccount("Cy"),
          NewAccount("Dee"),
        )
        third <- createIn(coach, NewAccount("Eve"))
      yield
        assertEquals(
          refused,
          Left(AuthRefusal.GuestAccount),
        )
        assert(first.isRight)
        assertEquals(
          second,
          Left(AuthRefusal.AccountsCreatedRecently(3)),
        )
        // A refused request counts for nothing.
        assert(third.isRight)

  test("names checked count apart from accounts made, against more an hour"):
    served(
      "limits-taken",
      AuthPolicy(
        hashIterations = 1000,
        accountsPerHour = 3,
        namesCheckedPerHour = 5,
      ),
    ): world =>
      import world.*
      for
        coach <- signUp("coach")
        first <- createIn(coach, NewAccount("Ada"))
        taken <- createIn(
          coach,
          NewAccount("Ada"),
          NewAccount("Ben"),
        )
        retried <- createIn(coach, NewAccount("Ben"))
        third   <- createIn(coach, NewAccount("Cy"))
        tooMany <- createIn(coach, NewAccount("Dee"))
      yield
        assert(first.isRight)
        assertEquals(
          taken,
          Left(AuthRefusal.UsernamesTaken(List("Ada"))),
        )
        // A refusal for its names costs the corrected request no accounts.
        assert(retried.isRight)
        assert(third.isRight)
        // Five names have been checked this hour, and Dee would be the sixth.
        assertEquals(
          tooMany,
          Left(AuthRefusal.AccountsCreatedRecently(3)),
        )

  test("every password someone else set stays on record for its user"):
    served("record"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(
          coach,
          NewAccount("Ada", Some("given-pass-1")),
        )
        ada = made.toOption.get.head.user
        unreplaced <- users.passwordsSetFor(ada.id)
        _          <- replace(
          auth,
          "Ada",
          "given-pass-1",
          "her-own-pass",
        )
        _ <- service.setPassword(coach, ada.id, Password("given-pass-2"))
        // Whoever signs in with it replaces it, and the record says so.
        _ <- replace(
          auth,
          "Ada",
          "given-pass-2",
          "taken-over-1",
        )
        record <- service.passwordsSet(ada)
        listed <- service.list(coach)
      yield
        assertEquals(
          unreplaced.map(set => (set.setter, set.replacedAt)),
          List((Gated.Shown(coach), None)),
        )
        val sets = record.toOption.get
        assertEquals(
          sets.map(_.setter),
          List.fill(2)(Gated.Shown(coach)),
        )
        assert(
          sets.forall(_.replacedAt.isDefined),
          sets,
        )
        assert(sets.head.setAt >= sets(1).setAt, sets)
        assertEquals(
          listed.map(_.map(_.temporaryPassword)),
          Right(List(false)),
        )

  test("a host's objection to a deletion keeps the account"):
    served("objection"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        objected <- service.deleteUnless(coach, ada.id)(DBIO.successful(Some(
          "work elsewhere",
        )))
        kept     <- users.find(ada.id)
        stranger <- signUp("stranger")
        refused  <- service.deleteUnless(stranger, ada.id)(DBIO.successful(
          Option.empty[String],
        ))
        deleted <- service.deleteUnless(coach, ada.id)(DBIO.successful(
          Option.empty[String],
        ))
        gone <- users.find(ada.id)
      yield
        assertEquals(
          objected,
          Right(Some("work elsewhere")),
        )
        assert(kept.isDefined)
        assertEquals(
          refused,
          Left(AuthRefusal.ResourceMissing(Resource.userKind)),
        )
        assertEquals(deleted, Right(None))
        assertEquals(gone, None)

  test("the system never manages an account, by sharing or by creation"):
    served("no-system"): world =>
      import world.*
      for
        coach <- signUp("coach")
        staff <- groups.create(coach.id, GroupDetails("Staff"))
        made  <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        shared <- sharing.grant(
          coach,
          Resource.user(ada.id),
          Subject.System,
          Role.Owner,
        )
        owned <- service.create(
          coach,
          AccountCreation(
            List(NewAccount("Ben")),
            staff.id,
            Some(Subject.System),
          ),
        )
      yield
        assertEquals(
          shared,
          Left(AuthRefusal.SubjectMissing),
        )
        assertEquals(
          owned,
          Left(AuthRefusal.SubjectMissing),
        )

  test("an editor cannot shut out a user who owns their account; an owner can"):
    served("no-lock-out"): world =>
      import world.*
      for
        ada    <- signUp("ada")
        helper <- signUp("helper")
        coach  <- signUp("coach")
        account = Resource.user(ada.id)
        _         <- grant(account, helper, Role.Editor)
        _         <- grant(account, coach, Role.Owner)
        suspended <- service.suspend(helper, ada.id, true)
        set       <- service.setPassword(
          helper,
          ada.id,
          Password("locked-out-1"),
        )
        renamed <- service.rename(helper, ada.id, UsernameChange("Ada L"))
        still   <- db.run(users.suspendedAmong(Seq(ada.id)))
        owners  <- service.suspend(coach, ada.id, true)
        lifted  <- service.suspend(helper, ada.id, false)
      yield
        assertEquals(
          suspended,
          Left(AuthRefusal.MayNotShare(Resource.userKind)),
        )
        assertEquals(
          set,
          Left(AuthRefusal.MayNotShare(Resource.userKind)),
        )
        assert(renamed.isRight, renamed)
        assertEquals(still, Set.empty[Long])
        assertEquals(owners, Right(()))
        assertEquals(lifted, Right(()))

  test(
    "a user who still owns their account deletes it, though others own it too",
  ):
    served("co-owned"): world =>
      import world.*
      for
        ada   <- signUp("ada")
        coach <- signUp("coach")
        _     <- grant(
          Resource.user(ada.id),
          coach,
          Role.Owner,
        )
        gone <- auth.deleteAccount(ada, "hunter2222")
        left <- grants.over(Resource.user(ada.id))
      yield
        assert(gone.isRight, gone)
        assertEquals(left.size, 0)

  test("an account handed back stays suspended while someone still manages it"):
    served("handed-back-managed"): world =>
      import world.*
      for
        coach  <- signUp("coach")
        helper <- signUp("helper")
        made   <- createIn(
          coach,
          NewAccount("Ada", Some("ada-secret")),
        )
        ada = made.toOption.get.head.user
        _ <- grant(
          Resource.user(ada.id),
          helper,
          Role.Editor,
        )
        _       <- service.suspend(coach, ada.id, true)
        deleted <- accounts.delete(coach.id).attempt
        held    <- grants.over(Resource.user(ada.id))
        still   <- db.run(users.suspendedAmong(Seq(ada.id)))
      yield
        assert(deleted.isRight, deleted)
        assertEquals(
          held.map(grant => grant.subject -> grant.role).toSet,
          Set[(Subject, Role)](
            Subject.User(ada.id)    -> Role.Owner,
            Subject.User(helper.id) -> Role.Editor,
          ),
        )
        assertEquals(still, Set(ada.id))

  test("a group never manages an account, by sharing or by creation"):
    served("no-groups"): world =>
      import world.*
      for
        coach <- signUp("coach")
        staff <- groups.create(coach.id, GroupDetails("Staff"))
        made  <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        shared <- sharing.grant(
          coach,
          Resource.user(ada.id),
          Subject.Group(staff.id),
          Role.Editor,
        )
        owned <- service.create(
          coach,
          AccountCreation(
            List(NewAccount("Ben")),
            staff.id,
            Some(Subject.Group(staff.id)),
          ),
        )
      yield
        assertEquals(
          shared,
          Left(AuthRefusal.SubjectMissing),
        )
        assertEquals(
          owned,
          Left(AuthRefusal.SubjectMissing),
        )

  test("an editor renames and sets passwords; a viewer or stranger cannot"):
    served("edit"): world =>
      import world.*
      for
        coach    <- signUp("coach")
        helper   <- signUp("helper")
        stranger <- signUp("stranger")
        made     <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        _ <- grant(
          Resource.user(ada.id),
          helper,
          Role.Viewer,
        )
        session <- replace(
          auth,
          "Ada",
          made.toOption.get.head.password,
          "ada-own-secret",
        )
        viewed <- service.rename(helper, ada.id, UsernameChange("Nope"))
        hidden <- service.rename(
          stranger,
          ada.id,
          UsernameChange("Nope"),
        )
        clash   <- service.rename(coach, ada.id, UsernameChange("HELPER"))
        renamed <- service.rename(coach, ada.id, UsernameChange("Ada L"))
        _       <- reported
        set     <- service.setPassword(coach, ada.id, Password("new-secret"))
        told    <- reported
        ended   <- auth.current(Some(session.get))
        theirs  <- auth.signIn(Credentials("ada l", "new-secret"))
        reused  <- auth.replacePassword(
          PasswordReplacement("ada l", "new-secret", "new-secret"),
        )
        again <- replace(
          auth,
          "ada l",
          "new-secret",
          "ada-newer-secret",
        )
        later <- signIn(auth, "Ada L", "ada-newer-secret")
      yield
        assertEquals(
          viewed,
          Left(AuthRefusal.ResourceMissing(Resource.userKind)),
        )
        assertEquals(
          hidden,
          Left(AuthRefusal.ResourceMissing(Resource.userKind)),
        )
        assertEquals(clash, Left(AuthRefusal.UsernameTaken))
        assertEquals(renamed, Right(User(ada.id, "Ada L")))
        assertEquals(set, Right(()))
        // The person is told who set it, and every session of theirs ends.
        assert(told.contains(Affected.PasswordSet(ada.id, coach.id)))
        assertEquals(ended, Right(None))
        // A manager's password signs nobody in: its user replaces it first.
        assertEquals(
          theirs.map(_._1),
          Left(AuthRefusal.PasswordChangeRequired),
        )
        assertEquals(
          reused.map(_._1),
          Left(AuthRefusal.PasswordReused),
        )
        assert(again.isDefined)
        assert(later.isDefined)

  test("a suspended account cannot be signed in to, by password or code"):
    served("suspend"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(
          coach,
          NewAccount("Ada", Some("ada-secret")),
        )
        ada = made.toOption.get.head.user
        session <- replace(
          auth,
          "Ada",
          "ada-secret",
          "ada-own-secret",
        )
        codes  <- auth.generateRecoveryCodes(ada, "ada-own-secret")
        _      <- service.suspend(coach, ada.id, true)
        ended  <- auth.current(Some(session.get))
        right  <- auth.signIn(Credentials("Ada", "ada-own-secret"))
        wrong  <- auth.signIn(Credentials("Ada", "not-it-at-all"))
        regain <- auth.recover(Recovery(
          "Ada",
          codes.toOption.get.codes.head,
          "another-secret",
        ))
        listed <- service.list(coach)
        _      <- service.suspend(coach, ada.id, false)
        back   <- signIn(auth, "Ada", "ada-own-secret")
        left   <- auth.recoveryCodesLeft(ada)
      yield
        assertEquals(ended, Right(None))
        assertEquals(
          right.map(_._1),
          Left(AuthRefusal.Suspended),
        )
        // Suspension is told only to someone who knows the password.
        assertEquals(
          wrong.map(_._1),
          Left(AuthRefusal.CredentialsIncorrect),
        )
        assertEquals(
          regain.map(_._1),
          Left(AuthRefusal.Suspended),
        )
        assertEquals(
          listed.map(_.map(_.suspended)),
          Right(List(true)),
        )
        assert(back.isDefined)
        // The refused recovery used up no code.
        assertEquals(left, Right(10))

  test("a manager answers invitations for the account, and invites it in"):
    served("invitations"): world =>
      import world.*
      for
        coach    <- signUp("coach")
        other    <- signUp("other")
        stranger <- signUp("stranger")
        viewer   <- signUp("viewer")
        made     <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        _ <- grant(
          Resource.user(ada.id),
          viewer,
          Role.Viewer,
        )
        club   <- groups.create(other.id, GroupDetails("Club"))
        mine   <- groups.create(coach.id, GroupDetails("Mine"))
        _      <- groups.invite(other.id, club.id, Invitee.User("Ada"))
        listed <- service.list(coach)
        seen   <- service.list(viewer)
        waiting = listed.toOption.get.head.invitations
        refused <- groupService.accept(stranger, waiting.head.id)
        _       <- reported
        taken   <- groupService.accept(coach, waiting.head.id)
        told    <- reported
        // Inviting an account one may change into a group one may change joins.
        _       <- groups.invite(coach.id, mine.id, Invitee.User("Ada"))
        joined  <- groups.memberships(ada.id)
        pending <- groups.invitations(ada.id)
        // Whoever may change the account takes it out of a group, too.
        barred <- groupService.remove(stranger, club.id, Subject.User(ada.id))
        // Seeing the account is not enough to take it out.
        viewed <- groupService.remove(viewer, club.id, Subject.User(ada.id))
        out    <- groupService.remove(coach, club.id, Subject.User(ada.id))
        left   <- groups.memberships(ada.id)
      yield
        assertEquals(
          waiting.map(_.group.name),
          List("Club"),
        )
        assertEquals(
          waiting.map(_.inviter),
          List(Gated.Shown(other)),
        )
        // Who sent it is the answerers' alone.
        assertEquals(
          seen.map(_.flatMap(_.invitations.map(_.inviter))),
          Right(List(Gated.Withheld)),
        )
        assertEquals(
          refused,
          Left(AuthRefusal.InvitationMissing),
        )
        assertEquals(taken, Right(()))
        // Whoever manages the account sees what awaits it, so is told too.
        assert(told.exists(tells(coach, ada)))
        assertEquals(
          joined.map(_.group.name).toSet,
          Set("Team of coach", "Club", "Mine"),
        )
        assertEquals(pending, List.empty)
        assertEquals(barred, Left(AuthRefusal.GroupMissing))
        assertEquals(viewed, Left(AuthRefusal.GroupMissing))
        assertEquals(out, Right(()))
        assertEquals(
          left.map(_.group.name).toSet,
          Set("Team of coach", "Mine"),
        )

  test("the person keeps their password, but deletion is the managers'"):
    served("own"): world =>
      import world.*
      for
        coach  <- signUp("coach")
        helper <- signUp("helper")
        made   <- createIn(
          coach,
          NewAccount("Ada", Some("ada-secret")),
        )
        ada = made.toOption.get.head.user
        _ <- grant(
          Resource.user(ada.id),
          helper,
          Role.Editor,
        )
        changed <- auth.changePassword(
          ada,
          PasswordChange("ada-secret", "ada-secret-2"),
        )
        selfDelete <- auth.deleteAccount(ada, "ada-secret-2")
        managers   <- service.managers(ada)
        editDelete <- service.delete(helper, ada.id)
        // Released by making Ada its owner, and its managers stepping down.
        released <- sharing.grant(
          coach,
          Resource.user(ada.id),
          Subject.User(ada.id),
          Role.Owner,
        )
        _ <- sharing.revoke(
          coach,
          Resource.user(ada.id),
          Subject.User(helper.id),
        )
        _ <- sharing.revoke(
          coach,
          Resource.user(ada.id),
          Subject.User(coach.id),
        )
        after <- service.managers(ada)
        free  <- auth.deleteAccount(ada, "ada-secret-2")
      yield
        assert(changed.isRight)
        assertEquals(
          selfDelete.map(_ => ()),
          Left(AuthRefusal.AccountManaged),
        )
        assertEquals(
          managers.map(_.map(manager =>
            (
              manager.value.subject,
              TestDb.role(ResourceKind.User, manager.actions),
            ),
          )),
          Right(List(
            Subject.User(coach.id)  -> Role.Owner,
            Subject.User(helper.id) -> Role.Editor,
          )),
        )
        assertEquals(
          editDelete,
          Left(AuthRefusal.ResourceMissing(Resource.userKind)),
        )
        assertEquals(released, Right(()))
        assertEquals(after, Right(List.empty))
        assert(free.isRight)

  test("an owner deletes an account, which takes its grants with it"):
    served("delete"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(coach, NewAccount("Ada"))
        ada = made.toOption.get.head.user
        deleted <- service.delete(coach, ada.id)
        gone    <- users.find(ada.id)
        listed  <- service.list(coach)
        held    <- grants.over(Resource.user(ada.id))
      yield
        assertEquals(deleted, Right(()))
        assertEquals(gone, None)
        assertEquals(listed, Right(List.empty))
        assertEquals(held, List.empty)

  test("a user owns their own account, but manages it only as themselves"):
    served("self"): world =>
      import world.*
      for
        coach  <- signUp("coach")
        member <- signUp("member")
        staff  <- groups.create(coach.id, GroupDetails("Staff"))
        _      <- enrol(groups, coach, staff.id, member)
        _      <- groups.join(coach.id, staff.id)
        _      <- grant(
          Resource.user(member.id),
          Subject.Group(staff.id),
          Role.Owner,
        )
        own <- grants
          .actions(member.id, Resource.user(member.id))
          .map(TestDb.roleOf(ResourceKind.User, _))
        theirs <- grants
          .actions(coach.id, Resource.user(member.id))
          .map(TestDb.roleOf(ResourceKind.User, _))
        listed   <- service.list(member)
        selfEdit <- service.suspend(member, member.id, true)
        selfMade <- sharing.grant(
          coach,
          Resource.user(coach.id),
          Subject.User(coach.id),
          Role.Owner,
        )
        linked <- sharing.setLink(
          member,
          Resource.user(coach.id),
          Role.Viewer,
        )
      yield
        assertEquals(own, Some(Role.Owner))
        assertEquals(theirs, Some(Role.Owner))
        assertEquals(listed, Right(List.empty))
        assertEquals(
          selfEdit,
          Left(AuthRefusal.ManagingSelf),
        )
        // Granting oneself what one holds changes nothing, and is no harm.
        assertEquals(selfMade, Right(()))
        assertEquals(
          linked.map(_ => ()),
          Left(AuthRefusal.ResourceMissing(Resource.userKind)),
        )

  test("an owner hands an account to someone else through sharing"):
    served("transfer"): world =>
      import world.*
      for
        coach     <- signUp("coach")
        colleague <- signUp("colleague")
        staff     <- groups.create(coach.id, GroupDetails("Staff"))
        _         <- enrol(groups, coach, staff.id, colleague)
        made      <- createIn(coach, NewAccount("Ada"))
        ada     = made.toOption.get.head.user
        account = Resource.user(ada.id)
        _ <- sharing.grant(
          coach,
          account,
          Subject.User(colleague.id),
          Role.Owner,
        )
        _    <- reported
        _    <- sharing.revoke(coach, account, Subject.User(coach.id))
        told <- reported
        hers <- service.list(colleague)
        his  <- service.list(coach)
      yield
        assertEquals(
          hers.map(_.map(_.user)),
          Right(List(ada)),
        )
        assertEquals(his, Right(List.empty))
        assert(
          told.contains(Affected.Accounts(Set(colleague.id, coach.id, ada.id))),
        )

  test("a user owns their account until they give it away, then it is managed"):
    served("owned"): world =>
      import world.*
      for
        ada   <- signUp("ada")
        coach <- signUp("coach")
        staff <- groups.create(ada.id, GroupDetails("Staff"))
        _     <- enrol(groups, ada, staff.id, coach)
        own   <- grants.may(
          ada.id,
          Resource.user(ada.id),
          Action.Delete,
        )
        // Ada hands her account to the coach, and steps down.
        _ <- sharing.grant(
          ada,
          Resource.user(ada.id),
          Subject.User(coach.id),
          Role.Owner,
        )
        _ <- sharing.revoke(
          ada,
          Resource.user(ada.id),
          Subject.User(ada.id),
        )
        managers <- service.managers(ada)
        refused  <- auth.deleteAccount(ada, "hunter2222")
        listed   <- service.list(coach)
      yield
        assert(own)
        assertEquals(
          managers.map(_.map(_.value.subject)),
          Right(List(Subject.User(coach.id))),
        )
        assertEquals(
          refused.map(_ => ()),
          Left(AuthRefusal.AccountManaged),
        )
        assertEquals(
          listed.map(_.map(_.user.id)),
          Right(List(ada.id)),
        )

  test("an account its deleted manager alone owned is its user's again"):
    served("handed-back"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(
          coach,
          NewAccount("Ada", Some("ada-secret")),
        )
        ada = made.toOption.get.head.user
        _       <- service.suspend(coach, ada.id, true)
        deleted <- accounts.delete(coach.id).attempt
        owns    <- grants.may(
          ada.id,
          Resource.user(ada.id),
          Action.Delete,
        )
        held  <- grants.over(Resource.user(ada.id))
        still <- db.run(users.suspendedAmong(Seq(ada.id)))
      yield
        assert(deleted.isRight, deleted)
        assert(owns)
        assertEquals(
          held.map(grant => grant.subject -> grant.role),
          List(Subject.User(ada.id) -> Role.Owner),
        )
        assertEquals(still, Set.empty[Long])

  test("releasing an account through sharing lifts its suspension"):
    served("released"): world =>
      import world.*
      for
        coach <- signUp("coach")
        made  <- createIn(
          coach,
          NewAccount("Ada", Some("ada-secret")),
        )
        ada     = made.toOption.get.head.user
        account = Resource.user(ada.id)
        _ <- service.suspend(coach, ada.id, true)
        _ <- sharing.grant(
          coach,
          account,
          Subject.User(ada.id),
          Role.Owner,
        )
        during <- db.run(users.suspendedAmong(Seq(ada.id)))
        _      <- sharing.revoke(coach, account, Subject.User(coach.id))
        after  <- db.run(users.suspendedAmong(Seq(ada.id)))
      yield
        assertEquals(during, Set(ada.id))
        assertEquals(after, Set.empty[Long])

object ManagedAccountsSuite:

  /** Whether a change to groups is told to both people. */
  private def tells(one: User, other: User)(change: Affected): Boolean =
    change match
      case Affected.Groups(Audience.People(people), _) => people(one.id) &&
        people(other.id)
      case _ => false

  extension (created: List[CreatedAccount])

    /** Whether each account signs in with its password. */
    private def traverseSignIn(auth: AuthService): IO[List[Boolean]] =
      import cats.syntax.all.*
      created.traverse(account =>
        signIn(
          auth,
          account.user.username,
          account.password,
        ).map(_.isDefined),
      )

    /** Whether each account signs in replacing its password with its own. */
    private def traverseReplace(auth: AuthService): IO[List[Boolean]] =
      import cats.syntax.all.*
      created.traverse(account =>
        replace(
          auth,
          account.user.username,
          account.password,
          s"${ account.password }-own",
        ).map(_.isDefined),
      )

  /**
    * The session token signing in opens, replacing a password someone else set
    * with one's own, or `None` if refused.
    */
  private def replace
    (
      auth: AuthService,
      username: String,
      handedOut: String,
      own: String,
    )
    : IO[Option[String]] = auth
    .replacePassword(PasswordReplacement(username, handedOut, own))
    .map(_.toOption.map(_._2.token))

  /** The session token signing in opens, or `None` if refused. */
  private def signIn
    (
      auth: AuthService,
      username: String,
      password: String,
    )
    : IO[Option[String]] = auth
    .signIn(Credentials(username, password))
    .map(_.toOption.map(_._2.token))

  /** The services under test over one fresh database, with what they told. */
  private final class World
    (
      val db: TestDb,
      told: Ref[IO, List[Affected]],
      policy: AuthPolicy,
    ):

    private def tell(change: Affected): IO[Unit] = told.update(change :: _)

    val users: UserStore   = UserStore(TestDb.tables, db)
    val grants: GrantStore = TestDb.grantStore(db)
    val groups: GroupStore = TestDb.groupStore(db)

    val accounts: AccountStore = AccountStore(
      TestDb.tables,
      db,
      users,
      groups,
      _ => DBIO.unit,
    )

    val auth: AuthService = AuthService(
      users,
      policy,
      accounts = Some(accounts),
      affected = tell,
    )

    val service: AccountService = AccountService(
      TestDb.tables,
      db,
      users,
      groups,
      Some(accounts),
      policy,
      affected = tell,
    )

    val groupService: GroupService = GroupService(groups, affected = tell)

    val sharing: SharingService = SharingService(
      LinkStore(TestDb.tables),
      groups,
      db,
      groups.named,
      affected = tell,
    )

    def signUp(name: String): IO[User] = Fixtures.signUp(auth, name).map(_._1)

    /** Creates accounts as the user, into a group of theirs made for them. */
    def createIn
      (user: User, accounts: NewAccount*)
      : IO[Either[AuthRefusal, List[CreatedAccount]]] = groups
      .create(
        user.id,
        GroupDetails(s"Team of ${ user.username }"),
      )
      .flatMap(group =>
        service.create(
          user,
          AccountCreation(accounts.toList, group.id),
        ),
      )

    def grant
      (
        resource: Resource[?],
        user: User,
        role: Role,
      )
      : IO[Unit] = grant(resource, Subject.User(user.id), role)

    def grant
      (
        resource: Resource[?],
        subject: Subject,
        role: Role,
      )
      : IO[Unit] = Fixtures.grant(grants, db)(resource, subject, role)

    /** Whatever has been told since last asked, oldest first, forgetting it. */
    def reported: IO[List[Affected]] = told.getAndSet(List.empty).map(_.reverse)

  private def served
    (name: String, policy: AuthPolicy = cheap)
    (check: World => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"managed-$name")
    .use(db =>
      Ref
        .of[IO, List[Affected]](List.empty)
        .map(World(db, _, policy))
        .flatMap(check),
    )
