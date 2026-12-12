package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, invitationTo, named, refusal, register}
import TestDb.tables.profile.api.*
import cats.effect.IO
import com.alecdorrington.hecate.i18n.Wording
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, Gated, GroupDetails, Invitee, NamedSubject, Resource,
  ResourceKind, Role, Subject, User,
}
import munit.CatsEffectSuite

/** Who manages a group, by grants over it, and who acts for the system. */
class OwnershipSuite extends CatsEffectSuite:

  import OwnershipSuite.*

  test("a group's creator owns it, and nobody else manages or creates in it"):
    withStores("creator"): world =>
      import world.*
      for
        owner    <- register(users, "owner")
        stranger <- register(users, "stranger")
        team     <- groups.create(owner.id, GroupDetails("Team"))
        mine     <- groups.managed(owner.id)
        theirs   <- groups.managed(stranger.id)
        refused  <- refusal(groups.invite(
          stranger.id,
          team.id,
          Invitee.User("owner"),
        ))
        absent <- refusal(groups.invite(
          stranger.id,
          9999L,
          Invitee.User("owner"),
        ))
        deleted <- refusal(groups.delete(stranger.id, team.id))
        nested  <- refusal(groups.create(
          stranger.id,
          GroupDetails("Inside", List(team.id)),
        ))
        kept <- groups.managed(owner.id)
      yield
        assertEquals(
          mine.map(view =>
            (view.group.id, TestDb.role(ResourceKind.Group, view.actions)),
          ),
          List(team.id -> Role.Owner),
        )
        assertEquals(theirs, List.empty)
        // Another's group reads exactly like one that does not exist.
        assertEquals(
          refused,
          said(AuthRefusal.GroupMissing),
        )
        assertEquals(refused, absent)
        assertEquals(
          deleted,
          said(AuthRefusal.GroupMissing),
        )
        // A group is created in another only by someone who may change that.
        assertEquals(
          nested,
          said(AuthRefusal.ParentGroupMissing),
        )
        assertEquals(kept.map(_.group.id), List(team.id))

  test("a viewer sees who is in a group but changes nothing"):
    withStores("viewer"): world =>
      import world.*
      for
        owner  <- register(users, "owner")
        viewer <- register(users, "viewer")
        member <- register(users, "member")
        team   <- groups.create(owner.id, GroupDetails("Team"))
        _      <- enrol(groups, owner, team.id, member)
        _      <- groups.link(owner.id, team.id)
        _      <- give(
          Resource.group(team.id),
          Subject.User(viewer.id),
          Role.Viewer,
        )
        seen    <- groups.managed(viewer.id)
        invited <- refusal(groups.invite(
          viewer.id,
          team.id,
          Invitee.User("owner"),
        ))
        renamed <- refusal(groups.rename(viewer.id, team.id, "Mine now"))
        deleted <- refusal(groups.delete(viewer.id, team.id))
      yield
        assertEquals(
          seen.map(view => TestDb.role(ResourceKind.Group, view.actions)),
          List(Role.Viewer),
        )
        assertEquals(
          seen.flatMap(_.members),
          List(named(member)),
        )
        // A viewer may not hand out the link, which would let people in.
        assertEquals(seen.map(_.inviteCode), List(None))
        assertEquals(
          invited,
          said(AuthRefusal.GroupMissing),
        )
        assertEquals(
          renamed,
          said(AuthRefusal.GroupMissing),
        )
        assertEquals(
          deleted,
          said(AuthRefusal.GroupMissing),
        )

  test("an editor changes who is in a group, but cannot delete it"):
    withStores("editor"): world =>
      import world.*
      for
        owner  <- register(users, "owner")
        editor <- register(users, "editor")
        member <- register(users, "member")
        team   <- groups.create(owner.id, GroupDetails("Team"))
        _      <- give(
          Resource.group(team.id),
          Subject.User(editor.id),
          Role.Editor,
        )
        _ <- groups.invite(
          editor.id,
          team.id,
          Invitee.User(member.username),
        )
        invited <- invitationTo(groups, member, team.id)
        _       <- groups.accept(member.id, invited.id)
        _       <- groups.rename(editor.id, team.id, "Renamed")
        _       <- groups.join(editor.id, team.id)
        seen    <- groups.managed(owner.id)
        sent    <- groups.invitations(member.id)
        deleted <- refusal(groups.delete(editor.id, team.id))
        mayAsk  <- groups.grants.mayAddress(editor.id, Subject.User(member.id))
      yield
        // An invitation says who sent it.
        assertEquals(invited.inviter, Gated.Shown(editor))
        assertEquals(
          seen.map(_.group.name),
          List("Renamed"),
        )
        assertEquals(
          seen.flatMap(_.members).map(_.subject.id).sorted,
          List(editor.id, member.id).sorted,
        )
        assertEquals(sent, List.empty)
        assertEquals(
          deleted,
          said(AuthRefusal.GroupMissing),
        )
        assert(mayAsk)

  test("members see every owner of their group"):
    withStores("owners"): world =>
      import world.*
      for
        owner  <- register(users, "owner")
        other  <- register(users, "other")
        member <- register(users, "member")
        team   <- groups.create(owner.id, GroupDetails("Team"))
        _      <- give(
          Resource.group(team.id),
          Subject.User(other.id),
          Role.Owner,
        )
        _ <- give(
          Resource.group(team.id),
          Subject.System,
          Role.Owner,
        )
        _      <- enrol(groups, owner, team.id, member)
        joined <- groups.memberships(member.id)
      yield assertEquals(
        joined.map(_.owners),
        List(List(
          NamedSubject(Subject.System, None),
          NamedSubject(Subject.User(other.id), Some("other")),
          NamedSubject(Subject.User(owner.id), Some("owner")),
        )),
      )

  test("a group owned by another is managed by that group's members"):
    withStores("owning-group"): world =>
      import world.*
      for
        head      <- register(users, "head")
        colleague <- register(users, "colleague")
        staff     <- groups.create(head.id, GroupDetails("Staff"))
        _         <- enrol(groups, head, staff.id, colleague)
        rota      <- groups.create(head.id, GroupDetails("Rota"))
        _         <- give(
          Resource.group(rota.id),
          Subject.Group(staff.id),
          Role.Owner,
        )
        seen <- groups.managed(colleague.id)
        _    <- groups.rename(colleague.id, rota.id, "Weekly rota")
      yield assertEquals(
        seen.map(view =>
          (view.group.id, TestDb.role(ResourceKind.Group, view.actions)),
        ),
        List(rota.id -> Role.Owner),
      )

  test("an account takes the groups it and its groups alone own, no others"):
    withStores("account", Set("ops@example.com")): world =>
      import world.*
      for
        first  <- register(users, "first")
        second <- register(users, "second")
        _      <- confirm(first, "ops@example.com")
        shared <- groups.create(first.id, GroupDetails("Shared"))
        alone  <- groups.create(first.id, GroupDetails("Alone"))
        board  <- groups.create(first.id, GroupDetails("Board"))
        panel  <- groups.create(first.id, GroupDetails("Panel"))
        rota   <- groups.create(first.id, GroupDetails("Rota"))
        _      <- give(
          Resource.group(shared.id),
          Subject.User(second.id),
          Role.Owner,
        )
        // Owned only by a group the account alone owns.
        _ <- give(
          Resource.group(panel.id),
          Subject.Group(board.id),
          Role.Owner,
        )
        _ <- db.run(grantsOf(panel.id, Subject.User(first.id)).delete)
        // Owned by the system, for which the account acts as an operator.
        _ <- give(
          Resource.group(rota.id),
          Subject.System,
          Role.Owner,
        )
        _        <- db.run(grantsOf(rota.id, Subject.User(first.id)).delete)
        managing <- groups.managed(first.id)
        _        <- accounts.delete(first.id)
        left     <- groups.managed(second.id)
        gone     <- groups.names(Seq(alone.id, board.id, panel.id))
        kept     <- groups.names(Seq(rota.id))
        held     <- grants.over(Resource.group(shared.id))
      yield
        assertEquals(
          managing
            .find(_.group.id == rota.id)
            .map(view => TestDb.role(ResourceKind.Group, view.actions)),
          Some(Role.Owner),
        )
        assertEquals(left.map(_.group.id), List(shared.id))
        assertEquals(gone, Map.empty)
        assertEquals(kept, Map(rota.id -> "Rota"))
        assertEquals(
          held,
          List(model.Grant(
            Resource.group(shared.id),
            Subject.User(second.id),
            Role.Owner,
          )),
        )

  test("deleting a group lifts its member groups, whoever owns them"):
    withStores("lift"): world =>
      import world.*
      for
        owner  <- register(users, "owner")
        other  <- register(users, "other")
        top    <- groups.create(owner.id, GroupDetails("Top"))
        middle <- groups.create(
          owner.id,
          GroupDetails("Middle", List(top.id)),
        )
        _ <- give(
          Resource.group(middle.id),
          Subject.User(other.id),
          Role.Editor,
        )
        // Someone who may change the middle group creates their own inside it.
        theirs <- groups.create(
          other.id,
          GroupDetails("Theirs", List(middle.id)),
        )
        ours <- groups.create(
          owner.id,
          GroupDetails("Ours", List(middle.id)),
        )
        _    <- groups.delete(owner.id, middle.id)
        left <- groups.managed(other.id)
        kept <- groups.managed(owner.id)
        gone <- groups.names(Seq(middle.id, ours.id))
      yield
        assertEquals(gone, Map(ours.id -> "Ours"))
        assertEquals(
          left.map(view => (view.group.id, view.memberOf.map(_.id))),
          List(theirs.id -> List(top.id)),
        )
        assertEquals(
          kept.find(_.group.id == top.id).map(_.members.flatMap(_.name)),
          Some(List("Ours", "Theirs")),
        )

  test(
    "whoever manages an enclosing group may address a member group's members",
  ):
    withStores("addressers"): world =>
      import world.*
      for
        head   <- register(users, "head")
        leader <- register(users, "leader")
        member <- register(users, "member")
        all    <- groups.create(head.id, GroupDetails("Everyone"))
        _      <- give(
          Resource.group(all.id),
          Subject.User(leader.id),
          Role.Editor,
        )
        squad <- groups.create(
          leader.id,
          GroupDetails("Squad", List(all.id)),
        )
        _      <- enrol(groups, leader, squad.id, member)
        found  <- groups.grants.addressersOf(member.id)
        nobody <- groups.grants.addressersOf(head.id)
        within <- groups.grants.subjects.membersWithin(Seq(all.id))
        none   <- groups.grants.subjects.membersWithin(Seq.empty)
      yield
        assertEquals(found, Set(head.id, leader.id))
        assertEquals(nobody, Set.empty)
        assertEquals(within, List(member.id))
        assertEquals(none, List.empty)

  test("only a confirmed operator address acts for, and holds as, the system"):
    withStores(
      "operators",
      Set("Ops@Example.com", "two@example.com"),
    ): world =>
      import world.*
      val document = TestDb.Document(1)
      for
        operator <- register(users, "operator")
        two      <- register(users, "two")
        pending  <- register(users, "pending")
        _        <- confirm(operator, "ops@example.com")
        _        <- confirm(two, "two@example.com")
        _        <- give(document, Subject.System, Role.Owner)
        acting   <- groups.grants.subjects.subjectsOf(operator.id)
        others   <- groups.grants.subjects.subjectsOf(pending.id)
        mayGive  <- groups.grants.mayAddress(operator.id, Subject.System)
        mayNot   <- groups.grants.mayAddress(pending.id, Subject.System)
        listed   <- groups.grants.addressable(operator.id)
        held     <- grants
          .actions(operator.id, document)
          .map(TestDb.roleOf(TestDb.Document, _))
        theirs <- grants
          .actions(pending.id, document)
          .map(TestDb.roleOf(TestDb.Document, _))
        holders <- grants.holders(document)
      yield
        assertEquals(
          acting,
          List(
            Subject.User(operator.id),
            Subject.System,
          ),
        )
        assertEquals(others, List(Subject.User(pending.id)))
        assert(mayGive)
        assert(!mayNot)
        assertEquals(
          listed.take(2),
          List(
            Subject.User(operator.id),
            Subject.System,
          ),
        )
        // Whatever the system holds, every operator holds.
        assertEquals(held, Some(Role.Owner))
        assertEquals(theirs, None)
        assertEquals(holders, Set(operator.id, two.id))

  test("a member may address a group that runs their group, not its members"):
    withStores("admins", Set.empty): world =>
      import world.*
      for
        head   <- register(users, "head")
        admin  <- register(users, "admin")
        member <- register(users, "member")
        admins <- groups.create(head.id, GroupDetails("Admins"))
        _      <- enrol(groups, head, admins.id, admin)
        staff  <- groups.create(head.id, GroupDetails("Staff"))
        _      <- enrol(groups, head, staff.id, member)
        _      <- give(
          Resource.group(staff.id),
          Subject.Group(admins.id),
          Role.Owner,
        )
        // A group that may only change theirs is not shown to its members.
        helpers <- groups.create(head.id, GroupDetails("Helpers"))
        _       <- give(
          Resource.group(staff.id),
          Subject.Group(helpers.id),
          Role.Editor,
        )
        editors <- groups
          .grants
          .mayAddress(member.id, Subject.Group(helpers.id))
        listed  <- groups.grants.addressable(member.id)
        runners <- groups.grants.mayAddress(member.id, Subject.Group(admins.id))
        oneOfThem <- groups.grants.mayAddress(member.id, Subject.User(admin.id))
      yield
        assert(
          listed.contains(Subject.Group(admins.id)),
          listed,
        )
        assert(
          !listed.contains(Subject.User(admin.id)),
          listed,
        )
        assert(
          !listed.contains(Subject.Group(helpers.id)),
          listed,
        )
        assert(runners)
        assert(!editors)
        assert(!oneOfThem)

