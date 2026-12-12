package com.alecdorrington.hecate
package laminar

import com.alecdorrington.hecate.client.AuthState
import com.alecdorrington.hecate.model.LinkTarget
import com.alecdorrington.laminarcomponents.{FieldText, Visible}
import com.raquo.laminar.api.L.*

/**
  * The sign-in screen covering a page while nobody is signed in: one form for
  * signing in, creating an account, having a reset link sent, regaining an
  * account with a recovery code, replacing a password someone else set, or,
  * from an invite link, continuing as a guest. It offers a reset link only
  * where the server sends mail, and guests only where it lets them in.
  */
object SignIn:

  /**
    * What the form asks for. `Replace` follows a sign-in to an account whose
    * password someone else set, asking for the user's own.
    */
  private enum Mode:
    case SignIn, Register, Forgot, Recover, Guest, Replace

  /** What the form holds, whatever it asks for. */
  private final case class Fields
    (
      username: FieldText = FieldText(),
      email: FieldText = FieldText(),
      password: FieldText = FieldText(),
      replacement: FieldText = FieldText(),
      code: FieldText = FieldText(),
      name: FieldText = FieldText(),
    )

  /**
    * Draws the sign-in screen.
    *
    * @param auth
    *   The state signing in, which the screen drives.
    *
    * @param words
    *   The words the screen says, such as `SignInWording.of(language)`.
    *
    * @param title
    *   The heading atop the card, such as the site's name.
    *
    * @param corner
    *   What stands in the screen's top corner, such as a language menu.
    *
    * @param invite
    *   The code of the invite link the screen was opened from; only then are
    *   guests offered.
    *
    * @param arrive
    *   Told where the invite link leads once a guest has followed it, just
    *   before they are signed in.
    *
    * @return
    *   The screen.
    */
  def apply
    (
      auth: AuthState,
      words: SignInWording,
      title: String,
      corner: Modifier[HtmlElement] = emptyMod,
      invite: Option[String] = None,
      arrive: LinkTarget => Unit = _ => (),
    )
    : HtmlElement =
    val modes    = new EventBus[Mode]
    val fields   = Fields()
    val capsLock = new EventBus[Boolean]
    val mode     = modes
      .events
      .mergeWith(
        auth.replacing.updates.collect { case Some(_) => Mode.Replace },
      )
      .startWith(Mode.SignIn)
    val guests = auth
      .rules
      .map(rules => invite.isDefined && rules.exists(_.guests))
    val switch = switching(auth, modes.writer)
    AuthForm.card(title, corner)(
      onSubmit.preventDefault.mapToUnit.compose(sent(fields, mode)) -->
        (submit(auth, invite, arrive)(_)),
      AuthForm.subtitle(mode.combineWith(guests).map(note(words))),
      div(
        shownIn(mode, Mode.Guest),
        AuthForm.field(
          words.yourNameLabel,
          "text",
          "name",
          fields.name,
        ),
      ),
      div(
        shownUnless(
          mode,
          Mode.Forgot,
          Mode.Guest,
          Mode.Replace,
        ),
        AuthForm.field(
          words.usernameLabel,
          "text",
          "username",
          fields.username,
        ),
      ),
      div(
        shownIn(mode, Mode.Forgot),
        AuthForm.field(
          words.emailLabel,
          "email",
          "email",
          fields.email,
        ),
      ),
      div(
        shownIn(mode, Mode.Recover),
        AuthForm.field(
          words.recoveryCodeLabel,
          "text",
          "one-time-code",
          fields.code,
        ),
      ),
      div(
        shownUnless(
          mode,
          Mode.Forgot,
          Mode.Guest,
          Mode.Replace,
        ),
        AuthForm.passwordField(
          mode.map:
            case Mode.Recover => words.newPasswordLabel
            case _            => words.passwordLabel,
          mode.map:
            case Mode.SignIn => "current-password"
            case _           => "new-password",
          fields.password,
          capsLock.writer,
        ),
        AuthForm
          .passwordRule(auth, words)
          .amend(shownUnless(mode, Mode.SignIn)),
        AuthForm.capsLockHint(
          words,
          capsLock.events.startWith(false),
        ),
      ),
      // Asked only once the password given is right, so it is kept from there.
      div(
        shownIn(mode, Mode.Replace),
        AuthForm.passwordField(
          Val(words.newPasswordLabel),
          Val("new-password"),
          fields.replacement,
          capsLock.writer,
        ),
        AuthForm.passwordRule(auth, words),
      ),
      AuthForm.error(auth),
      AuthForm.notice(auth),
      AuthForm.submitButton(
        auth,
        words,
        mode.map(submitLabel(words)),
      ),
      AuthForm.links(
        children <--
          mode
            .combineWith(auth.rules.map(_.exists(_.email)))
            .mapN((current, email) =>
              ways(words, current, email).map((label, to) =>
                AuthForm.link(label, () => switch(to)),
              ),
            ),
      ),
      div(
        cls := "hecate-guest",
        Visible.when(
          mode
            .combineWith(guests)
            .mapN((current, shown) =>
              shown && (current == Mode.SignIn || current == Mode.Register),
            ),
        ),
        AuthForm.action(
          words.continueAsGuestButton,
          primary = false,
          () => switch(Mode.Guest),
        ),
      ),
    )

  /** What the form was sent with. */
  private final case class Sent
    (
      mode: Mode,
      username: String,
      password: String,
      code: String,
      email: String,
      name: String,
      replacement: String,
    )

  private def sent
    (fields: Fields, mode: Signal[Mode])
    : EventStream[Unit] => EventStream[Sent] = _
    .sample(
      mode,
      fields.username.text,
      fields.password.text,
      fields.code.text,
      fields.email.text,
      fields.name.text,
      fields.replacement.text,
    )
    .map(Sent.apply.tupled)

  private def submit
    (
      auth: AuthState,
      invite: Option[String],
      arrive: LinkTarget => Unit,
    )
    (form: Sent)
    : Unit = form.mode match
    case Mode.SignIn   => auth.signIn(form.username, form.password)
    case Mode.Register => auth.register(form.username, form.password)
    case Mode.Forgot   => auth.requestPasswordReset(form.email)
    case Mode.Recover  => auth.recover(form.username, form.code, form.password)
    case Mode.Guest    => invite.foreach(auth.welcome(_, form.name)(arrive))
    case Mode.Replace  => auth.replacePassword(
        form.username,
        form.password,
        form.replacement,
      )

  private def note(words: SignInWording)(mode: Mode, invited: Boolean): String =
    mode match
      case Mode.SignIn if invited => words.invitedNote
      case Mode.SignIn            => words.signInNote
      case Mode.Register          => words.createAccountNote
      case Mode.Forgot            => words.forgotPasswordNote
      case Mode.Recover           => words.useRecoveryCodeNote
      case Mode.Guest             => words.guestNote
      case Mode.Replace           => words.choosePasswordNote

  private def submitLabel(words: SignInWording)(mode: Mode): String = mode match
    case Mode.SignIn   => words.signInButton
    case Mode.Register => words.createAccountButton
    case Mode.Forgot   => words.sendResetLinkButton
    case Mode.Recover  => words.resetPasswordButton
    case Mode.Guest    => words.continueButton
    case Mode.Replace  => words.choosePasswordButton

  /** The modes a mode's links lead to, each with its link's label. */
  private def ways
    (
      words: SignInWording,
      mode: Mode,
      email: Boolean,
    )
    : List[(String, Mode)] =
    val back = words.backToSignInButton -> Mode.SignIn
    mode match
      case Mode.SignIn => List(
          words.needAccountButton    -> Mode.Register,
          words.forgotPasswordButton ->
            (if email then Mode.Forgot else Mode.Recover),
        )
      case Mode.Forgot => List(
          words.useRecoveryCodeButton -> Mode.Recover,
          back,
        )
      case Mode.Recover if email =>
        List(
          words.useEmailButton -> Mode.Forgot,
          back,
        )
      case _ => List(back)

  private def switching
    (auth: AuthState, choose: Observer[Mode])
    (to: Mode)
    : Unit =
    auth.stopReplacing()
    choose.onNext(to)

  private def shownIn(mode: Signal[Mode], shown: Mode): Modifier[HtmlElement] =
    Visible.when(mode.map(_ == shown))

  private def shownUnless
    (mode: Signal[Mode], hidden: Mode*)
    : Modifier[HtmlElement] = Visible.when(mode.map(!hidden.contains(_)))
