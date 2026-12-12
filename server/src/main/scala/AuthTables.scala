package com.alecdorrington.hecate
package server

import com.alecdorrington.hecate.model.{
  Grant, Group, LinkTarget, Resource, Role, Subject, User,
}
import java.util.Locale
import slick.jdbc.{
  H2Profile, JdbcCapabilities, JdbcProfile, MySQLProfile, PostgresProfile,
}
import slick.jdbc.meta.MTable

/**
  * A definition of the tables this library stores its data in, against the
  * host's JDBC profile. Create one instance and share it between the stores.
  *
  * No table declares a composite primary key or a foreign key: the stores
  * maintain uniqueness themselves, under the row locks described on
  * [[GroupStore]]. Indexes are created with their table, and so only once (see
  * [[createIfNotExists]]).
  *
  * @param profile
  *   The Slick profile of the host's database.
  *
  * @param prefix
  *   The prefix of every table name. It goes into the SQL identifiers, so it
  *   must be a constant of the host's choosing, never request data.
  */
final class AuthTables
  (
    val profile: JdbcProfile,
    prefix: String = "",
  ):

  import profile.api.*

  /** A table of users, with the columns of [[UserRow]]. */
  final class Users(tag: Tag) extends Table[UserRow](tag, s"${ prefix }users"):

    def id           = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def username     = column[String]("username")
    def usernameKey  = column[String]("username_key", O.Unique)
    def passwordHash = column[Option[String]]("password_hash")
    def email        = column[Option[String]]("email")

    def byEmail = index(s"${ prefix }users_email", email)

    /** The key is written from the username, so it can never disagree. */
    override def * = (id, username, usernameKey, passwordHash, email).<>(
      (id, username, _, passwordHash, email) =>
        UserRow(id, username, passwordHash, email),
      row =>
        Some((
          row.id,
          row.username,
          Username.key(row.username),
          row.passwordHash,
          row.email,
        )),
    )

  /** A table of sign-in sessions, with the columns of [[SessionRow]]. */
  final class Sessions
    (tag: Tag)
    extends Table[SessionRow](tag, s"${ prefix }sessions"):

    def tokenHash = column[String]("token_hash", O.PrimaryKey)
    def userId    = column[Long]("user_id")
    def expiresAt = column[Long]("expires_at")

    def byUser = index(s"${ prefix }sessions_user", userId)

    def byExpiry = index(s"${ prefix }sessions_expiry", expiresAt)

    override def * = (tokenHash, userId, expiresAt).mapTo[SessionRow]

  /** A table of user groups, with the columns of [[GroupRow]]. */
  final class Groups
    (tag: Tag)
    extends Table[GroupRow](tag, s"${ prefix }user_groups"):

    def id     = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def name   = column[String]("name")
    def public = column[Boolean]("public")

    def byPublic = index(s"${ prefix }user_groups_public", public)

    override def * = (id, name, public).mapTo[GroupRow]

  /**
    * A table of group memberships, with the columns of [[MemberRow]]: users and
    * groups alike, each named by its kind and identifier as a [[Subject]] is. A
    * group is inside another only as its member.
    */
  final class Members
    (tag: Tag)
    extends Table[MemberRow](tag, s"${ prefix }group_members"):

    def groupId    = column[Long]("group_id")
    def memberKind = column[String]("member_kind")
    def memberId   = column[Long]("member_id")

    def byGroup = index(
      s"${ prefix }group_members_group",
      (groupId, memberKind, memberId),
    )

    def byMember = index(
      s"${ prefix }group_members_member",
      (memberKind, memberId),
    )

    override def * = (groupId, memberKind, memberId).mapTo[MemberRow]

  /**
    * A table of invitations to join a group, with the columns of
    * [[InvitationRow]], for users and groups alike.
    */
  final class Invitations
    (tag: Tag)
    extends Table[InvitationRow](tag, s"${ prefix }group_invitations"):

    def id          = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def groupId     = column[Long]("group_id")
    def inviteeKind = column[String]("invitee_kind")
    def inviteeId   = column[Long]("invitee_id")
    def inviterId   = column[Long]("inviter_id")

    def byGroup = index(
      s"${ prefix }group_invitations_group",
      (groupId, inviteeKind, inviteeId),
    )

    def byInvitee = index(
      s"${ prefix }group_invitations_invitee",
      (inviteeKind, inviteeId),
    )

    override def * =
      (id, groupId, inviteeKind, inviteeId, inviterId).mapTo[InvitationRow]

  /** A table of requests to join a group, with the columns of [[RequestRow]]. */
  final class Requests
    (tag: Tag)
    extends Table[RequestRow](tag, s"${ prefix }group_requests"):

    def groupId = column[Long]("group_id")
    def userId  = column[Long]("user_id")

    def byGroup = index(
      s"${ prefix }group_requests_group",
      (groupId, userId),
    )

    def byUser = index(
      s"${ prefix }group_requests_user",
      userId,
    )

    override def * = (groupId, userId).mapTo[RequestRow]

  /** A table of invite links, with the columns of [[InviteLinkRow]]. */
  final class InviteLinks
    (tag: Tag)
    extends Table[InviteLinkRow](tag, s"${ prefix }invite_links"):

    def code         = column[String]("code", O.PrimaryKey)
    def creatorId    = column[Long]("creator_id")
    def groupId      = column[Option[Long]]("group_id")
    def resourceKind = column[Option[String]]("resource_kind")
    def resourceId   = column[Option[Long]]("resource_id")
    def role         = column[Option[String]]("role")

    def byGroup = index(
      s"${ prefix }invite_links_group",
      groupId,
    )

    def byResource = index(
      s"${ prefix }invite_links_resource",
      (resourceKind, resourceId),
    )

    def byCreator = index(
      s"${ prefix }invite_links_creator",
      creatorId,
    )

    override def * = (code, creatorId, groupId, resourceKind, resourceId, role)
      .mapTo[InviteLinkRow]

  /** A table of grants, with the columns of [[GrantRow]]. */
  final class Grants
    (tag: Tag)
    extends Table[GrantRow](tag, s"${ prefix }grants"):

    def id           = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def resourceKind = column[String]("resource_kind")
    def resourceId   = column[Long]("resource_id")
    def subjectKind  = column[String]("subject_kind")
    def subjectId    = column[Long]("subject_id")
    def role         = column[String]("role")

    def byResource = index(
      s"${ prefix }grants_resource",
      (resourceKind, resourceId),
    )

    def bySubject = index(
      s"${ prefix }grants_subject",
      (subjectKind, subjectId),
    )

    override def * = (
      id,
      resourceKind,
      resourceId,
      subjectKind,
      subjectId,
      role,
    ).mapTo[GrantRow]

  /** A table of unused recovery codes, with the columns of [[RecoveryCodeRow]]. */
  final class RecoveryCodes
    (tag: Tag)
    extends Table[RecoveryCodeRow](tag, s"${ prefix }recovery_codes"):

    def id       = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def userId   = column[Long]("user_id")
    def codeHash = column[String]("code_hash")

    def byUser = index(
      s"${ prefix }recovery_codes_user",
      userId,
    )

    override def * = (id, userId, codeHash).mapTo[RecoveryCodeRow]

  /** A table of links sent by email, with the columns of [[EmailLinkRow]]. */
  final class EmailLinks
    (tag: Tag)
    extends Table[EmailLinkRow](tag, s"${ prefix }email_links"):

    def tokenHash = column[String]("token_hash", O.PrimaryKey)
    def userId    = column[Long]("user_id")
    def purpose   = column[String]("purpose")
    def address   = column[String]("address")
    def sentAt    = column[Long]("sent_at")
    def expiresAt = column[Long]("expires_at")

    def byUser = index(s"${ prefix }email_links_user", userId)

    def byExpiry = index(
      s"${ prefix }email_links_expiry",
      expiresAt,
    )

    override def * = (tokenHash, userId, purpose, address, sentAt, expiresAt)
      .mapTo[EmailLinkRow]

  /**
    * A table of mails sent with links, kept for a day to limit how many are
    * sent (see [[UserStore.issueLink]]), with the columns of [[SentMailRow]].
    */
  final class SentMails
    (tag: Tag)
    extends Table[SentMailRow](tag, s"${ prefix }sent_mails"):

    def id      = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def userId  = column[Long]("user_id")
    def purpose = column[String]("purpose")
    def address = column[String]("address")
    def sentAt  = column[Long]("sent_at")

    def byUser = index(s"${ prefix }sent_mails_user", userId)

    def byAddress = index(
      s"${ prefix }sent_mails_address",
      address,
    )

    def bySent = index(s"${ prefix }sent_mails_sent", sentAt)

    override def * = (id, userId, purpose, address, sentAt).mapTo[SentMailRow]

  /**
    * A table of suspended accounts, with the columns of [[SuspensionRow]]: one
    * row for each, which nobody may sign in to while it stands.
    */
  final class Suspensions
    (tag: Tag)
    extends Table[SuspensionRow](tag, s"${ prefix }suspensions"):

    def userId = column[Long]("user_id", O.PrimaryKey)

    override def * = userId.<>(
      SuspensionRow.apply,
      row => Some(row.userId),
    )

  /**
    * A table of passwords someone other than their user set, with the columns
    * of [[PasswordSetRow]], kept once replaced so that the user always sees who
    * set their password. One not yet replaced must be before its user signs in.
    */
  final class PasswordsSet
    (tag: Tag)
    extends Table[PasswordSetRow](tag, s"${ prefix }passwords_set"):

    def id         = column[Long]("id", O.PrimaryKey, O.AutoInc)
    def userId     = column[Long]("user_id")
    def setterId   = column[Long]("setter_id")
    def setAt      = column[Long]("set_at")
    def replacedAt = column[Option[Long]]("replaced_at")

    def byUser = index(s"${ prefix }passwords_set_user", userId)

    override def * =
      (id, userId, setterId, setAt, replacedAt).mapTo[PasswordSetRow]

  /** The table of users. */
  val users = TableQuery[Users]

  /** The table of sign-in sessions. */
  val sessions = TableQuery[Sessions]

  /** The table of user groups. */
  val groups = TableQuery[Groups]

  /** The table of group memberships. */
  val members = TableQuery[Members]

  /** The table of group invitations. */
  val invitations = TableQuery[Invitations]

  /** The table of requests to join a group. */
  val requests = TableQuery[Requests]

  /** The table of invite links. */
  val inviteLinks = TableQuery[InviteLinks]

  /** The table of grants. */
  val grants = TableQuery[Grants]

  /** The table of unused recovery codes. */
  val recoveryCodes = TableQuery[RecoveryCodes]

  /** The table of links sent by email. */
  val emailLinks = TableQuery[EmailLinks]

  /** The table of mails sent with links. */
  val sentMails = TableQuery[SentMails]

  /** The table of suspended accounts. */
  val suspensions = TableQuery[Suspensions]

  /** The table of passwords someone other than their user set. */
  val passwordsSet = TableQuery[PasswordsSet]

  private val lockable = profile
    .capabilities
    .contains(JdbcCapabilities.forUpdate)

  /**
    * Locks the rows a query reads until the transaction ends, where the
    * database can. Always lock through this, never `forUpdate`: SQLite refuses
    * `FOR UPDATE`, and admits only one writer anyway.
    */
  private[server] def locked[E, U](query: Query[E, U, Seq]): Query[E, U, Seq] =
    if lockable then query.forUpdate else query

  /**
    * Reads one user's row, locking it until the transaction ends, where the
    * database can.
    *
    * @param id
    *   The user's identifier.
    *
    * @return
    *   An action reading the user's row, if they exist.
    */
  def lockUser(id: Long): DBIO[Option[UserRow]] =
    locked(users.filter(_.id === id)).result.headOption

  /**
    * Creates each of this library's tables the database lacks, with its
    * indexes, then brings the tables of earlier versions to the current shape;
    * safe on every startup.
    *
    * Missing tables are found in the database's metadata, as
    * `CREATE TABLE IF NOT EXISTS` guards only the table, and Slick's separate
    * index statements would fail on a second startup.
    *
    * Each upgrade recognises the shape it changes in that metadata, or in the
    * rows, and does nothing to a table already changed, so that it runs once
    * and may be run again:
    *
    *   - Grants named their holder by `principal_kind` and `principal_id`, with
    *     the kind `person` for a user: the columns are renamed `subject_kind`
    *     and `subject_id`, their index `grants_subject`, and the kind rewritten
    *     `user`.
    *   - Memberships and invitations named a user alone, by `user_id`, and
    *     groups' were kept apart, in `group_member_groups` and
    *     `group_group_invitations`: each table is made again with a member's or
    *     invitee's kind, and every row carried into it, users' invitations
    *     keeping their identifiers.
    *   - Groups nested inside another, by the `parent_id` of [[Groups]], are
    *     made members of it instead, and the column dropped.
    */
  def createIfNotExists: DBIO[Unit] = tablesHere
    .flatMap: held =>
      val names = held.map(_.name.name.toLowerCase(Locale.ROOT)).toSet
      DBIO.seq(createMissing(names)*)
    .andThen(DBIO.seq(
      renameSubjects,
      rebuildMembers,
      rebuildInvitations,
      carryNestingOver,
      renameRoles,
      ownAccounts,
    ))

  /**
    * Renames the grants' `principal_kind` and `principal_id` columns, if they
    * have them, and their index, and rewrites the kind `person` as `user`. Each
    * step checks for itself, as a database may commit each change of a table's
    * shape at once, and stop between them.
    */
  private def renameSubjects: DBIO[Unit] =
    val table                            = grants.baseTableRow.tableName
    val index                            = s"${ prefix }grants_subject"
    def rename(from: String, to: String) = columnsOf(table).flatMap(held =>
      if held(from) then renameColumn(table, from, to).map(_ => ())
      else DBIO.unit,
    )
    for
      _    <- rename("principal_kind", "subject_kind")
      _    <- rename("principal_id", "subject_id")
      held <- indexesOf(table)
      _    <-
        if held(s"${ prefix }grants_principal".toLowerCase(Locale.ROOT)) then
          DBIO.seq(
            dropIndex(table, s"${ prefix }grants_principal"),
            if held(index.toLowerCase(Locale.ROOT)) then DBIO.unit
            else
              createIndex(
                table,
                index,
                "subject_kind",
                "subject_id",
              ),
          )
        else DBIO.unit
      _ <- grants
        .filter(_.subjectKind === "person")
        .map(_.subjectKind)
        .update(Subject.userKind)
    yield ()

  /**
    * Renames the `access` column of the grants and invite links, if they have
    * one, to `role`, and rewrites the levels stored there as the roles that
    * replace them: `view` as `viewer`, `edit` as `editor` and `own` as `owner`.
    * Each step checks for itself, so that an interrupted upgrade finishes; no
    * role may be named as a level was (see [[GrantStore]]), so that this never
    * rewrites one.
    */
  private def renameRoles: DBIO[Unit] =
    def rename(table: String) = columnsOf(table).flatMap(held =>
      if held("access") then renameColumn(table, "access", "role").map(_ => ())
      else DBIO.unit,
    )
    val renamed = AuthTables.formerLevels.toSeq
    for
      _ <- rename(grants.baseTableRow.tableName)
      _ <- rename(inviteLinks.baseTableRow.tableName)
      _ <- DBIO.sequence(renamed.map((level, role) =>
        grants.filter(_.role === level).map(_.role).update(role.name),
      ))
      _ <- DBIO.sequence(renamed.map((level, role) =>
        inviteLinks.filter(_.role === level).map(_.role).update(Some(role.name)),
      ))
    yield ()

  /**
    * Makes each user nobody holds anything over the owner of their own account,
    * as every user registered before accounts were owned is: nobody held a
    * grant over their account, as nobody managed it. An account anyone holds a
    * grant over is left as it is, so that running this again gives no managed
    * user their account back.
    */
  private def ownAccounts: DBIO[Unit] =
    val unowned = users
      .filterNot(user =>
        grants
          .filter(grant =>
            grant.resourceKind === Resource.userKind &&
            grant.resourceId === user.id,
          )
          .exists,
      )
      .map(_.id)
    unowned
      .result
      .flatMap(ids =>
        (grants ++= ids.map(id =>
          GrantRow.of(Grant(
            Resource.user(id),
            Subject.User(id),
            Role.Owner,
          )),
        )).unit,
      )

  /**
    * Makes the memberships table again with its members' kinds, if it names
    * users alone, and carries every membership over into it, groups' too.
    */
  private def rebuildMembers: DBIO[Unit] =
    def carry(rows: Seq[(Long, Long)], kind: String) =
      for
        stored <- members
          .map(row => (row.groupId, row.memberKind, row.memberId))
          .result
        fresh = rows
          .distinct
          .map((group, member) => (group, kind, member))
          .filterNot(stored.contains)
        _ <- members ++= fresh.map(MemberRow.apply.tupled)
      yield ()
    for
      _ <- rebuild(
        members,
        "user_id",
        Seq(
          "group_members_group",
          "group_members_user",
        ),
        earlier =>
          sql"SELECT #${ q("group_id") }, #${ q("user_id") } FROM #${ q(
              earlier,
            ) }".as[(Long, Long)].flatMap(carry(_, Subject.userKind)),
      )
      _ <- carryFrom(
        s"${ prefix }group_member_groups",
        earlier =>
          sql"SELECT #${ q("group_id") }, #${ q("member_id") } FROM #${ q(
              earlier,
            ) }".as[(Long, Long)].flatMap(carry(_, Subject.groupKind)),
      )
    yield ()

  /**
    * Makes the invitations table again with its invitees' kinds, if it names
    * users alone, and carries every invitation over into it, groups' too, in
    * the order they were sent. Users' invitations keep their identifiers.
    */
  private def rebuildInvitations: DBIO[Unit] =
    // Users' invitations keep their identifiers, which hosts and clients may
    // hold; groups' were never released, and are numbered after them.
    def carry
      (
        rows: Seq[(Long, Long, Long, Long)],
        kind: String,
        keep: Boolean,
      ) =
      for
        stored <- invitations
          .map(row => (row.groupId, row.inviteeKind, row.inviteeId))
          .result
        fresh = rows
          .filterNot((_, group, invitee, _) =>
            stored.contains((group, kind, invitee)),
          )
          .distinctBy((_, group, invitee, _) => (group, invitee))
          .map((id, group, invitee, inviter) =>
            InvitationRow(
              if keep then id else 0,
              group,
              kind,
              invitee,
              inviter,
            ),
          )
        _ <-
          if keep then
            invitations.forceInsertAll(fresh) >>
              restartIdentity(invitations.baseTableRow.tableName)
          else invitations ++= fresh
      yield ()
    def sent(earlier: String, invitee: String) = sql"SELECT #${ q(
        "id",
      ) }, #${ q("group_id") }, #${ q(invitee) }, #${ q(
        "inviter_id",
      ) } FROM #${ q(earlier) } ORDER BY #${ q("id") }".as[
      (Long, Long, Long, Long),
    ]
    for
      _ <- rebuild(
        invitations,
        "user_id",
        Seq(
          "group_invitations_group",
          "group_invitations_user",
        ),
        earlier =>
          sent(earlier, "user_id").flatMap(carry(_, Subject.userKind, true)),
      )
      _ <- carryFrom(
        s"${ prefix }group_group_invitations",
        earlier =>
          sent(earlier, "invitee_id").flatMap(
            carry(_, Subject.groupKind, false),
          ),
      )
    yield ()

  /**
    * Moves a table's generated `id` past the largest stored, after rows were
    * written with their own: Postgres and H2 would hand those out again, while
    * MySQL and SQLite move past them themselves.
    */
  private def restartIdentity(table: String): DBIO[Unit] = sql"SELECT MAX(#${ q(
      "id",
    ) }) FROM #${ q(table) }"
    .as[Option[Long]]
    .head
    .flatMap(largest =>
      val next = largest.getOrElse(0L) + 1
      profile match
        case _: PostgresProfile =>
          val quoted = q(table).replace("'", "''")
          sql"SELECT setval(pg_get_serial_sequence('#$quoted', 'id'), #$next, false)"
            .as[Long]
            .map(_ => ())
        case _: H2Profile => sqlu"ALTER TABLE #${ q(table) } ALTER COLUMN #${ q(
              "id",
            ) } RESTART WITH #$next".map(_ => ())
        case _ => DBIO.unit,
    )

  /**
    * Makes a table again if it still has a column of its earlier shape: its
    * earlier indexes are dropped, as their names may be wanted again, and it is
    * set aside under another name, the table made anew, and its rows carried
    * over before it is dropped. Each step is recognised again, so that a
    * database committing each change of shape at once may stop between them and
    * lose nothing.
    *
    * @param earlierIndexes
    *   The earlier shape's index names, without the prefix.
    */
  private def rebuild
    (
      table: TableQuery[? <: Table[?]],
      earlierColumn: String,
      earlierIndexes: Seq[String],
      copy: String => DBIO[Unit],
    )
    : DBIO[Unit] =
    val name    = table.baseTableRow.tableName
    val earlier = s"${ name }_earlier"
    for
      held <- columnsOf(name)
      _    <-
        if !held(earlierColumn) then DBIO.unit
        else
          for
            indexes <- indexesOf(name)
            _       <- DBIO.seq(
              earlierIndexes
                .map(index => s"$prefix$index")
                .filter(index => indexes(index.toLowerCase(Locale.ROOT)))
                .map(dropIndex(name, _))*,
            )
            _ <- sqlu"ALTER TABLE #${ q(name) } RENAME TO #${ q(earlier) }"
          yield ()
      now <- columnsOf(name)
      _   <- if now.isEmpty then table.schema.create else DBIO.unit
      _   <- carryFrom(earlier, copy)
    yield ()

  /** Carries a table's rows over by `copy`, if the table exists, then drops it. */
  private def carryFrom
    (
      earlier: String,
      copy: String => DBIO[Unit],
    ) = columnsOf(earlier).flatMap(held =>
    if held.isEmpty then DBIO.unit
    else (copy(earlier) >> sqlu"DROP TABLE #${ q(earlier) }").transactionally,
  )

  /**
    * Makes every group still nested by `parent_id` a member of its parent,
    * unless it is one already, then drops the column and its index.
    */
  private def carryNestingOver: DBIO[Unit] =
    val table = groups.baseTableRow.tableName
    columnsOf(table).flatMap(held =>
      if !held("parent_id") then DBIO.unit
      else
        for
          pairs <- sql"SELECT #${ q("parent_id") }, #${ q("id") } FROM #${ q(
              table,
            ) } WHERE #${ q("parent_id") } IS NOT NULL".as[(Long, Long)]
          stored <- members
            .filter(_.memberKind === Subject.groupKind)
            .map(row => (row.groupId, row.memberId))
            .result
          fresh = pairs.distinct.filterNot(stored.contains)
          _ <- members ++= fresh.map((parent, group) =>
            MemberRow(parent, Subject.groupKind, group),
          )
          indexes <- indexesOf(table)
          _       <-
            val index = s"${ prefix }user_groups_parent"
            if indexes(index.toLowerCase(Locale.ROOT)) then
              dropIndex(table, index)
            else DBIO.successful(0)
          _ <- sqlu"ALTER TABLE #${ q(table) } DROP COLUMN #${ q("parent_id") }"
        yield (),
    )

  /**
    * The tables of the connection's own catalog and schema, so that a table of
    * the same name elsewhere in the database is never mistaken for one of ours.
    */
  private def tablesHere: DBIO[Vector[MTable]] =
    for
      (catalog, schema) <- SimpleDBIO(context =>
        (
          Option(context.connection.getCatalog),
          Option(context.connection.getSchema),
        ),
      )
      found <- MTable.getTables
    yield found.filter(meta =>
      catalog.forall(c => meta.name.catalog.forall(_.equalsIgnoreCase(c))) &&
      schema.forall(s => meta.name.schema.forall(_.equalsIgnoreCase(s))),
    )

  /** The lower-case names of a table's columns, or none if it is missing. */
  private def columnsOf(table: String): DBIO[Set[String]] = tablesHere.flatMap(
    found =>
      found.find(_.name.name.equalsIgnoreCase(table)) match
        case Some(meta) =>
          meta.getColumns.map(_.map(_.name.toLowerCase(Locale.ROOT)).toSet)
        case None => DBIO.successful(Set.empty),
  )

  /** The lower-case names of a table's indexes, or none if it is missing. */
  private def indexesOf(table: String): DBIO[Set[String]] = tablesHere.flatMap(
    found =>
      found.find(_.name.name.equalsIgnoreCase(table)) match
        case Some(meta) => meta
            .getIndexInfo()
            .map(_.flatMap(_.indexName).map(_.toLowerCase(Locale.ROOT)).toSet)
        case None => DBIO.successful(Set.empty),
  )

  private def q(identifier: String): String =
    profile.quoteIdentifier(identifier)

  private def renameColumn(table: String, from: String, to: String) =
    sqlu"ALTER TABLE #${ q(table) } RENAME COLUMN #${ q(from) } TO #${ q(to) }"

  // MySQL names the table an index belongs to; the others name the index alone.
  private def dropIndex(table: String, index: String) = profile match
    case _: MySQLProfile => sqlu"DROP INDEX #${ q(index) } ON #${ q(table) }"
    case _               => sqlu"DROP INDEX #${ q(index) }"

  private def createIndex
    (
      table: String,
      index: String,
      columns: String*,
    ) =
    val listed = columns.map(q).mkString(", ")
    sqlu"CREATE INDEX #${ q(index) } ON #${ q(table) } (#$listed)"

  /**
    * Creates the tables not among the given lower-case names. Case is folded by
    * `Locale.ROOT`, so that a Turkish locale does not lower `I` to `ı`.
    */
  private def createMissing(held: Set[String]): Seq[DBIO[Unit]] = tables
    .filterNot(table =>
      held(table.baseTableRow.tableName.toLowerCase(Locale.ROOT)),
    )
    .map(_.schema.create)

  private def tables: Seq[TableQuery[? <: Table[?]]] = Seq(
    users,
    sessions,
    groups,
    members,
    invitations,
    requests,
    inviteLinks,
    grants,
    recoveryCodes,
    emailLinks,
    sentMails,
    suspensions,
    passwordsSet,
  )

