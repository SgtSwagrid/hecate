package com.alecdorrington.hecate
package server

import cats.effect.{IO, Resource}
import com.alecdorrington.hecate.model.{Action, ResourceKind, Role}
import java.util.UUID
import slick.dbio.DBIO
import slick.jdbc.H2Profile
import slick.jdbc.H2Profile.api.*

/** A throwaway in-memory H2 database standing in for the host's. */
final class TestDb(val underlying: Database) extends Transactor:

  override def run[X](action: DBIO[X]): IO[X] =
    IO.fromFuture(IO(underlying.run(action)))

object TestDb:

  val tables: AuthTables = AuthTables(H2Profile)

  /** The host's kinds of resource the tests grant over, each standard. */
  lazy val kinds: Seq[ResourceKind] = Seq("document", "book", "folder", "note")
    .map(ResourceKind.standard(_)) :+ essays

  /** One who sees an essay and passes that on, but changes nothing. */
  val sharer: Role = Role("sharer")

  /** One who changes an essay and passes on seeing and changing it. */
  val curator: Role = Role("curator")

  /**
    * Essays, whose roles share some actions without owning: a viewer sees one,
    * a sharer also shares seeing it, an editor changes it, a curator also
    * shares seeing and changing it, and an owner does anything.
    */
  lazy val essays: ResourceKind =
    val standard = ResourceKind.standard("essay")
    ResourceKind(
      "essay",
      List(
        Role.Viewer -> Set(Action.View),
        sharer      -> Set(Action.View, Action.Share(Action.View)),
        Role.Editor -> Set(Action.View, Action.Edit),
        curator     -> Set(
          Action.View,
          Action.Edit,
          Action.Share(Action.View),
          Action.Share(Action.Edit),
        ),
        Role.Owner -> standard.actionsOf(Role.Owner),
      ),
    )

  /**
    * The role of a kind whose actions are exactly those given, so that a test
    * may name what someone may do by role; `None` for no actions, and a role
    * named by the actions' codes if no role matches.
    */
  def roleOf(kind: String, actions: Set[Action]): Option[Role] = Option.when(
    actions.nonEmpty,
  )(
    (ResourceKind.Group +: ResourceKind.User +: kinds)
      .find(_.name == kind)
      .flatMap(_.roles.collectFirst { case (role, `actions`) => role })
      .getOrElse(Role(actions.map(_.code).toList.sorted.mkString(","))),
  )

  /** As [[roleOf]], for actions known to be some. */
  def role(kind: String, actions: Set[Action]): Role = roleOf(kind, actions)
    .getOrElse(Role("none"))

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
