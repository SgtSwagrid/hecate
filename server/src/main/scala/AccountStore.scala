package com.alecdorrington.hecate
package server

import cats.effect.IO
import com.alecdorrington.hecate.model.{
  Action, AuthRefusal, Grant, Resource, ResourceKind, Role, Subject,
}
import slick.dbio.DBIO

/**
  * A deleter of user accounts and everything that belongs to them: sessions,
  * recovery codes, the groups they alone own, memberships, invitations, grants
  * and the host's own rows, all in one transaction. Each account the user alone
  * owned but their own passes to its own user, so that nobody is left managed
  * by an account that is gone.
  *
  * @param tables
  *   The tables the accounts are stored in.
  *
  * @param db
  *   The database to run the deletion against.
  *
  * @param users
  *   The store of users.
  *
  * @param groups
  *   The store of groups, which deletes the groups a user alone owns, and whose
  *   grants this checks.
  *
  * @param cascade
  *   The hook deleting the host's rows for the user being deleted. It runs
  *   inside the deletion's transaction, before the check for resources the user
  *   alone owns, so that what it deletes is no reason to refuse; a refusal
  *   rolls it back.
  */
final class AccountStore
  (
    tables: AuthTables,
    db: Transactor,
    users: UserStore,
    groups: GroupStore,
    cascade: Seq[Subject] => DBIO[Unit],
  ):

  // The grants groups are managed by, so that every check agrees on whom a
  // user acts as, the system included.
  private val grants = groups.grants

  import tables.profile.api.*

  /**
    * Deletes an account and everything that belongs to it.
    *
    * Fails with an [[AuthProblem]], deleting nothing, while the user together
    * with the groups their account takes ([[GrantStore.soleGroupsOf]]) are the
    * only owners of a resource other than those groups and accounts (see
    * [[GrantStore.ownedSolelyBy]]). A group someone else owns too survives. The
    * user's row is locked first, as [[GrantStore.grant]] locks it too, so a
    * concurrent grant to the user either commits first and is withdrawn, or
    * waits.
    *
    * @param user
    *   The identifier of the user to delete.
    */
  def delete(user: Long): IO[Unit] = db
    .run(deleting(user)(DBIO.successful(Option.empty[Unit])).transactionally)
    .void

  /**
    * Deletes an account at its own user's request, as [[delete]] does, if they
    * may delete it ([[Action.Delete]] over [[Resource.user]]), as they may
    * while they own it; else it is refused as [[AuthRefusal.AccountManaged]].
    *
    * @param user
    *   The identifier of the user to delete.
    */
  def deleteOwn(user: Long): IO[Unit] = db
    .run(
      deleting(user)(
        grants
          .mayAt(
            user,
            Resource.user(user),
            Action.Delete,
          )
          .flatMap(refuseUnless(_, AuthRefusal.AccountManaged))
          .map(_ => Option.empty[Unit]),
      ).transactionally,
    )
    .void

  /**
    * Deletes an account unless a check, read under its user's row lock before
    * anything is written, objects, in the caller's transaction. The lock guards
    * the grants over the account too.
    *
    * @return
    *   An action producing the check's objection, deleting nothing, or `None`
    *   once the account is deleted.
    */
  private[server] def deleting[X]
    (user: Long)
    (check: DBIO[Option[X]])
    : DBIO[Option[X]] =
    for
      _         <- tables.lockUser(user)
      objection <- check
      _         <- objection.fold(deleted(user))(_ => DBIO.unit)
    yield objection

  private def deleted(user: Long): DBIO[Unit] =
    for
      doomed <- grants.soleGroupsOf(user)
      _      <- cascade(Seq(Subject.User(user)))
      leaving = Subject.User(user) +: doomed.map(Subject.Group(_))
      _ <- handBack(user, leaving)
      _ <- refuseOrphans(leaving)
      _ <- forget(user, doomed)
    yield ()

  /**
    * Makes each account the leaving subjects alone own, but the user's own, its
    * user's again: their owner, and unsuspended once nobody else manages it.
    * Each account's row is locked first, as every change to an account is.
    */
  private def handBack(user: Long, leaving: Seq[Subject]): DBIO[Unit] = grants
    .ownedSolelyBy(leaving)
    .map(_.flatMap(ResourceKind.User.of).filter(_.id != user))
    .flatMap(accounts =>
      DBIO.seq(
        accounts
          .sortBy(_.id)
          .map(account =>
            for
              _ <- tables.lockUser(account.id)
              _ <- grants.grant(Grant(
                account,
                Subject.User(account.id),
                Role.Owner,
              ))
              _ <- DBIO.seq(leaving.map(grants.revoke(account, _))*)
              _ <- grants.liftUnlessManaged(account.id)
            yield (),
          )*,
      ),
    )

  private def refuseOrphans(doomed: Seq[Subject]): DBIO[Unit] = grants
    .ownedSolelyBy(doomed)
    .map(
      _.filter:
        case ResourceKind.Group(_) | ResourceKind.User(_) => false
        case _                                            => true,
    )
    .flatMap(orphaned =>
      refuseUnless(
        orphaned.isEmpty,
        AuthRefusal.SoleOwner(orphaned.size),
      ),
    )

  private def forget(user: Long, doomed: Seq[Long]): DBIO[Unit] =
    for
      _ <- groups.forget(user, doomed)
      _ <- grants.revokeHeldBy(Seq(Subject.User(user)))
      _ <- grants.revokeOver(Resource.user(user))
      _ <- users.delete(user)
    yield ()
