package com.alecdorrington.hecate
package server

import cats.effect.{IO, Resource}
import com.alecdorrington.hecate.model.{Action, ResourceKind, Role}
import java.util.UUID
import slick.dbio.DBIO
import slick.jdbc.H2Profile
import slick.jdbc.H2Profile.api.*

/** What may be done to a report: an action of its kind's own among them. */
enum ReportAction extends Action.Named[ReportAction] derives Action.Names:
  case Read, Publish

/** A throwaway in-memory H2 database standing in for the host's. */
final class TestDb(val underlying: Database) extends Transactor:

  override def run[X](action: DBIO[X]): IO[X] =
    IO.fromFuture(IO(underlying.run(action)))

object TestDb:

  val tables: AuthTables = AuthTables(H2Profile)

  /** The documents the tests grant over, of a standard kind. */
  val Document: ResourceKind[Action.Standard] =
    ResourceKind.standard("document")

  /** The books the tests grant over, of a standard kind. */
  val Book: ResourceKind[Action.Standard] = ResourceKind.standard("book")

  /** The folders the tests grant over, of a standard kind. */
  val Folder: ResourceKind[Action.Standard] = ResourceKind.standard("folder")

  /** The notes the tests grant over, of a standard kind. */
  val Note: ResourceKind[Action.Standard] = ResourceKind.standard("note")

  /** Planets, a kind no store of the tests registers. */
  val Planet: ResourceKind[Action.Standard] = ResourceKind.standard("planet")

  /** A role no kind of the tests accepts. */
  val admin: Role = Role("admin")

  /** One who sees an essay and passes that on, but changes nothing. */
  val sharer: Role = Role("sharer")

  /** One who changes an essay and passes on seeing and changing it. */
  val curator: Role = Role("curator")

  /**
    * Essays, whose roles share some actions without owning: a viewer sees one,
    * a sharer also shares seeing it, an editor changes it, a curator also
    * shares seeing and changing it, and an owner does anything.
    */
  val Essay: ResourceKind[Action.Standard] = ResourceKind.of("essay")(
    Role.Viewer.means(Action.View),
    sharer.means(Action.View, Action.Share(Action.View)),
    Role.Editor.means(Action.View, Action.Edit),
    curator.means(
      Action.View,
      Action.Edit,
      Action.Share(Action.View),
      Action.Share(Action.Edit),
    ),
    Role.Owner.owning(Action.View, Action.Edit, Action.Delete),
  )

  /** One who reads a report and publishes it. */
  val publisher: Role = Role("publisher")

  /**
    * Reports, whose actions are their own: a viewer reads one, a publisher also
    * publishes it, and an owner does both and shares them.
    */
  val Report: ResourceKind[ReportAction] = ResourceKind.of("report")(
    Role.Viewer.means(ReportAction.Read),
    publisher.means(
      ReportAction.Read,
      ReportAction.Publish,
    ),
    Role.Owner.owning(ReportAction.values*),
  )

  /** Vaults, whose only role owns them, so that no link may grant one. */
  val Vault: ResourceKind[Action.Standard] = ResourceKind.of("vault")(
    Role.Owner.owning(Action.View, Action.Edit, Action.Delete),
  )

  /** The host's kinds of resource the tests grant over. */
  val kinds: Seq[ResourceKind[?]] = Seq(
    Document,
    Book,
    Folder,
    Note,
    Essay,
    Report,
    Vault,
  )

  /**
    * The role of a kind whose actions are exactly those given, so that a test
    * may name what someone may do by role; `None` for no actions, and a role
    * named by the actions' codes if no role matches.
    */
  def roleOf[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      actions: Set[Action[A]],
    )
    : Option[Role] = Option.when(actions.nonEmpty)(
    kind
      .roles
      .collectFirst { case (role, `actions`) => role }
      .getOrElse(Role(actions.map(_.code).toList.sorted.mkString(","))),
  )

  /** As [[roleOf]], for actions known to be some. */
  def role[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      actions: Set[Action[A]],
    )
    : Role = roleOf(kind, actions).getOrElse(Role("none"))

  /** The grants of a database, over the tests' kinds of resource too. */
  def grantStore(db: Transactor): GrantStore = GrantStore(tables, db, kinds)

  /** The groups of a database, sharing grants over the tests' kinds. */
  def groupStore(db: Transactor): GroupStore =
    GroupStore(tables, db, grantStore(db))

  /** Opens a fresh database with the tables created. */
  def open(name: String): Resource[IO, TestDb] = Resource
    .make(IO(TestDb(Database.forURL(
      s"jdbc:h2:mem:$name-${ UUID.randomUUID };DB_CLOSE_DELAY=-1",
      driver = "org.h2.Driver",
    ))))(db => IO(db.underlying.close()))
    .evalTap(_.run(tables.createIfNotExists))

  def users(name: String): Resource[IO, UserStore] =
    open(name).map(UserStore(tables, _))

  def groups(name: String): Resource[IO, (GroupStore, UserStore)] = open(name)
    .map(db => (groupStore(db), UserStore(tables, db)))
