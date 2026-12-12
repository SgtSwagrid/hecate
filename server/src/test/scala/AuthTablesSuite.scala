package com.alecdorrington.hecate
package server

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

  test("groups nested by earlier versions become members of their parents"):
    import TestDb.tables.profile.api.*
    val tables                          = TestDb.tables
    def nest(group: Long, parent: Long) = tables
      .groups
      .filter(_.id === group)
      .map(_.parentId)
      .update(Some(parent))
    TestDb
      .open("schema-nested")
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
          // As an earlier version stored them, one carried over already.
          _ <- db.run(DBIO.seq(
            nest(dept, company),
            nest(team, dept),
            tables.memberGroups += MemberGroupRow(dept, team),
          ))
          _      <- db.run(tables.createIfNotExists)
          _      <- db.run(tables.createIfNotExists)
          stored <- db.run(tables.memberGroups.result)
          left   <- db.run(tables.groups.map(_.parentId).result)
        yield
          assertEquals(
            stored.toSet,
            Set(
              MemberGroupRow(company, dept),
              MemberGroupRow(dept, team),
            ),
          )
          assertEquals(stored.size, 2)
          assertEquals(left, Seq(None, None, None))

  test("grants of earlier versions name their holders as subjects"):
    import TestDb.tables.profile.api.*
    val tables                           = TestDb.tables
    val name                             = tables.grants.baseTableRow.tableName
    def rename(from: String, to: String) =
      sqlu"""ALTER TABLE "#$name" RENAME COLUMN "#$from" TO "#$to""""
    TestDb
      .open("schema-subjects")
      .use: db =>
        for
          // As an earlier version stored them.
          _ <- db.run(DBIO.seq(
            rename("subject_kind", "principal_kind"),
            rename("subject_id", "principal_id"),
            sqlu"""INSERT INTO "#$name" ("resource_kind", "resource_id", "principal_kind", "principal_id", "access") VALUES ('document', 1, 'person', 7, 'own'), ('document', 1, 'group', 3, 'view')""",
          ))
          _      <- db.run(tables.createIfNotExists)
          _      <- db.run(tables.createIfNotExists)
          stored <- db.run(
            tables.grants.map(row => (row.subjectKind, row.subjectId)).result,
          )
        yield assertEquals(
          stored.toSet,
          Set(("user", 7L), ("group", 3L)),
        )

  /** Checked in the SQL, as every other suite runs on H2 and cannot notice. */
  test("rows are locked on H2, and read unlocked on SQLite, which has none"):
    assert(Written(H2Profile).lockedUser.contains("for update"))
    assert(!Written(SQLiteProfile).lockedUser.contains("for update"))
