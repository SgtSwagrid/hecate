package com.alecdorrington.hecate
package server

import cats.effect.IO
import cats.effect.std.Console
import cats.syntax.all.*
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, Grant, InviteLink, LinkTarget, Resource, ResourceKind,
  Role, Subject, User,
}
import slick.dbio.DBIO

/**
  * A service that lets those who may share a resource see and change who holds
  * it, and manage its invite link. Whoever may share any of its actions
  * ([[Action.Share]]) sees its grants and link; they may grant a role whose
  * every action they may share ([[ResourceKind.mayGrant]]), and withdraw or
  * replace a grant only of a role they could have granted, and the same goes
  * for the role its link grants. A resource is never left without an owner
  * ([[ResourceKind.owns]]), no link lets anyone share, and only a subject the
  * sharer may address ([[GrantStore.mayAddress]]) is granted anything. A
  * resource may be of any kind (`Resource[?]`): one of a kind the grants do not
  * register is missing. An account ([[Resource.user]]) is shared with users
  * alone, never a group, as each of its members would manage it; its owners
  * release it by making its user its owner and withdrawing their own grants. An
  * account has no invite link, as following one would let anyone manage it:
  * making one is refused as if the account were missing. Every change locks the
  * resource's row first, through `resources`, so that two owners giving up
  * ownership at once cannot each see the other still owning it.
  *
  * @param links
  *   The store of invite links.
  *
  * @param groups
  *   The store of groups, whose grants ([[GroupStore.grants]]) this resolves
  *   access through.
  *
  * @param db
  *   The database the stores use.
  *
  * @param resources
  *   The lookup of a resource's name that locks its row until the transaction
  *   ends, yielding `None` for a missing resource, as for [[LinkService]].
  *
  * @param access
  *   The host's own resolution of the actions a user may take over a resource,
  *   for each kind it derives them for, at most one per kind and each of a kind
  *   the grants register. Any other kind is decided by the stored grants alone
  *   ([[GrantStore.actions]]).
  *
  * @param report
  *   The handler of failures whose detail must not reach the client.
  *
  * @param affected
  *   The hook told whom each committed change concerns (see [[Affected]]).
  */