/**
  * A stored user, registered or a guest.
  *
  * @param id
  *   The identifier, assigned by the database.
  *
  * @param username
  *   The name the user signs in with, unique whatever its letter case, as
  *   [[Username.key]] folds it.
  *
  * @param passwordHash
  *   The password's hash as [[Passwords]] makes it, or `None` for a guest.
  *
  * @param email
  *   The confirmed email address, as [[EmailAddress.normalise]] writes it, or
  *   `None`. Several users may share one.
  */
final case class UserRow
  (
    id: Long,
    username: String,
    passwordHash: Option[String],
    email: Option[String],
  ):

  /** The user this row stores, without the password hash. */
  def toUser: User = User(id, username, passwordHash.isEmpty)

/**
  * A stored sign-in session.
  *
  * @param tokenHash
  *   The session token's hash as [[Digest]] makes it; the token itself is never
  *   stored.
  *
  * @param userId
  *   The identifier of the signed-in user.
  *
  * @param expiresAt
  *   The time the session stops being accepted, in milliseconds since the
  *   epoch, enforced however long the browser keeps the cookie.
  */
final case class SessionRow
  (
    tokenHash: String,
    userId: Long,
    expiresAt: Long,
  )

/**
  * A stored user group.
  *
  * @param id
  *   The identifier, assigned by the database.
  *
  * @param name
  *   The display name.
  *
  * @param public
  *   Whether everyone can find the group and ask to join it.
  */
