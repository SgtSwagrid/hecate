package com.alecdorrington.hecate
package server

import Fixtures.{enrol, grant, invitationTo, named, refusal, register}
// The tables' own profile: a concrete profile's `api` would bring a second,
// clashing set of extension methods into scope.
import TestDb.tables.profile.api.*
import cats.effect.IO
import cats.syntax.all.*
import com.alecdorrington.hecate.model.{
  Access, Gated, GroupDetails, Invitee, NamedSubject, Resource, Subject,
}
import munit.CatsEffectSuite

class GroupStoreSuite extends CatsEffectSuite:

  private def withStores
    (name: String)
    (check: (GroupStore, UserStore) => IO[Unit])
    : IO[Unit] = TestDb.groups(s"groups-$name").use(check.tupled)

  test("created groups are listed back for their owner, in place, and empty"):
    withStores("create"): (groups, users) =>
      for
        owner <- register(users, "manager")
        dept  <- groups.create(owner.id, GroupDetails("Sales"))
        team  <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id)),
        )
        _ <- groups.create(
          owner.id,
          GroupDetails("Front desk", List(team.id)),
        )
        all <- groups.managed(owner.id)
      yield
        assertEquals(
          all.map(_.group).headOption,
          Some(dept),
        )
        assertEquals(
          all.map(view => (view.group.name, view.memberOf.map(_.id))),
          List(
            ("Sales", List.empty),
            ("Retail", List(dept.id)),
            ("Front desk", List(team.id)),
          ),
        )
        assertEquals(
          all.map(_.members.flatMap(_.name)),
          List(
            List("Retail"),
            List("Front desk"),
            List.empty,
          ),
        )
        assertEquals(all.flatMap(_.invitees), List.empty)

  test("renaming changes a name alone, and a group joins its owner's at once"):
    withStores("rename"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        stranger <- register(users, "stranger")
        dept     <- groups.create(owner.id, GroupDetails("Sales"))
        team     <- groups.create(owner.id, GroupDetails("Retail"))
        _        <- groups.rename(owner.id, team.id, "Outlets")
        refused  <- refusal(groups.rename(stranger.id, team.id, "Mine"))
        _        <- groups.invite(
          owner.id,
          dept.id,
          Invitee.Group(team.id),
        )
        all  <- groups.managed(owner.id)
        onto <- refusal(groups.invite(
          owner.id,
          team.id,
          Invitee.Group(dept.id),
        ))
        ontoSelf <- refusal(groups.invite(
          owner.id,
          dept.id,
          Invitee.Group(dept.id),
        ))
      yield
        assertEquals(
          refused,
          Some("That group doesn't exist."),
        )
        assertEquals(
          all.map(view => (view.group.name, view.memberOf.map(_.name))),
          List(
            ("Sales", List.empty),
            ("Outlets", List("Sales")),
          ),
        )
        assertEquals(
          onto,
          Some("A group can't be within itself."),
        )
        assertEquals(ontoSelf, onto)

  test("deleting a group deletes its members, invitations and grants alone"):
    TestDb
      .open("groups-delete")
      .use: db =>
        var cascaded  = List.empty[Long]
        var surviving = 0
        val groups    = GroupStore(
          TestDb.tables,
          db,
          GrantStore(TestDb.tables, db),
          subjects =>
            val ids = subjects.collect { case Subject.Group(id) => id }
            // The groups must still exist while the cascade runs.
            TestDb
              .tables
              .groups
              .filter(_.id inSet ids)
              .length
              .result
              .map: present =>
                cascaded = ids.toList
                surviving = present,
        )
        val users    = UserStore(TestDb.tables, db)
        val grants   = GrantStore(TestDb.tables, db)
        val document = Resource("document", 1)
        for
          owner    <- register(users, "manager")
          employee <- register(users, "employee")
          clerk    <- register(users, "clerk")
          invited  <- register(users, "invited")
          company  <- groups.create(owner.id, GroupDetails("Company"))
          dept     <- groups.create(
            owner.id,
            GroupDetails("Sales", List(company.id)),
          )
          team <- groups.create(
            owner.id,
            GroupDetails("Retail", List(dept.id)),
          )
          keep <- groups.create(owner.id, GroupDetails("Chess club"))
          _    <- enrol(groups, owner, team.id, employee)
          _    <- enrol(groups, owner, dept.id, clerk)
          _    <- groups.invite(
            owner.id,
            dept.id,
            Invitee.User("invited"),
          )
          _ <- grant(grants, db)(
            document,
            Subject.Group(dept.id),
            Access.View,
          )
          _ <- grant(grants, db)(
            document,
            Subject.Group(keep.id),
            Access.View,
          )
          _       <- groups.delete(owner.id, dept.id)
          all     <- groups.managed(owner.id)
          theirs  <- groups.grants.subjects.enclosing(employee.id)
          none    <- groups.grants.subjects.enclosing(clerk.id)
          pending <- groups.invitations(invited.id)
          left    <- grants.over(document)
        yield
          assertEquals(
            all.map(_.group),
            List(company, team, keep),
          )
          // Its member group takes its place, so its members stay within.
          assertEquals(
            all.map(_.memberOf.map(_.id)),
            List(
              List.empty,
              List(company.id),
              List.empty,
            ),
          )
          assertEquals(
            theirs,
            List(company.id, team.id).sorted,
          )
          assertEquals(none, List.empty)
          assertEquals(pending, List.empty)
          assertEquals(
            left.map(_.subject),
            List(Subject.Group(keep.id)),
          )
          // The cascade sees the group before it is deleted.
          assertEquals(cascaded, List(dept.id))
          assertEquals(surviving, 1)

  test(
    "an invited user is an invitee, not a member, and is reached by nothing",
  ):
    withStores("invite"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        team     <- groups.create(owner.id, GroupDetails("Retail"))
        _        <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("Employee"),
        )
        // Inviting the same user twice makes one invitation, whatever the
        // whitespace around the name.
        _ <- groups.invite(
          owner.id,
          team.id,
          Invitee.User(" employee\n"),
        )
        unknown <- refusal(groups.invite(
          owner.id,
          team.id,
          Invitee.User("nobody"),
        ))
        view    <- groups.managed(owner.id).map(_.head)
        sent    <- groups.invitations(employee.id)
        reached <- groups.grants.subjects.enclosing(employee.id)
        joined  <- groups.memberships(employee.id)
      yield
        assertEquals(view.members, List.empty)
        assertEquals(view.invitees, List(named(employee)))
        assertEquals(sent.map(_.group.id), List(team.id))
        assertEquals(
          sent.map(_.inviter),
          List(Gated.Shown(owner)),
        )
        assertEquals(reached, List.empty)
        assertEquals(joined, List.empty)
        assertEquals(
          unknown,
          Some("No user is called \"nobody\"."),
        )

  test("accepting an invitation makes a member, whom inviting changes no more"):
    withStores("accept"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        dept     <- groups.create(owner.id, GroupDetails("Sales"))
        team     <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id)),
        )
        _ <- enrol(groups, owner, team.id, employee)
        _ <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("employee"),
        )
        view <- groups.managed(owner.id).map(_.find(_.group.id == team.id).get)
        sent <- groups.invitations(employee.id)
        reached <- groups.grants.subjects.enclosing(employee.id)
      yield
        assertEquals(view.members, List(named(employee)))
        assertEquals(view.invitees, List.empty)
        assertEquals(sent, List.empty)
        assertEquals(reached, List(dept.id, team.id).sorted)

  test("an invitation can be accepted only once, and only by its invitee"):
    withStores("accept-once"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        stranger <- register(users, "stranger")
        team     <- groups.create(owner.id, GroupDetails("Retail"))
        _        <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("employee"),
        )
        sent    <- invitationTo(groups, employee, team.id)
        stolen  <- refusal(groups.accept(stranger.id, sent.id))
        _       <- groups.accept(employee.id, sent.id)
        again   <- refusal(groups.accept(employee.id, sent.id))
        members <- groups.managed(owner.id).map(_.flatMap(_.members))
      yield
        assertEquals(
          stolen,
          Some("That invitation doesn't exist."),
        )
        assertEquals(
          again,
          Some("That invitation doesn't exist."),
        )
        assertEquals(members, List(named(employee)))

  test("a declined invitation is gone, never accepted, and may be sent again"):
    withStores("decline"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        team     <- groups.create(owner.id, GroupDetails("Retail"))
        _        <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("employee"),
        )
        sent     <- invitationTo(groups, employee, team.id)
        _        <- groups.decline(employee.id, sent.id)
        declined <- groups.managed(owner.id).map(_.head.invitees)
        held     <- groups.invitations(employee.id)
        late     <- refusal(groups.accept(employee.id, sent.id))
        _        <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("employee"),
        )
        again <- groups.managed(owner.id).map(_.head)
      yield
        assertEquals(declined, List.empty)
        assertEquals(held, List.empty)
        assertEquals(
          late,
          Some("That invitation doesn't exist."),
        )
        assertEquals(again.members, List.empty)
        assertEquals(again.invitees, List(named(employee)))

  test("leaving ends a membership, seen or addressed no more, until invited"):
    withStores("leave"): (groups, users) =>
      for
        owner  <- register(users, "manager")
        alice  <- register(users, "alice")
        bob    <- register(users, "bob")
        other  <- register(users, "other")
        team   <- groups.create(owner.id, GroupDetails("Retail"))
        _      <- enrol(groups, owner, team.id, alice)
        _      <- enrol(groups, owner, team.id, bob)
        before <- groups.grants.mayAddress(owner.id, Subject.User(bob.id))
        _      <- groups.remove(bob.id, team.id, Subject.User(bob.id))
        // Leaving a group one is not in changes nothing, and reads alike
        // whether the group exists or not.
        _ <- groups.remove(
          other.id,
          team.id,
          Subject.User(other.id),
        )
        _ <- groups.remove(other.id, 9999L, Subject.User(other.id))
        // A member takes nobody else out.
        barred <- refusal(groups.remove(
          alice.id,
          team.id,
          Subject.User(owner.id),
        ))
        joined  <- groups.memberships(bob.id)
        reached <- groups.grants.subjects.enclosing(bob.id)
        seen    <- groups.memberships(alice.id)
        after   <- groups.grants.mayAddress(owner.id, Subject.User(bob.id))
        _       <- groups.invite(owner.id, team.id, Invitee.User("bob"))
        view    <- groups.managed(owner.id).map(_.head)
      yield
        assertEquals((before, after), (true, false))
        assertEquals(
          barred,
          Some("That group doesn't exist."),
        )
        assertEquals(joined, List.empty)
        assertEquals(reached, List.empty)
        assertEquals(
          seen.flatMap(_.members),
          List(named(alice)),
        )
        assertEquals(view.members, List(named(alice)))
        assertEquals(view.invitees, List(named(bob)))

  test("an owner removes a member or an invitee, who may be invited again"):
    withStores("remove"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        invited  <- register(users, "invited")
        team     <- groups.create(owner.id, GroupDetails("Retail"))
        _        <- enrol(groups, owner, team.id, employee)
        _        <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("invited"),
        )
        _ <- groups.remove(
          owner.id,
          team.id,
          Subject.User(employee.id),
        )
        _ <- groups.remove(
          owner.id,
          team.id,
          Subject.User(invited.id),
        )
        removed <- groups.managed(owner.id).map(_.head)
        sent    <- groups.invitations(invited.id)
        _       <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("employee"),
        )
        again <- groups.managed(owner.id).map(_.head.invitees)
      yield
        assertEquals(removed.members, List.empty)
        assertEquals(removed.invitees, List.empty)
        assertEquals(sent, List.empty)
        assertEquals(again, List(named(employee)))

  test("a member's effective groups are all enclosing their own, and no other"):
    withStores("enclosing"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        stranger <- register(users, "stranger")
        employee <- register(users, "employee")
        dept     <- groups.create(owner.id, GroupDetails("Sales"))
        team     <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id)),
        )
        row <- groups.create(
          owner.id,
          GroupDetails("Front desk", List(team.id)),
        )
        _ <- groups.create(owner.id, GroupDetails("Chess club"))
        // Another owner's groups, which the walk must neither read nor reach.
        theirs <- groups.create(stranger.id, GroupDetails("Accounts"))
        _      <- groups.create(
          stranger.id,
          GroupDetails("Payroll", List(theirs.id)),
        )
        _     <- enrol(groups, owner, row.id, employee)
        mine  <- groups.grants.subjects.enclosing(employee.id)
        none  <- groups.grants.subjects.enclosing(stranger.id)
        named <- groups.names(mine :+ 999L)
      yield
        assertEquals(
          mine,
          List(dept.id, team.id, row.id).sorted,
        )
        assertEquals(none, List.empty)
        assertEquals(
          named,
          Map(
            dept.id -> "Sales",
            team.id -> "Retail",
            row.id  -> "Front desk",
          ),
        )

  test("a membership of a group that no longer exists reaches nothing"):
    TestDb
      .open("groups-orphan")
      .use: db =>
        val groups = GroupStore(TestDb.tables, db)
        val users  = UserStore(TestDb.tables, db)
        for
          owner    <- register(users, "manager")
          employee <- register(users, "employee")
          team     <- groups.create(owner.id, GroupDetails("Retail"))
          _        <- enrol(groups, owner, team.id, employee)
          // Deleted behind the store's back, leaving a dangling membership.
          _ <- db.run(TestDb.tables.groups.filter(_.id === team.id).delete)
          reached <- groups.grants.subjects.enclosing(employee.id)
        yield assertEquals(reached, List.empty)

  test("a member sees the group they joined, its enclosure, and its members"):
    withStores("memberships"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        employee <- register(users, "employee")
        upper    <- register(users, "upper")
        company  <- groups.create(owner.id, GroupDetails("Company"))
        dept     <- groups.create(
          owner.id,
          GroupDetails("Sales", List(company.id)),
        )
        team <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id)),
        )
        _     <- groups.create(owner.id, GroupDetails("Chess club"))
        _     <- enrol(groups, owner, team.id, employee)
        _     <- enrol(groups, owner, dept.id, upper)
        _     <- groups.join(owner.id, company.id)
        mine  <- groups.memberships(employee.id)
        above <- groups.memberships(upper.id)
      yield
        // Only the group joined: they cannot leave an enclosing group.
        assertEquals(mine.map(_.group), List(team))
        assertEquals(
          mine.map(_.enclosing.map(_.name)),
          List(List("Company", "Sales")),
        )
        // Neither a member group's members nor an enclosing group's, though
        // a member group itself is a member.
        assertEquals(
          mine.flatMap(_.members.map(_.subject)),
          List(Subject.User(employee.id)),
        )
        assertEquals(
          above.flatMap(_.members),
          List(
            named(upper),
            NamedSubject(Subject.Group(team.id), Some("Retail")),
          ),
        )

  test("the members of a group see its owner and one another"):
    withStores("fellows"): (groups, users) =>
      for
        owner   <- register(users, "manager")
        alice   <- register(users, "alice")
        bob     <- register(users, "bob")
        invitee <- register(users, "invitee")
        asker   <- register(users, "asker")
        outside <- register(users, "outsider")
        team    <- groups.create(owner.id, GroupDetails("Retail"))
        other   <- groups.create(owner.id, GroupDetails("Chess club"))
        _       <- groups.setPublic(owner.id, team.id, public = true)
        _       <- enrol(groups, owner, team.id, alice)
        _       <- enrol(groups, owner, team.id, bob)
        _       <- enrol(groups, owner, other.id, outside)
        _       <- groups.invite(
          owner.id,
          team.id,
          Invitee.User(invitee.username),
        )
        _       <- groups.request(asker.id, team.id)
        seen    <- groups.memberships(alice.id)
        mirror  <- groups.memberships(bob.id)
        pending <- groups.memberships(invitee.id)
      yield
        assertEquals(seen.map(_.group.id), List(team.id))
        assertEquals(
          seen.map(_.owners),
          List(List(NamedSubject(
            Subject.User(owner.id),
            Some(owner.username),
          ))),
        )
        // Members only: neither the invitee nor the asker has joined, and
        // the member of another group is none of theirs.
        assertEquals(
          seen.flatMap(_.members),
          List(named(alice), named(bob)),
        )
        assertEquals(mirror, seen)
        assertEquals(pending, List.empty)

  test("a user may address themselves, their groups and their members, once"):
    withStores("addressable"): (groups, users) =>
      for
        owner    <- register(users, "manager")
        member   <- register(users, "member")
        invited  <- register(users, "invited")
        stranger <- register(users, "stranger")
        other    <- register(users, "other")
        dept     <- groups.create(owner.id, GroupDetails("Sales"))
        team     <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id)),
        )
        theirs <- groups.create(other.id, GroupDetails("Chess club"))
        _      <- enrol(groups, owner, team.id, member)
        _      <- groups.invite(
          owner.id,
          team.id,
          Invitee.User("invited"),
        )
        _ <- enrol(groups, other, theirs.id, stranger)
        // An owner in their own group is listed once.
        _      <- groups.join(owner.id, team.id)
        listed <- groups.grants.addressable(owner.id)
        candidates = List(
          Subject.User(owner.id),
          Subject.User(member.id),
          Subject.User(invited.id),
          Subject.User(stranger.id),
          Subject.Group(dept.id),
          Subject.Group(team.id),
          Subject.Group(theirs.id),
        )
        answers <- candidates.traverse(groups.grants.mayAddress(owner.id, _))
      yield
        assertEquals(
          listed,
          List(
            Subject.User(owner.id),
            Subject.Group(dept.id),
            Subject.Group(team.id),
            Subject.User(member.id),
          ),
        )
        // Whether a user may address someone agrees with the list.
        assertEquals(
          candidates.zip(answers).toMap,
          Map(
            Subject.User(owner.id)    -> true,
            Subject.User(member.id)   -> true,
            Subject.User(invited.id)  -> false,
            Subject.User(stranger.id) -> false,
            Subject.Group(dept.id)    -> true,
            Subject.Group(team.id)    -> true,
            Subject.Group(theirs.id)  -> false,
          ),
        )
        assertEquals(
          candidates.filter(listed.contains),
          candidates.zip(answers).collect { case (subject, true) => subject },
        )