object OwnershipSuite:

  /** A refusal as the store reports it, in English. */
  private def said(refusal: AuthRefusal): Option[String] =
    Some(Wording.english.phrase(refusal))

  /** The stores of one throwaway database. */
  private final class World(val db: TestDb, operators: Set[String]):

    val users: UserStore = UserStore(TestDb.tables, db)

    val grants: GrantStore = GrantStore(
      TestDb.tables,
      db,
      Subjects(TestDb.tables, db, operators),
      TestDb.kinds,
    )

    val groups: GroupStore = GroupStore(TestDb.tables, db, grants)

    val accounts: AccountStore = AccountStore(
      TestDb.tables,
      db,
      users,
      groups,
      _ => DBIO.unit,
    )

    def give
      (
        resource: Resource[?],
        subject: Subject,
        role: Role,
      )
      : IO[Unit] = grant(grants, db)(resource, subject, role)

    /** Marks an address as confirmed, as opening its mailed link would. */
    def confirm(user: User, address: String): IO[Unit] = db
      .run(
        TestDb
          .tables
          .users
          .filter(_.id === user.id)
          .map(_.email)
          .update(Some(address)),
      )
      .void

    def grantsOf(group: Long, subject: Subject) = TestDb
      .tables
      .grants
      .filter(row =>
        row.resourceKind === Resource.groupKind && row.resourceId === group &&
        row.subjectKind === subject.kind && row.subjectId === subject.id,
      )

  private def withStores
    (
      name: String,
      operators: Set[String] = Set.empty,
    )
    (check: World => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"ownership-$name")
    .use(db => check(World(db, operators)))