final case class GroupRow
  (
    id: Long,
    name: String,
    public: Boolean = false,
  ):

  /** The group this row stores. */
  def toGroup: Group = Group(id, name, public)

/**
  * A stored membership of a group, at most one per member per group: of a user,
  * or of a group whose members belong to it through it.
  *
  * @param groupId
  *   The identifier of the group.
  *
  * @param memberKind
  *   The stored kind of the member, [[Subject.userKind]] or
  *   [[Subject.groupKind]].
  *
  * @param memberId
  *   The identifier of the member.
  */
final case class MemberRow
  (
    groupId: Long,
    memberKind: String,
    memberId: Long,
  ):

  /** The member, or `None` for a kind this version does not know. */
  def member: Option[Subject] = Subject.of(memberKind, memberId)

object MemberRow:

  /**
    * Makes the row storing a membership.
    *
    * @param group
    *   The identifier of the group.
    *
    * @param member
    *   The member.
    *
    * @return
    *   The row.
    */
  def of(group: Long, member: Subject): MemberRow =
    MemberRow(group, member.kind, member.id)

/**
  * A stored pending invitation to a group, at most one per invitee per group,
  * deleted once accepted or declined.
  *
  * @param id
  *   The identifier, assigned by the database.
  *
  * @param groupId
  *   The identifier of the group.
  *
  * @param inviteeKind
  *   The stored kind of the invitee, [[Subject.userKind]] or
  *   [[Subject.groupKind]].
  *
  * @param inviteeId
  *   The identifier of the invitee.
  *
  * @param inviterId
  *   The identifier of the user who sent the invitation.
  */
