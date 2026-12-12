package com.alecdorrington.hecate
package server

import Fixtures.{enrol, named, refusal, register}
import cats.effect.IO
import cats.syntax.all.*
import com.alecdorrington.hecate.i18n.Wording
import com.alecdorrington.hecate.model.{
  Access, Gated, Group, GroupDetails, Invitation, Invitee, InviteStatus,
  ManagedGroup, NamedSubject, Resource, Subject, User,
}
import munit.CatsEffectSuite

/** Tests of groups that are members of other groups. */
class MemberGroupsSuite extends CatsEffectSuite:

  private val english = Wording.english

  private def withStores
    (name: String)
    (check: (GroupStore, UserStore, TestDb) => IO[Unit])
    : IO[Unit] = TestDb
    .open(s"member-groups-$name")
    .use(db =>
      check(
        GroupStore(TestDb.tables, db),
        UserStore(TestDb.tables, db),
        db,
      ),
    )

  /** The groups among a group's members. */
  private def memberGroups(view: ManagedGroup): List[NamedSubject] = view
    .members
    .filter(_.subject.kind == Subject.groupKind)

  /** The invitation for one group to join another, as an answerer sees it. */
  private def invitationFor
    (
      groups: GroupStore,
      answerer: User,
      invitee: Long,
    )
    : IO[Invitation] = groups
    .invitations(answerer.id)
    .map(_.find(_.invitee.subject == Subject.Group(invitee)).get)

  test("a group joins another once its managers accept, and its members too"):
    withStores("accept"): (groups, users, _) =>
      for
        lead     <- register(users, "lead")
        captain  <- register(users, "captain")
        player   <- register(users, "player")
        stranger <- register(users, "stranger")
        research <- groups.create(lead.id, GroupDetails("Research"))
        crew     <- groups.create(captain.id, GroupDetails("Crew"))
        squad    <- groups.create(
          captain.id,
          GroupDetails("Squad", List(crew.id)),
        )
        _ <- enrol(groups, captain, squad.id, player)
        // The lead may name Crew only once they can see it, here as a member.
        hidden <- refusal(groups.invite(
          lead.id,
          research.id,
          Invitee.Group(crew.id),
        ))
        _     <- enrol(groups, captain, crew.id, lead)
        offer <- groups.invite(
          lead.id,
          research.id,
          Invitee.Group(crew.id),
        )
        again <- groups.invite(
          lead.id,
          research.id,
          Invitee.Group(crew.id),
        )
        before   <- groups.grants.subjects.enclosing(player.id)
        theirs   <- groups.invitations(captain.id)
        others   <- groups.invitations(stranger.id)
        waiting  <- groups.managed(lead.id)
        sent     <- invitationFor(groups, captain, crew.id)
        stolen   <- refusal(groups.accept(stranger.id, sent.id))
        _        <- groups.accept(captain.id, sent.id)
        after    <- groups.grants.subjects.enclosing(player.id)
        within   <- groups.grants.subjects.membersWithin(Seq(research.id))
        leads    <- groups.managed(lead.id)
        captains <- groups.managed(captain.id)
        left     <- groups.invitations(captain.id)
      yield
        assertEquals(hidden, Some(english.groupMissing))
        assertEquals(
          offer.result.status,
          InviteStatus.Invited,
        )
        assert(offer.invitation.isDefined)
        // Inviting a group invited already sends nothing more.
        assertEquals(
          again.result.status,
          InviteStatus.Invited,
        )
        assertEquals(again.invitation, None)
        assertEquals(before.toSet, Set(crew.id, squad.id))
        assertEquals(
          theirs.map(invitation => (invitation.group.id, invitation.inviter)),
          List((research.id, Gated.Shown(lead))),
        )
        assertEquals(others, Nil)
        assertEquals(
          waiting.find(_.group.id == research.id).map(_.invitees),
          Some(List(NamedSubject(Subject.Group(crew.id), Some("Crew")))),
        )
        assertEquals(
          stolen,
          Some(english.invitationMissing),
        )
        assertEquals(
          after.toSet,
          Set(crew.id, squad.id, research.id),
        )
        assert(
          within.contains(player.id),
          "a member of a group within the member group was not reached",
        )
        assertEquals(
          leads
            .find(_.group.id == research.id)
            .map(view => (view.members.map(_.subject), view.invitees)),
          Some((List(Subject.Group(crew.id)), Nil)),
        )
        assertEquals(
          captains.find(_.group.id == crew.id).map(_.memberOf.map(_.id)),
          Some(List(research.id)),
        )
        assertEquals(left, Nil)

  test("inviting a group one may change joins it at once, and only once"):
    withStores("join"): (groups, users, _) =>
      for
        owner  <- register(users, "owner")
        member <- register(users, "member")
        club   <- groups.create(owner.id, GroupDetails("Club"))
        choir  <- groups.create(owner.id, GroupDetails("Choir"))
        _      <- enrol(groups, owner, choir.id, member)
        first  <- groups.invite(
          owner.id,
          club.id,
          Invitee.Group(choir.id),
        )
        again <- groups.invite(
          owner.id,
          club.id,
          Invitee.Group(choir.id),
        )
        joined <- groups.grants.subjects.enclosing(member.id)
        shown  <- groups.memberships(member.id)
        views  <- groups.managed(owner.id)
      yield
        assertEquals(
          first.result.status,
          InviteStatus.Joined,
        )
        assertEquals(first.invitation, None)
        assertEquals(
          again.result.status,
          InviteStatus.Member,
        )
        assertEquals(joined.toSet, Set(club.id, choir.id))
        assertEquals(
          shown.find(_.group.id == choir.id).map(_.enclosing.map(_.name)),
          Some(List("Club")),
        )
        assertEquals(
          views.find(_.group.id == club.id).map(_.members.flatMap(_.name)),
          Some(List("Choir")),
        )

  test("a group may be a member of several groups, its members of each"):
    withStores("several"): (groups, users, _) =>
      for
        owner   <- register(users, "owner")
        member  <- register(users, "member")
        fellow  <- register(users, "fellow")
        company <- groups.create(owner.id, GroupDetails("Company"))
        dept    <- groups.create(
          owner.id,
          GroupDetails("Sales", List(company.id)),
        )
        club <- groups.create(owner.id, GroupDetails("Chess club"))
        team <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id, club.id)),
        )
        desk <- groups.create(
          owner.id,
          GroupDetails("Front desk", List(club.id)),
        )
        _        <- enrol(groups, owner, team.id, member)
        _        <- enrol(groups, owner, club.id, fellow)
        reached  <- groups.grants.subjects.enclosing(member.id)
        shown    <- groups.memberships(member.id)
        players  <- groups.grants.subjects.membersWithin(Seq(club.id))
        staff    <- groups.grants.subjects.membersWithin(Seq(company.id))
        offered  <- groups.joinable(fellow.id)
        managing <- groups.managed(owner.id)
      yield
        assertEquals(
          reached.toSet,
          Set(team.id, dept.id, club.id, company.id),
        )
        // Each group before those it encloses, the outermost first.
        assertEquals(
          shown.map(_.enclosing.map(_.name)),
          List(List("Company", "Sales", "Chess club")),
        )
        assertEquals(
          players.toSet,
          Set(member.id, fellow.id),
        )
        assertEquals(staff, List(member.id))
        // A member of the club sees the groups in it, and no group they are
        // in besides.
        assertEquals(
          offered.map(offer => (offer.group.name, offer.memberOf.map(_.name))),
          List(
            ("Front desk", List("Chess club")),
            ("Retail", List("Chess club")),
          ),
        )
        assertEquals(
          managing.find(_.group.id == team.id).map(_.memberOf.map(_.name)),
          Some(List("Chess club", "Sales")),
        )
        assertEquals(
          managing
            .find(_.group.id == club.id)
            .map(memberGroups(_).map(_.subject.id)),
          Some(List(desk.id, team.id)),
        )

  test("no group is ever within itself, directly or through other groups"):
    withStores("cycles"): (groups, users, _) =>
      for
        owner   <- register(users, "owner")
        captain <- register(users, "captain")
        outer   <- groups.create(owner.id, GroupDetails("Outer"))
        inner   <- groups.create(
          owner.id,
          GroupDetails("Inner", List(outer.id)),
        )
        loose  <- groups.create(owner.id, GroupDetails("Loose"))
        itself <- refusal(groups.invite(
          owner.id,
          outer.id,
          Invitee.Group(outer.id),
        ))
        direct <- refusal(groups.invite(
          owner.id,
          inner.id,
          Invitee.Group(outer.id),
        ))
        _ <- groups.invite(
          owner.id,
          loose.id,
          Invitee.Group(outer.id),
        )
        round <- refusal(groups.invite(
          owner.id,
          inner.id,
          Invitee.Group(loose.id),
        ))
        // An invitation sent while it would do no harm is refused once it
        // would, and stands.
        crew <- groups.create(captain.id, GroupDetails("Crew"))
        _    <- enrol(groups, captain, crew.id, owner)
        _    <- enrol(groups, owner, loose.id, captain)
        _    <- groups.invite(
          owner.id,
          inner.id,
          Invitee.Group(crew.id),
        )
        _ <- groups.invite(
          captain.id,
          crew.id,
          Invitee.Group(loose.id),
        )
        sent <- invitationFor(groups, captain, crew.id)
        _    <- groups
          .invitations(owner.id)
          .map(_.find(_.invitee.subject == Subject.Group(loose.id)).get)
          .flatMap(theirs => groups.accept(owner.id, theirs.id))
        late  <- refusal(groups.accept(captain.id, sent.id))
        stood <- groups.invitations(captain.id)
      yield
        List(itself, direct, round, late).foreach(refused =>
          assertEquals(
            refused,
            Some(english.groupInsideItself),
          ),
        )
        assertEquals(stood.map(_.id), List(sent.id))

  test("joins made at once never leave a group within itself"):
    withStores("race"): (groups, users, _) =>
      register(users, "owner").flatMap: owner =>
        (1 to 12)
          .toList
          .traverse_ : round =>
            for
              ring <- List("North", "East", "South", "West").traverse(name =>
                groups.create(
                  owner.id,
                  GroupDetails(s"$name $round"),
                ),
              )
              // Each group at once into the next, the last into the first: all
              // four together would close a ring.
              joined <- ring
                .zip(ring.tail :+ ring.head)
                .parTraverse((member, outer) =>
                  refusal(groups.invite(
                    owner.id,
                    outer.id,
                    Invitee.Group(member.id),
                  )),
                )
              views <- groups.managed(owner.id)
            yield
              val made = views
                .filter(view => ring.exists(_.id == view.group.id))
                .map(_.memberOf.size)
                .sum
              assertEquals(made, joined.count(_.isEmpty))
              assert(
                made < ring.size,
                "a ring of groups closed",
              )
              assert(
                joined.flatten.forall(_ == english.groupInsideItself),
                "a join failed for any other reason",
              )

  test("either group's managers may end a membership; deletion ends it too"):
    withStores("remove"): (groups, users, _) =>
      for
        lead     <- register(users, "lead")
        captain  <- register(users, "captain")
        stranger <- register(users, "stranger")
        research <- groups.create(lead.id, GroupDetails("Research"))
        design   <- groups.create(lead.id, GroupDetails("Design"))
        crew     <- groups.create(captain.id, GroupDetails("Crew"))
        _        <- enrol(groups, captain, crew.id, lead)
        _        <- groups.invite(
          lead.id,
          research.id,
          Invitee.Group(crew.id),
        )
        _ <- groups.invite(
          lead.id,
          design.id,
          Invitee.Group(crew.id),
        )
        sent    <- invitationFor(groups, captain, crew.id)
        _       <- groups.accept(captain.id, sent.id)
        refused <- refusal(groups.remove(
          stranger.id,
          research.id,
          Subject.Group(crew.id),
        ))
        absent <- refusal(groups.remove(
          stranger.id,
          9999L,
          Subject.Group(crew.id),
        ))
        // The captain takes Crew out of Research, and the lead withdraws Design's.
        _ <- groups.remove(
          captain.id,
          sent.group.id,
          Subject.Group(crew.id),
        )
        _ <- groups.remove(
          lead.id,
          design.id,
          Subject.Group(crew.id),
        )
        emptied <- groups.managed(lead.id)
        pending <- groups.invitations(captain.id)
        _       <- groups.invite(
          lead.id,
          research.id,
          Invitee.Group(crew.id),
        )
        _    <- groups.delete(lead.id, research.id)
        gone <- groups.invitations(captain.id)
      yield
        // Another's group reads exactly like one that does not exist.
        assertEquals(refused, Some(english.groupMissing))
        assertEquals(refused, absent)
        assertEquals(
          emptied.flatMap(group => group.members ++ group.invitees),
          Nil,
        )
        assertEquals(pending, Nil)
        assertEquals(gone, Nil)

  test("a deleted group's member groups join each group it was in, once"):
    withStores("lift"): (groups, users, _) =>
      for
        owner   <- register(users, "owner")
        member  <- register(users, "member")
        company <- groups.create(owner.id, GroupDetails("Company"))
        club    <- groups.create(owner.id, GroupDetails("Chess club"))
        dept    <- groups.create(
          owner.id,
          GroupDetails("Sales", List(company.id, club.id)),
        )
        // Retail is in the company already, apart from through its department.
        team <- groups.create(
          owner.id,
          GroupDetails("Retail", List(dept.id, company.id)),
        )
        desk <- groups.create(
          owner.id,
          GroupDetails("Front desk", List(dept.id)),
        )
        _       <- enrol(groups, owner, desk.id, member)
        _       <- groups.delete(owner.id, dept.id)
        views   <- groups.managed(owner.id)
        reached <- groups.grants.subjects.enclosing(member.id)
      yield
        assertEquals(
          views.map(view =>
            (view.group.name, memberGroups(view).flatMap(_.name)),
          ),
          List(
            ("Company", List("Front desk", "Retail")),
            ("Chess club", List("Front desk", "Retail")),
            ("Retail", Nil),
            ("Front desk", Nil),
          ),
        )
        assertEquals(
          reached.toSet,
          Set(desk.id, company.id, club.id),
        )

  test("a grant to a group reaches the members of its member groups"):
    withStores("grants"): (groups, users, db) =>
      for
        owner  <- register(users, "owner")
        member <- register(users, "member")
        club   <- groups.create(owner.id, GroupDetails("Club"))
        choir  <- groups.create(owner.id, GroupDetails("Choir"))
        _      <- enrol(groups, owner, choir.id, member)
        _      <- groups.invite(
          owner.id,
          club.id,
          Invitee.Group(choir.id),
        )
        grants = GrantStore(TestDb.tables, db)
        _ <- Fixtures.grant(grants, db)(
          Resource("book", 1),
          Subject.Group(club.id),
          Access.View,
        )
        holders <- grants.holders(Resource("book", 1))
      yield assert(
        holders.contains(member.id),
        "the grant missed a member",
      )
