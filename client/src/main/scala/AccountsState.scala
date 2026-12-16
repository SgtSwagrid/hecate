package com.alecdorrington.hecate
package client

import com.alecdorrington.hecate.i18n.Wording
import com.alecdorrington.hecate.model.{
  AccountCreation, Action, AuthRules, CreatedAccount, ManagedAccount,
  NamedSubject, Password, PasswordSet, Permitted, SuggestedPassword,
  UsernameChange,
}
import com.raquo.laminar.api.L.*
import io.circe.Decoder
import io.circe.parser.decode
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * A browser-side store of the accounts the signed-in user manages, and of who
  * manages their own, driving the endpoints under `/api/accounts`,
  * `/api/auth/managers` and, for an account's invitations, `/api/invitations`.
  * Every command refetches both lists, as does any change of signed-in user,
  * and a refused read leaves its list empty. An account's managers are changed
  * through a [[SharingState]] of the kind
  * [[com.alecdorrington.hecate.model.ResourceKind.User]].
  *
  * @param auth
  *   The sign-in state of the user managing the accounts.
  *
  * @param wording
  *   The wording of this state's own messages. The server's refusals arrive
  *   already worded.
  */
final class AccountsState
  (
    auth: AuthState,
    wording: Wording = Wording.english,
  ):

  // Bound to the page, not a view, so that every request arrives whether or not
  // anything is on screen.
  private given Owner = unsafeWindowOwner

  private val errorVar: Var[Option[AccountsState.Failure]] = Var(None)

  private val pendingVar: Var[Boolean] = Var(false)

  private val refreshes = new EventBus[Unit]

  // Kept read, so that a suggestion can be made for the rules as they stand.
  private val rules = auth.rules.observe

  /** The accounts the signed-in user manages, by username. */
  val managed: Signal[List[ManagedAccount]] =
    listed[ManagedAccount]("/api/accounts")

  /**
    * Whoever manages the signed-in user's own account, owners first; none for
    * an account they manage alone.
    */
  val managers: Signal[List[Permitted[NamedSubject, Action.Standard]]] =
    listed[Permitted[NamedSubject, Action.Standard]]("/api/auth/managers")

  /**
    * The passwords anyone else set for the signed-in user's own account, newest
    * first, each with who set it and when it was replaced.
    */
  val passwordsSet: Signal[List[PasswordSet]] =
    listed[PasswordSet]("/api/auth/passwords-set")

  /**
    * Why the last command was refused, if it was, with the account it
    * concerned, until the next command or [[clearError]].
    */
  val error: Signal[Option[AccountsState.Failure]] = errorVar.signal

  /** Whether a command is in flight. Refetches do not count. */
  val pending: Signal[Boolean] = pendingVar.signal

  /** Refetches both lists, emptying those whose requests are refused. */
  def refresh(): Unit = refreshes.emit(())

  /**
    * Creates accounts, telling `created` each with its password, which is shown
    * this once. A refusal concerns no account.
    *
    * @param creation
    *   The accounts, the group they join and who owns them.
    *
    * @param created
    *   The handler of the accounts created, called only if they were.
    */
  def create
    (creation: AccountCreation)
    (created: List[CreatedAccount] => Unit)
    : Unit = perform(
    None,
    Fetch.post("/api/accounts", body = creation),
  )(response =>
    decode[List[CreatedAccount]](response.data) match
      case Right(accounts) => created(accounts)
      case Left(_)         =>
        errorVar.set(Some(AccountsState.Failure(None, wording.unreadableReply))),
  )

  /**
    * Renames an account.
    *
    * @param account
    *   The identifier of the account's user.
    *
    * @param username
    *   The new username.
    *
    * @param refused
    *   The handler called if the rename is refused, as when the name is taken.
    */
  def rename
    (account: Long, username: String)
    (refused: () => Unit = () => ())
    : Unit = perform(
    Some(account),
    Fetch.put(
      s"/api/accounts/$account/username",
      body = UsernameChange(username),
    ),
    refused,
  )(_ => ())

  /**
    * Sets an account's password, signing out every session of it.
    *
    * @param account
    *   The identifier of the account's user.
    *
    * @param password
    *   The new password.
    *
    * @param set
    *   The handler called once it is set.
    */
  def setPassword
    (account: Long, password: String)
    (set: () => Unit = () => ())
    : Unit = perform(
    Some(account),
    Fetch.put(
      s"/api/accounts/$account/password",
      body = Password(password),
    ),
  )(_ => set())

  /**
    * Suggests a password to [[setPassword set]] for an account, or to
    * [[create]] one with: random, easy to read out and to type, and long enough
    * for the server's rules (see [[AccountsState.suggestedPassword]]). Its user
    * must replace it before signing in, as any password someone else set.
    *
    * @return
    *   A password made afresh each time, or `None` until the server's rules are
    *   read, as [[AuthState.rules]] tells.
    */
  def suggestPassword(): Option[String] = rules
    .now()
    .map(AccountsState.suggestedPassword)

  /**
    * Suspends an account, or lifts its suspension.
    *
    * @param account
    *   The identifier of the account's user.
    *
    * @param suspended
    *   Whether it is to be suspended.
    */
  def suspend(account: Long, suspended: Boolean): Unit = perform(
    Some(account),
    Fetch.put(
      s"/api/accounts/$account/suspended",
      body = suspended,
    ),
  )(_ => ())

  /**
    * Accepts an invitation sent to an account, for its user.
    *
    * @param account
    *   The identifier of the account's user.
    *
    * @param invitation
    *   The identifier of the invitation.
    */
  def accept(account: Long, invitation: Long): Unit = perform(
    Some(account),
    Fetch.post(s"/api/invitations/$invitation/accept"),
  )(_ => ())

  /**
    * Declines an invitation sent to an account, for its user.
    *
    * @param account
    *   The identifier of the account's user.
    *
    * @param invitation
    *   The identifier of the invitation.
    */
  def decline(account: Long, invitation: Long): Unit = perform(
    Some(account),
    Fetch.post(s"/api/invitations/$invitation/decline"),
  )(_ => ())

  /**
    * Deletes an account and everything that belongs to it.
    *
    * @param account
    *   The identifier of the account's user.
    */
  def delete(account: Long): Unit = perform(
    Some(account),
    Fetch.delete(s"/api/accounts/$account"),
  )(_ => ())

  /** Discards the last error. */
  def clearError(): Unit = errorVar.set(None)

  private def listed[X : Decoder](url: String): Signal[List[X]] = auth
    .userId
    .flatMapSwitch:
      case None    => Val(List.empty[X])
      case Some(_) => EventStream
          .merge(
            EventStream.fromValue(()),
            refreshes.events,
          )
          .flatMapSwitch(_ =>
            Outcome
              .of(Fetch.get(url))
              .map:
                case Outcome.Answered(response) =>
                  decode[List[X]](response.data).getOrElse(List.empty)
                case _ => List.empty,
          )
          .startWith(List.empty)
    .observe

  private def perform
    (
      account: Option[Long],
      request: EventStream[Response],
      refused: () => Unit = () => (),
    )
    (answered: Response => Unit)
    : Unit =
    errorVar.set(None)
    Outcome.tracked(auth.outcome(request), pendingVar): outcome =>
      outcome match
        case Outcome.Answered(response) => answered(response)
        case Outcome.Refused(reason)    =>
          errorVar.set(Some(AccountsState.Failure(account, reason)))
          refused()
        case Outcome.Unreachable(_) =>
          errorVar.set(Some(
            AccountsState.Failure(account, wording.unreachable),
          ))
          refused()
      refresh()

object AccountsState:

  /**
    * Suggests a password the server's rules accept, drawn from the browser's
    * cryptographic randomness: groups of four letters and digits, none mistaken
    * for another, joined by hyphens, as [[SuggestedPassword]] makes them. The
    * shortest is three groups, about 59 bits. Any form may offer one, as one
    * choosing a password for a new account.
    *
    * @param rules
    *   The server's rules, as [[AuthState.rules]] reads them.
    *
    * @return
    *   A password made afresh each time, at least as long as the rules ask.
    */
  def suggestedPassword(rules: AuthRules): String = SuggestedPassword.from(
    Randomness.bytes,
    rules.minPasswordLength,
  )

  /**
    * A command refused.
    *
    * @param account
    *   The identifier of the account's user it concerned, or `None` for
    *   creating accounts.
    *
    * @param reason
    *   Why, worded for the reader.
    */
  final case class Failure(account: Option[Long], reason: String)