final case class InvitationRow
  (
    id: Long,
    groupId: Long,
    inviteeKind: String,
    inviteeId: Long,
    inviterId: Long,
  ):

  /** The invitee, or `None` for a kind this version does not know. */
  def invitee: Option[Subject] = Subject.of(inviteeKind, inviteeId)

/**
  * A stored pending request to join a group, at most one per user per group,
  * deleted once admitted, declined or withdrawn.
  *
  * @param groupId
  *   The identifier of the group.
  *
  * @param userId
  *   The identifier of the user asking.
  */
final case class RequestRow(groupId: Long, userId: Long)

/**
  * A stored invite link, leading to either a group or a resource: one kind's
  * columns are filled and the other's empty.
  *
  * @param code
  *   The code in lower case (see [[InviteCode]]), stored unhashed so that its
  *   owners can copy the link again.
  *
  * @param creatorId
  *   The identifier of the user who made the link.
  *
  * @param groupId
  *   The identifier of the group the link leads to, if any.
  *
  * @param resourceKind
  *   The kind of the resource the link leads to, if any.
  *
  * @param resourceId
  *   The identifier of the resource among those of its kind, if any.
  *
  * @param role
  *   The name of the role following the link grants (see [[Role.name]]), if it
  *   leads to a resource.
  */