final class SharingService
  (
    links: LinkStore,
    groups: GroupStore,
    db: Transactor,
    resources: Resource[?] => DBIO[Option[String]],
    access: Seq[SharingService.Access[?]] = Seq.empty,
    report: Throwable => IO[Unit] = error => Console[IO].printStackTrace(error),
    affected: Affected => IO[Unit] = _ => IO.unit,
  ):

  // The grants groups are managed by, so that every check agrees on whom a
  // user acts as, the system included.
  private val grants = groups.grants

  private val failures = Failures(report)

  require(
    access.map(_.kind.name).distinct.size == access.size,
    "Two resolutions of access are given for one kind of resource.",
  )

  access
    .map(_.kind)
    .find(kind => !grants.kind(kind.name).contains(kind))
    .foreach(kind =>
      throw IllegalArgumentException(
        s"Access is resolved for resources of kind `${ kind.name }`, which " +
          "the grants do not register.",
      ),
    )

  /**
    * Lists the grants over a resource the user may share.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @return
    *   An answer with the grants, or a refusal.
    */
  def list(user: User, resource: Resource[?]): Answer[List[Grant]] =
    sharing(user, resource)(_ => grants.over(resource))

  /**
    * Grants a subject exactly the given role over a resource the user may
    * share, replacing whatever they held.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @param subject
    *   The user or group to grant the role to.
    *
    * @param role
    *   The role to grant.
    *
    * @return
    *   An answer with nothing, or a refusal.
    */
  def grant
    (
      user: User,
      resource: Resource[?],
      subject: Subject,
      role: Role,
    )
    : Answer[Unit] = checked(
    // A group managing an account would make each of its members a manager,
    // and the system each operator, the account's own user perhaps among them.
    Option.when(
      ResourceKind.User.of(resource).nonEmpty &&
      (subject match
        case Subject.User(_) => false
        case _               => true),
    )(AuthRefusal.SubjectMissing),
  )(sharing(user, resource)(held =>
    refused(
      !held.mayGrant(role),
      AuthRefusal.MayNotShare(resource.kind),
    ) >>
      grants
        .mayAddress(user.id, subject)
        .flatMap(addressable =>
          if addressable then change(held, subject, Some(role))
          else IO.raiseError(AuthProblem(AuthRefusal.SubjectMissing)),
        ),
  ))

  /**
    * Withdraws a subject's grant over a resource the user may share, of a role
    * they could have granted, or their own grant, which anyone may give up. It
    * asks nothing of the subject, so that a sharer may remove whoever followed
    * the invite link.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @param subject
    *   The user or group to withdraw the grant from.
    *
    * @return
    *   An answer with nothing, or a refusal.
    */
  def revoke
    (
      user: User,
      resource: Resource[?],
      subject: Subject,
    )
    : Answer[Unit] = sharing(user, resource)(held =>
    change(
      held,
      subject,
      None,
      stepsDown = subject == Subject.User(user.id),
    ),
  )

  /**
    * Reads the invite link of a resource the user may share.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @return
    *   An answer with the link, if any, or a refusal.
    */
  def link(user: User, resource: Resource[?]): Answer[Option[InviteLink]] =
    sharing(user, resource)(_ => db.run(links.over(resource)))

  /**
    * Gives a resource the user may share an invite link granting the given
    * role, or makes its link grant it, if they could grant both that role and
    * any its link granted before.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @param role
    *   The role the link grants, which must let nobody share.
    *
    * @return
    *   An answer with the link, or a refusal.
    */
  def setLink
    (
      user: User,
      resource: Resource[?],
      role: Role,
    )
    : Answer[InviteLink] = checked(
    SharingService.unlinkable(resource),
  )(sharing(user, resource)(held =>
    refused(
      SharingService.lets(held.kind, role),
      AuthRefusal.SharingByLink,
    ) >> refused(
      !held.mayGrant(role),
      AuthRefusal.MayNotShare(resource.kind),
    ) >> relinking(held)(_ =>
      links
        .ensure(
          user.id,
          LinkTarget.Sharing(resource, role),
        )
        .map(InviteLink(_, role)),
    ),
  ))

  /**
    * Replaces the invite link of a resource the user may share with a new code,
    * ending the old, and granting the same role, or if it had none the kind's
    * least role that lets nobody share, if they could grant that role. A kind
    * whose every role shares has no link to give
    * ([[AuthRefusal.SharingByLink]]).
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @return
    *   An answer with the new link, or a refusal.
    */
  def relink(user: User, resource: Resource[?]): Answer[InviteLink] = checked(
    SharingService.unlinkable(resource),
  )(sharing(user, resource)(held =>
    relinking(held)(before =>
      for
        role <- required(
          before
            .orElse(SharingService.linkable(held.kind))
            .filterNot(SharingService.lets(held.kind, _)),
          AuthRefusal.SharingByLink,
        )
        _ <- refuseUnless(
          held.mayGrant(role),
          AuthRefusal.MayNotShare(resource.kind),
        )
        code <- links.renew(
          user.id,
          LinkTarget.Sharing(resource, role),
        )
      yield InviteLink(code, role),
    ),
  ))

  /**
    * Turns off the invite link of a resource the user may share, if they could
    * grant the role it grants.
    *
    * @param user
    *   The signed-in user.
    *
    * @param resource
    *   The resource.
    *
    * @return
    *   An answer with nothing, or a refusal.
    */
  def unlink(user: User, resource: Resource[?]): Answer[Unit] =
    sharing(user, resource)(held =>
      relinking(held)(_ =>
        // The role only completes the key, as a link is found by its resource.
        links.delete(LinkTarget.Sharing(resource, Role.Viewer)),
      ),
    )

  /**
    * Runs an action if the user may share any of a resource's actions, given
    * the resource as they hold it. To anyone who may do nothing to it, or if
    * its kind is not registered, it is missing.
    */
  private def sharing[X]
    (user: User, resource: Resource[?])
    (action: SharingService.Held[?] => IO[X])
    : Answer[X] = failures.attemptRefusable(
    heldBy(user, resource).flatMap:
      case Some(held) if held.shares           => action(held).map(Right(_))
      case Some(held) if held.actions.nonEmpty =>
        IO.pure(Left(AuthRefusal.MayNotShare(resource.kind)))
      case _ => IO.pure(Left(AuthRefusal.ResourceMissing(resource.kind))),
  )

  /**
    * The resource as the user holds it, by the host's own resolution for its
    * kind or else by the stored grants, or `None` if its kind is not
    * registered.
    */
  private def heldBy
    (user: User, resource: Resource[?])
    : IO[Option[SharingService.Held[?]]] = access
    .view
    .flatMap(derived(_, user, resource))
    .headOption
    .getOrElse(stored(user, resource))

  /** The resource as the host resolves it, if of the kind it resolves. */
  private def derived[A <: Action.Named[A]]
    (
      entry: SharingService.Access[A],
      user: User,
      resource: Resource[?],
    )
    : Option[IO[Option[SharingService.Held[?]]]] = entry
    .kind
    .of(resource)
    .map(own =>
      entry
        .actions(user, own.id)
        .map(actions => Some(SharingService.Held(entry.kind, own, actions))),
    )

  /** The resource as the stored grants resolve it, if its kind is registered. */
  private def stored[A <: Action.Named[A]]
    (user: User, resource: Resource[A])
    : IO[Option[SharingService.Held[?]]] = grants
    .kindOf(resource)
    .traverse(kind =>
      grants
        .actions(user.id, resource)
        .map(SharingService.Held(kind, resource, _)),
    )

  private def refused(refuse: Boolean, refusal: AuthRefusal): IO[Unit] = IO
    .raiseWhen(refuse)(AuthProblem(refusal))

  /**
    * Sets or withdraws a subject's role, unless the sharer could not have
    * granted the role it replaces, or it would leave the resource without an
    * owner. Whom the grants reached before is read under the lock, and only
    * when the change takes an action from someone.
    */
  private def change[A <: Action.Named[A]]
    (
      sharer: SharingService.Held[A],
      subject: Subject,
      role: Option[Role],
      stepsDown: Boolean = false,
    )
    : IO[Unit] =
    val kind     = sharer.kind
    val resource = sharer.resource
    locking(resource)(
      for
        held <- grants.granted(resource)
        _    <- refuseUnless(
          stepsDown ||
          held
            .filter(_.subject == subject)
            .forall(before => sharer.mayGrant(before.role)),
          AuthRefusal.MayNotShare(kind.name),
        )
        _ <- refuseUnless(
          !SharingService.orphans(kind, held, subject, role),
          AuthRefusal.LastOwner(kind.name),
        )
        formerly <-
          if SharingService.takes(kind, held, subject, role) then
            grants.holding(resource)
          else DBIO.successful(Set.empty[Long])
        _ <- role.fold(grants.revoke(resource, subject))(granted =>
          grants.grant(Grant(resource, subject, granted)),
        )
        _ <- resource match
          case ResourceKind.User(account) => grants.liftUnlessManaged(account)
          case _                          => DBIO.unit
      yield formerly,
    ).flatMap(formerly => told(resource, formerly))

  /**
    * Changes a resource's invite link under its lock, given the role its link
    * grants now, if it has one.
    */
  private def relinking[X]
    (sharer: SharingService.Held[?])
    (change: Option[Role] => DBIO[X])
    : IO[X] = locking(sharer.resource)(
    links
      .over(sharer.resource)
      .map(_.map(_.role))
      .flatMap(before =>
        if before.forall(sharer.mayGrant) then change(before)
        else DBIO.failed(AuthProblem(AuthRefusal.MayNotShare(sharer.kind.name))),
      ),
  ).flatTap(_ => told(sharer.resource, Set.empty))

  /** Runs a change under the resource's row lock, refused if it is missing. */
  private def locking[X](resource: Resource[?])(change: DBIO[X]): IO[X] = db
    .run(links.atomically(
      resources(resource)
        .flatMap(required(
          _,
          AuthRefusal.ResourceMissing(resource.kind),
        ))
        .flatMap(_ => change),
    ))

  /**
    * Tells the host whom a committed change to a resource's grants concerns,
    * reporting any failure.
    */
  private def told
    (
      resource: Resource[?],
      formerly: Set[Long],
    )
    : IO[Unit] = groups
    .grantsChanged(resource, formerly)
    .flatMap(affected)
    .handleErrorWith(report)

