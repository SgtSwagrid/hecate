package com.alecdorrington.hecate
package server

import com.alecdorrington.hecate.model.{Grant, Resource, Role, Subject}
import munit.CatsEffectSuite
import slick.jdbc.{H2Profile, JdbcProfile, SQLiteProfile}

final class AuthTablesSuite extends CatsEffectSuite:

  private final class Written(profile: JdbcProfile):

    private val tables = AuthTables(profile)

    import tables.profile.api.*

    val lockedUser: String = tables
      .locked(tables.users.filter(_.id === 1L))
      .result
      .statements
      .mkString

  test("the tables can be created again on a database that has them"):
    TestDb
      .open("schema-twice")
      .use(db => db.run(TestDb.tables.createIfNotExists))

  test("memberships, invitations and nesting of earlier versions carry over"):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    TestDb
      .open("schema-members")
      .use: db =>
        for
          ids <- db.run(
            tables.groups.returning(tables.groups.map(_.id)) ++= Seq(
              GroupRow(0, "Company"),
              GroupRow(0, "Sales"),
              GroupRow(0, "Retail"),
            ),
          )
          List(company, dept, team) = ids.toList: @unchecked
          // As version 0.6 stored them, Retail's nesting carried over already.
          _ <- db.run(DBIO.seq(
            earlierShape,
            sqlu"""INSERT INTO "group_members" VALUES (#$company, 7), (#$dept, 8)""",
            sqlu"""INSERT INTO "group_invitations" ("id", "group_id", "user_id", "inviter_id") VALUES (5, #$team, 9, 7)""",
            sqlu"""INSERT INTO "group_member_groups" VALUES (#$dept, #$team)""",
            sqlu"""INSERT INTO "group_group_invitations" ("group_id", "invitee_id", "inviter_id") VALUES (#$company, #$team, 7)""",
            sqlu"""UPDATE "user_groups" SET "parent_id" = #$company WHERE "id" = #$dept""",
            sqlu"""UPDATE "user_groups" SET "parent_id" = #$dept WHERE "id" = #$team""",
          ))
          _       <- db.run(tables.createIfNotExists)
          _       <- db.run(tables.createIfNotExists)
          members <- db.run(tables.members.result)
          invited <- db.run(
            tables
              .invitations
              .map(row =>
                (row.groupId, row.inviteeKind, row.inviteeId, row.inviterId),
              )
              .result,
          )
          ids <- db.run(
            tables.invitations.map(row => (row.inviteeKind, row.id)).result,
          )
          fresh <- db.run(
            tables.invitations.returning(tables.invitations.map(_.id)) +=
              InvitationRow(0, company, "user", 8, 7),
          )
          names   <- db.run(tableNames)
          columns <- db.run(columnsOf("user_groups"))
        yield
          assertEquals(
            members.toSet,
            Set(
              MemberRow(company, "user", 7),
              MemberRow(dept, "user", 8),
              MemberRow(dept, "group", team),
              MemberRow(company, "group", dept),
            ),
          )
          assertEquals(members.size, 4)
          assertEquals(
            invited.toSet,
            Set(
              (team, "user", 9L, 7L),
              (company, "group", team, 7L),
            ),
          )
          assertEquals(invited.size, 2)
          // A user's invitation keeps its identifier, and none is handed out
          // again.
          assertEquals(ids.toMap.get("user"), Some(5L))
          assert(ids.forall(_._2 < fresh), (ids, fresh))
          List(
            "group_member_groups",
            "group_group_invitations",
            "group_members_earlier",
            "group_invitations_earlier",
          ).foreach(name => assert(!names(name), name))
          assert(!columns("parent_id"), columns)

  test("a rebuild stopped once its table was set aside is finished"):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    TestDb
      .open("schema-members-halfway")
      .use: db =>
        for
          // Stopped after the earlier table was renamed, before it was made anew.
          _ <- db.run(DBIO.seq(
            sqlu"""DROP TABLE "group_members"""",
            sqlu"""CREATE TABLE "group_members_earlier" ("group_id" BIGINT NOT NULL, "user_id" BIGINT NOT NULL)""",
            sqlu"""INSERT INTO "group_members_earlier" VALUES (1, 7)""",
          ))
          _       <- db.run(tables.createIfNotExists)
          members <- db.run(tables.members.result)
          names   <- db.run(tableNames)
        yield
          assertEquals(members, Vector(MemberRow(1, "user", 7)))
          assert(!names("group_members_earlier"))

  /** Replaces the tables of groups' members with those of version 0.6. */
  private def earlierShape =
    import TestDb.tables.profile.api.*
    DBIO.seq(
      sqlu"""DROP TABLE "group_members"""",
      sqlu"""DROP TABLE "group_invitations"""",
      sqlu"""CREATE TABLE "group_members" ("group_id" BIGINT NOT NULL, "user_id" BIGINT NOT NULL)""",
      sqlu"""CREATE INDEX "group_members_group" ON "group_members" ("group_id", "user_id")""",
      sqlu"""CREATE INDEX "group_members_user" ON "group_members" ("user_id")""",
      sqlu"""CREATE TABLE "group_invitations" ("id" BIGINT AUTO_INCREMENT PRIMARY KEY, "group_id" BIGINT NOT NULL, "user_id" BIGINT NOT NULL, "inviter_id" BIGINT NOT NULL)""",
      sqlu"""CREATE INDEX "group_invitations_group" ON "group_invitations" ("group_id", "user_id")""",
      sqlu"""CREATE INDEX "group_invitations_user" ON "group_invitations" ("user_id")""",
      sqlu"""CREATE TABLE "group_member_groups" ("group_id" BIGINT NOT NULL, "member_id" BIGINT NOT NULL)""",
      sqlu"""CREATE INDEX "group_member_groups_group" ON "group_member_groups" ("group_id", "member_id")""",
      sqlu"""CREATE TABLE "group_group_invitations" ("id" BIGINT AUTO_INCREMENT PRIMARY KEY, "group_id" BIGINT NOT NULL, "invitee_id" BIGINT NOT NULL, "inviter_id" BIGINT NOT NULL)""",
      sqlu"""ALTER TABLE "user_groups" ADD COLUMN "parent_id" BIGINT""",
      sqlu"""CREATE INDEX "user_groups_parent" ON "user_groups" ("parent_id")""",
    )

  private def tableNames =
    import TestDb.tables.profile.api.*
    slick.jdbc.meta.MTable.getTables.map(_.map(_.name.name).toSet)

  private def columnsOf(table: String) =
    import TestDb.tables.profile.api.*
    slick
      .jdbc
      .meta
      .MTable
      .getTables(None, None, Some(table), None)
      .flatMap(found =>
        DBIO.sequence(found.map(_.getColumns)).map(_.flatten.map(_.name).toSet),
      )

  test("grants of earlier versions name their holders as subjects"):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    val name   = tables.grants.baseTableRow.tableName
    TestDb
      .open("schema-subjects")
      .use: db =>
        for
          // As an earlier version stored them.
          _ <- db.run(DBIO.seq(
            sqlu"""DROP INDEX "grants_subject"""",
            renamed(name, "subject_kind", "principal_kind"),
            renamed(name, "subject_id", "principal_id"),
            renamed(name, "role", "access"),
            sqlu"""CREATE INDEX "grants_principal" ON "#$name" ("principal_kind", "principal_id")""",
            sqlu"""INSERT INTO "#$name" ("resource_kind", "resource_id", "principal_kind", "principal_id", "access") VALUES ('document', 1, 'person', 7, 'own'), ('document', 1, 'group', 3, 'view')""",
          ))
          _      <- db.run(tables.createIfNotExists)
          _      <- db.run(tables.createIfNotExists)
          stored <- db.run(
            tables
              .grants
              .map(row => (row.subjectKind, row.subjectId, row.role))
              .result,
          )
          indexes <- db.run(indexesOf(name))
        yield
          assertEquals(
            stored.toSet,
            Set(
              ("user", 7L, "owner"),
              ("group", 3L, "viewer"),
            ),
          )
          assert(indexes("grants_subject"), indexes)
          assert(!indexes("grants_principal"), indexes)

  test("grants left halfway through being renamed are finished"):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    val name   = tables.grants.baseTableRow.tableName
    TestDb
      .open("schema-subjects-halfway")
      .use: db =>
        for
          // Stopped after the first of the two columns was renamed.
          _ <- db.run(DBIO.seq(
            renamed(name, "subject_id", "principal_id"),
            renamed(name, "role", "access"),
            sqlu"""INSERT INTO "#$name" ("resource_kind", "resource_id", "subject_kind", "principal_id", "access") VALUES ('document', 1, 'person', 7, 'own')""",
          ))
          _      <- db.run(tables.createIfNotExists)
          stored <- db.run(
            tables.grants.map(row => (row.subjectKind, row.subjectId)).result,
          )
        yield assertEquals(stored.toSet, Set(("user", 7L)))

  test(
    "levels of access of earlier versions become roles, if left halfway too",
  ):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    val grants = tables.grants.baseTableRow.tableName
    val links  = tables.inviteLinks.baseTableRow.tableName
    TestDb
      .open("schema-roles")
      .use: db =>
        for
          // The grants as an earlier version stored them, and the links
          // stopped after their column was renamed, before their levels were.
          _ <- db.run(DBIO.seq(
            renamed(grants, "role", "access"),
            sqlu"""INSERT INTO "#$grants" ("resource_kind", "resource_id", "subject_kind", "subject_id", "access") VALUES ('document', 1, 'user', 7, 'own'), ('document', 1, 'group', 3, 'edit'), ('book', 2, 'user', 7, 'view')""",
            sqlu"""INSERT INTO "#$links" ("code", "creator_id", "resource_kind", "resource_id", "role") VALUES ('a1b2c3', 7, 'document', 1, 'edit')""",
            sqlu"""INSERT INTO "#$links" ("code", "creator_id", "group_id") VALUES ('d4e5f6', 7, 3)""",
          ))
          _      <- db.run(tables.createIfNotExists)
          _      <- db.run(tables.createIfNotExists)
          stored <-
            db.run(tables.grants.map(row => (row.resourceId, row.role)).result)
          linked <- db.run(tables.inviteLinks.map(_.role).result)
          held   <- db.run(columnsOf(grants))
        yield
          assertEquals(
            stored.toSet,
            Set(
              (1L, "owner"),
              (1L, "editor"),
              (2L, "viewer"),
            ),
          )
          assertEquals(linked.toSet, Set(Some("editor"), None))
          assert(!held("access"), held)

  test("users of earlier versions own their accounts, unless managed"):
    import TestDb.tables.profile.api.*
    val tables = TestDb.tables
    TestDb
      .open("schema-owned-accounts")
      .use: db =>
        for
          // As an earlier version stored them: nobody owned their own account,
          // and a managed account was owned by its manager alone.
          ids <- db.run(
            tables.users.returning(tables.users.map(_.id)) ++= Seq(
              UserRow(0, "Ada", Some("hash"), None),
              UserRow(0, "Ben", Some("hash"), None),
              UserRow(0, "Cy", Some("hash"), None),
            ),
          )
          List(ada, ben, cy) = ids.toList: @unchecked
          // Whatever anyone holds over an account, it is left as it is.
          _ <- db.run(
            tables.grants += GrantRow.of(Grant(
              Resource.user(cy),
              Subject.User(ada),
              Role.Editor,
            )),
          )
          _ <- db.run(
            tables.grants += GrantRow.of(Grant(
              Resource.user(ben),
              Subject.User(ada),
              Role.Owner,
            )),
          )
          _      <- db.run(tables.createIfNotExists)
          _      <- db.run(tables.createIfNotExists)
          stored <- db.run(tables.grants.result)
        yield assertEquals(
          stored.flatMap(_.toGrant).toSet,
          Set(
            Grant(
              Resource.user(ada),
              Subject.User(ada),
              Role.Owner,
            ),
            Grant(
              Resource.user(ben),
              Subject.User(ada),
              Role.Owner,
            ),
            Grant(
              Resource.user(cy),
              Subject.User(ada),
              Role.Editor,
            ),
          ),
        )

  private def renamed(table: String, from: String, to: String) =
    import TestDb.tables.profile.api.*
    sqlu"""ALTER TABLE "#$table" RENAME COLUMN "#$from" TO "#$to""""

  private def indexesOf(table: String) =
    import TestDb.tables.profile.api.*
    slick
      .jdbc
      .meta
      .MTable
      .getTables(None, None, Some(table), None)
      .flatMap(found =>
        DBIO
          .sequence(found.map(_.getIndexInfo()))
          .map(_.flatten.flatMap(_.indexName).toSet),
      )

  /** Checked in the SQL, as every other suite runs on H2 and cannot notice. */
  test("rows are locked on H2, and read unlocked on SQLite, which has none"):
    assert(Written(H2Profile).lockedUser.contains("for update"))
    assert(!Written(SQLiteProfile).lockedUser.contains("for update"))