final case class InviteLinkRow
  (
    code: String,
    creatorId: Long,
    groupId: Option[Long],
    resourceKind: Option[String],
    resourceId: Option[Long],
    role: Option[String],
  ):

  /**
    * The place this link leads, or `None` if the row names nothing this version
    * can read, so that the link fails closed.
    */
  def target: Option[LinkTarget] = groupId
    .map(LinkTarget.Joining(_))
    .orElse(
      for
        kind <- resourceKind
        id   <- resourceId
        name <- role
      yield LinkTarget.Sharing(Resource.of(kind, id), Role(name)),
    )

object InviteLinkRow:

  /**
    * Flattens a link into the row it is stored as.
    *
    * @param code
    *   The link's code, in lower case.
    *
    * @param creatorId
    *   The identifier of the user who made the link.
    *
    * @param target
    *   The place the link leads.
    *
    * @return
    *   A row storing the link.
    */
  def of
    (
      code: String,
      creatorId: Long,
      target: LinkTarget,
    )
    : InviteLinkRow = target match
    case LinkTarget.Joining(groupId) => InviteLinkRow(
        code,
        creatorId,
        Some(groupId),
        None,
        None,
        None,
      )
    case LinkTarget.Sharing(resource, role) => InviteLinkRow(
        code,
        creatorId,
        None,
        Some(resource.kind),
        Some(resource.id),
        Some(role.name),
      )