object SharingService:

  /**
    * A host's own resolution of the actions users may take over the resources
    * of one kind, for a host that derives them from its own data besides the
    * stored grants (a document anyone in its project may see, say), so that a
    * resource its user may see is never reported to them as missing. It stands
    * in place of the stored grants for its kind, so it answers what they confer
    * too ([[GrantStore.actions]]).
    *
    * @tparam A
    *   The kind's enumeration of named actions.
    *
    * @param kind
    *   The kind of resource resolved.
    *
    * @param actions
    *   The resolution of every action a user may take over the resource of the
    *   kind with the given identifier, none if it is missing to them.
    */
  final case class Access[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      actions: (User, Long) => IO[Set[Action[A]]],
    )

  /**
    * A resource with its kind and the actions its sharer may take over it, all
    * of one type of action, so that code handling a resource of any kind may
    * check them against each other.
    */
  private final case class Held[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      resource: Resource[A],
      actions: Set[Action[A]],
    ):

    /** Whether the sharer may share any action at all. */
    def shares: Boolean = actions.exists(SharingService.shares)

    /** Whether the sharer may grant a role (see [[ResourceKind.mayGrant]]). */
    def mayGrant(role: Role): Boolean = kind.mayGrant(actions, role)

  /** The refusal of an invite link to a kind of resource that has none. */
  private def unlinkable(resource: Resource[?]): Option[AuthRefusal] = Option
    .when(ResourceKind.User.of(resource).nonEmpty)(AuthRefusal.ResourceMissing(
      resource.kind,
    ))

  /** Whether an action is sharing another, at one depth or any. */
  private def shares(action: Action[?]): Boolean = action match
    case Action.Share(_) | Action.ShareAll(_) => true
    case _: Action.Named[?]                   => false

  /** Whether a role over a resource of a kind lets its holder share. */
  private[server] def lets(kind: ResourceKind[?], role: Role): Boolean = kind
    .actionsOf(role)
    .exists(shares)

  /** The least role of a kind that lets nobody share, for a link to grant. */
  private def linkable(kind: ResourceKind[?]): Option[Role] = kind
    .roles
    .map(_._1)
    .find(!lets(kind, _))

  /** Whether the change takes from the subject an action it could take. */
  private[server] def takes[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      held: List[Grant],
      subject: Subject,
      role: Option[Role],
    )
    : Boolean =
    val after = role.fold(Set.empty[Action[A]])(kind.actionsOf)
    held
      .filter(_.subject == subject)
      .exists(before => !kind.actionsOf(before.role).forall(_.coveredBy(after)))

  /** Whether the change would leave the resource without an owner. */
  private[server] def orphans[A <: Action.Named[A]]
    (
      kind: ResourceKind[A],
      held: List[Grant],
      subject: Subject,
      role: Option[Role],
    )
    : Boolean =
    val after = held.filter(_.subject != subject).map(_.role) ++ role
    !after.exists(role => kind.owns(kind.actionsOf(role)))
