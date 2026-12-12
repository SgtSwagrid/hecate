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
  * resource of a kind the grants do not register is missing. An account
  * ([[Resource.user]]) is shared with users alone, never a group, as each of
  * its members would manage it; its owners release it by making its user its
  * owner and withdrawing their own grants. An account has no invite link, as
  * following one would let anyone manage it: making one is refused as if the
  * account were missing. Every change locks the resource's row first, through
  * `resources`, so that two owners giving up ownership at once cannot each see
  * the other still owning it.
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
  *   The host's resolution of the actions a user may take over a resource, or
  *   `None` for stored grants alone ([[GrantStore.actions]]).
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
    resources: Resource => DBIO[Option[String]],
    access: Option[(User, Resource) => IO[Set[Action]]] = None,
    report: Throwable => IO[Unit] = error => Console[IO].printStackTrace(error),
    affected: Affected => IO[Unit] = _ => IO.unit,
  ):

  // The grants groups are managed by, so that every check agrees on whom a
  // user acts as, the system included.
  private val grants = groups.grants

  private val failures = Failures(report)

  private val actionsOf: (User, Resource) => IO[Set[Action]] =
    access.getOrElse((user, resource) => grants.actions(user.id, resource))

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
  def list(user: User, resource: Resource): Answer[List[Grant]] =
    sharing(user, resource)((_, _) => grants.over(resource))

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
      resource: Resource,
      subject: Subject,
      role: Role,
    )
    : Answer[Unit] = checked(
    // A group managing an account would make each of its members a manager,
    // and the system each operator, the account's own user perhaps among them.
    Option.when(
      resource.kind == Resource.userKind &&
      (subject match
        case Subject.User(_) => false
        case _               => true),
    )(AuthRefusal.SubjectMissing),
  )(sharing(user, resource)((kind, held) =>
    refused(
      !kind.mayGrant(held, role),
      AuthRefusal.MayNotShare(kind.name),
    ) >>
      grants
        .mayAddress(user.id, subject)
        .flatMap(addressable =>
          if addressable then change(kind, held, resource, subject, Some(role))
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
      resource: Resource,
      subject: Subject,
    )
    : Answer[Unit] = sharing(user, resource)((kind, held) =>
    change(
      kind,
      held,
      resource,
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
  def link(user: User, resource: Resource): Answer[Option[InviteLink]] =
    sharing(user, resource)((_, _) => db.run(links.over(resource)))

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
  def setLink(user: User, resource: Resource, role: Role): Answer[InviteLink] =
    checked(SharingService.unlinkable(resource))(sharing(user, resource)(
      (kind, held) =>
        refused(
          SharingService.lets(kind, role),
          AuthRefusal.SharingByLink,
        ) >> refused(
          !kind.mayGrant(held, role),
          AuthRefusal.MayNotShare(kind.name),
        ) >> relinking(kind, held, resource)(_ =>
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
    * least role that lets nobody share, if they could grant that role.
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
  def relink(user: User, resource: Resource): Answer[InviteLink] = checked(
    SharingService.unlinkable(resource),
  )(sharing(user, resource)((kind, held) =>
    relinking(kind, held, resource)(before =>
      val role = before
        .orElse(kind.roles.map(_._1).find(!SharingService.lets(kind, _)))
        .getOrElse(Role.Viewer)
      (if SharingService.lets(kind, role) then
         DBIO.failed(AuthProblem(AuthRefusal.SharingByLink))
       else if kind.mayGrant(held, role) then DBIO.unit
       else DBIO.failed(AuthProblem(AuthRefusal.MayNotShare(kind.name))))
      .andThen(
        links
          .renew(
            user.id,
            LinkTarget.Sharing(resource, role),
          )
          .map(InviteLink(_, role)),
      ),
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
  def unlink(user: User, resource: Resource): Answer[Unit] =
    sharing(user, resource)((kind, held) =>
      relinking(kind, held, resource)(_ =>
        links.delete(LinkTarget.Sharing(resource, Role.Viewer)),
      ),
    )

  /**
    * Runs an action if the user may share any of a resource's actions, given
    * its kind and the actions the user may take. To anyone who may do nothing
    * to it, or if its kind is not registered, it is missing.
    */
  private def sharing[X]
    (user: User, resource: Resource)
    (action: (ResourceKind, Set[Action]) => IO[X])
    : Answer[X] = failures.attemptRefusable(
    grants.kind(resource.kind) match
      case None => IO.pure(Left(AuthRefusal.ResourceMissing(resource.kind)))
      case Some(kind) => actionsOf(user, resource).flatMap(held =>
          if held.isEmpty then
            IO.pure(Left(AuthRefusal.ResourceMissing(resource.kind)))
          else if !held.exists(SharingService.shares) then
            IO.pure(Left(AuthRefusal.MayNotShare(resource.kind)))
          else action(kind, held).map(Right(_)),
        ),
  )

  private def refused(refuse: Boolean, refusal: AuthRefusal): IO[Unit] = IO
    .raiseWhen(refuse)(AuthProblem(refusal))

  /**
    * Sets or withdraws a subject's role, unless the sharer could not have
    * granted the role it replaces, or it would leave the resource without an
    * owner. Whom the grants reached before is read under the lock, and only
    * when the change takes an action from someone.
    */
  private def change
    (
      kind: ResourceKind,
      sharer: Set[Action],
      resource: Resource,
      subject: Subject,
      role: Option[Role],
      stepsDown: Boolean = false,
    )
    : IO[Unit] = locking(resource)(
    for
      held <- grants.granted(resource)
      _    <- refuseUnless(
        stepsDown ||
        held
          .filter(_.subject == subject)
          .forall(before => kind.mayGrant(sharer, before.role)),
        AuthRefusal.MayNotShare(kind.name),
      )
      _ <- refuseUnless(
        !SharingService.orphans(kind, held, subject, role),
        AuthRefusal.LastOwner(resource.kind),
      )
      formerly <-
        if SharingService.takes(kind, held, subject, role) then
          grants.holding(resource)
        else DBIO.successful(Set.empty[Long])
      _ <- role.fold(grants.revoke(resource, subject))(granted =>
        grants.grant(Grant(resource, subject, granted)),
      )
      _ <-
        if resource.kind == Resource.userKind then
          grants.liftUnlessManaged(resource.id)
        else DBIO.unit
    yield formerly,
  ).flatMap(formerly => told(resource, formerly))

  /**
    * Changes a resource's invite link under its lock, given the role its link
    * grants now, if it has one.
    */
  private def relinking[X]
    (
      kind: ResourceKind,
      sharer: Set[Action],
      resource: Resource,
    )
    (change: Option[Role] => DBIO[X])
    : IO[X] = locking(resource)(
    links
      .over(resource)
      .map(_.map(_.role))
      .flatMap(before =>
        if before.forall(kind.mayGrant(sharer, _)) then change(before)
        else DBIO.failed(AuthProblem(AuthRefusal.MayNotShare(kind.name))),
      ),
  ).flatTap(_ => told(resource, Set.empty))

  /** Runs a change under the resource's row lock, refused if it is missing. */
  private def locking[X](resource: Resource)(change: DBIO[X]): IO[X] =
    db.run(links.atomically(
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
  private def told(resource: Resource, formerly: Set[Long]): IO[Unit] = groups
    .grantsChanged(resource, formerly)
    .flatMap(affected)
    .handleErrorWith(report)

object SharingService:

  /** The refusal of an invite link to a kind of resource that has none. */
  private def unlinkable(resource: Resource): Option[AuthRefusal] = Option.when(
    resource.kind == Resource.userKind,
  )(AuthRefusal.ResourceMissing(resource.kind))

  /** Whether an action is sharing another, at one depth or any. */
  private def shares(action: Action): Boolean = action match
    case Action.Share(_) | Action.ShareAll(_) => true
    case Action.Named(_)                      => false

  /** Whether a role over a resource of a kind lets its holder share. */
  private[server] def lets(kind: ResourceKind, role: Role): Boolean = kind
    .actionsOf(role)
    .exists(shares)

  /** Whether the change takes from the subject an action it could take. */
  private[server] def takes
    (
      kind: ResourceKind,
      held: List[Grant],
      subject: Subject,
      role: Option[Role],
    )
    : Boolean =
    val after = role.fold(Set.empty[Action])(kind.actionsOf)
    held
      .filter(_.subject == subject)
      .exists(before => !kind.actionsOf(before.role).forall(_.coveredBy(after)))

  /** Whether the change would leave the resource without an owner. */
  private[server] def orphans
    (
      kind: ResourceKind,
      held: List[Grant],
      subject: Subject,
      role: Option[Role],
    )
    : Boolean =
    val after = held.filter(_.subject != subject).map(_.role) ++ role
    !after.exists(role => kind.owns(kind.actionsOf(role)))