/**
  * A stored unused recovery code, deleted once used, or when its user generates
  * a new set.
  *
  * @param id
  *   The identifier, assigned by the database.
  *
  * @param userId
  *   The identifier of the user the code regains.
  *
  * @param codeHash
  *   The code's hash, as [[RecoveryCode.hash]] makes it.
  */
final case class RecoveryCodeRow(id: Long, userId: Long, codeHash: String)

/**
  * A stored link sent by email, deleted once used, and with its user's other
  * links whenever their password or address changes.
  *
  * @param tokenHash
  *   The hash of the link's secret, as [[Digest]] makes it.
  *
  * @param userId
  *   The identifier of the user the link was sent to.
  *
  * @param purpose
  *   The stored code of what the link does (see [[EmailPurpose.code]]).
  *
  * @param address
  *   The address the link was sent to; for a confirmation, the address it
  *   confirms.
  *
  * @param sentAt
  *   The time the link was sent, in milliseconds since the epoch.
  *
  * @param expiresAt
  *   The time the link stops working, in milliseconds since the epoch.
  */
final case class EmailLinkRow
  (
    tokenHash: String,
    userId: Long,
    purpose: String,
    address: String,
    sentAt: Long,
    expiresAt: Long,
  )

/**
  * A stored record of a mail sent, or tried, with a link.
  *
  * @param id
  *   The identifier, assigned by the database.
  *
  * @param userId
  *   The identifier of the user the link was for.
  *
  * @param purpose
  *   The stored code of what the link did (see [[EmailPurpose.code]]).
  *
  * @param address
  *   The address the mail was sent to.
  *
  * @param sentAt
  *   The time it was sent, in milliseconds since the epoch.
  */
final case class SentMailRow
  (
    id: Long,
    userId: Long,
    purpose: String,
    address: String,
    sentAt: Long,
  )

/**
  * A stored suspension of an account, deleted when it is lifted, when nobody
  * manages the account any more, or with the account.
  *
  * @param userId
  *   The identifier of the suspended account's user.
  */
final case class SuspensionRow(userId: Long)

/**
  * A stored password someone other than its user set, kept once the user
  * replaces it with one of their own.
  *
  * @param id
  *   The identifier of the setting.
  *
  * @param userId
  *   The identifier of the account's user.
  *
  * @param setterId
  *   The identifier of the user who set it.
  *
  * @param setAt
  *   The time it was set, in milliseconds since the epoch.
  *
  * @param replacedAt
  *   The time its user replaced it, in milliseconds since the epoch, if they
  *   have.
  */
final case class PasswordSetRow
  (
    id: Long,
    userId: Long,
    setterId: Long,
    setAt: Long,
    replacedAt: Option[Long],
  )

/**
  * A kind of link sent by email.
  *
  * @param code
  *   The code it is stored under, spelled out so that renaming a case never
  *   changes what a stored row means.
  */
enum EmailPurpose(val code: String):

  /** A link resetting a forgotten password, sent to the confirmed address. */
  case Reset extends EmailPurpose("reset")

  /** A link confirming a new address, sent to that address. */
  case Confirm extends EmailPurpose("confirm")

/**
  * A stored grant. At most one exists per subject per resource, maintained by
  * [[GrantStore]].
  *
  * @param id
  *   The row's identifier, assigned by the database; a grant is identified by
  *   its resource and subject.
  *
  * @param resourceKind
  *   The kind of the resource, as the host names it.
  *
  * @param resourceId
  *   The identifier of the resource among those of its kind.
  *
  * @param subjectKind
  *   The stored name of the kind of subject (see [[Subject.kind]]).
  *
  * @param subjectId
  *   The identifier of the user or group.
  *
  * @param role
  *   The name of the role granted (see [[Role.name]]).
  */
final case class GrantRow
  (
    id: Long,
    resourceKind: String,
    resourceId: Long,
    subjectKind: String,
    subjectId: Long,
    role: String,
  ):

  /**
    * The grant this row stores, or `None` if it names a subject kind this
    * version does not know, so that the row confers nothing. A role the
    * resource's kind does not accept confers nothing either, but is read.
    */
  def toGrant: Option[Grant] = Subject
    .of(subjectKind, subjectId)
    .map(Grant(
      Resource.of(resourceKind, resourceId),
      _,
      Role(role),
    ))

object GrantRow:

  /**
    * Flattens a grant into the row it is stored as.
    *
    * @param grant
    *   The grant to flatten.
    *
    * @return
    *   A row awaiting its identifier.
    */
  def of(grant: Grant): GrantRow = GrantRow(
    0,
    grant.resource.kind,
    grant.resource.id,
    grant.subject.kind,
    grant.subject.id,
    grant.role.name,
  )

object AuthTables:

  /**
    * The levels of access grants and links stored before roles replaced them,
    * each with the role that replaces it. No role may take one of their names.
    */
  private[server] val formerLevels: Map[String, Role] = Map(
    "view" -> Role.Viewer,
    "edit" -> Role.Editor,
    "own"  -> Role.Owner,
  )
