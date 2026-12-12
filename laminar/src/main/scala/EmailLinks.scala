package com.alecdorrington.hecate
package laminar

import com.alecdorrington.hecate.client.AuthState
import com.alecdorrington.laminarcomponents.FieldText
import com.raquo.laminar.api.L.*

/**
  * The pages the links Hecate mails lead to, drawn as [[SignIn]] is, whether or
  * not anyone is signed in.
  */
object EmailLinks:

  /**
    * Draws a reset link's page, which sets a password and signs in.
    *
    * @param auth
    *   The state resetting the password, which the page drives.
    *
    * @param words
    *   The words the page says, such as `SignInWording.of(language)`.
    *
    * @param token
    *   The link's token.
    *
    * @param leave
    *   Leaves the page, once done or by its link back to signing in.
    *
    * @param title
    *   The heading atop the card, such as the site's name.
    *
    * @param corner
    *   What stands in the screen's top corner, such as a language menu.
    *
    * @return
    *   The page.
    */
  def reset
    (
      auth: AuthState,
      words: SignInWording,
      token: String,
      leave: () => Unit,
      title: String,
      corner: Modifier[HtmlElement] = emptyMod,
    )
    : HtmlElement =
    val password = FieldText()
    val capsLock = new EventBus[Boolean]
    AuthForm.card(title, corner)(
      onMountCallback(_ => auth.clearMessages()),
      onSubmit.preventDefault.compose(_.sample(password.text)) -->
        (replacement => auth.resetPassword(token, replacement)),
      AuthForm.subtitle(Val(words.chooseNewPasswordNote)),
      child <--
        auth
          .notice
          .map(_.isDefined)
          .distinct
          .map:
            case true  => finished(auth, words, leave)
            case false => div(
                AuthForm.passwordField(
                  Val(words.newPasswordLabel),
                  Val("new-password"),
                  password,
                  capsLock.writer,
                ),
                AuthForm.passwordRule(auth, words),
                AuthForm.capsLockHint(
                  words,
                  capsLock.events.startWith(false),
                ),
                AuthForm.error(auth),
                AuthForm.submitButton(
                  auth,
                  words,
                  Val(words.resetPasswordButton),
                ),
                AuthForm.links(AuthForm.link(words.backToSignInButton, leave)),
              ),
    )

  /**
    * Draws a confirmation link's page. It confirms only when asked, never on
    * opening, as mail scanners open every link.
    *
    * @param auth
    *   The state confirming the address, which the page drives.
    *
    * @param words
    *   The words the page says, such as `SignInWording.of(language)`.
    *
    * @param token
    *   The link's token.
    *
    * @param leave
    *   Leaves the page, once done.
    *
    * @param title
    *   The heading atop the card, such as the site's name.
    *
    * @param corner
    *   What stands in the screen's top corner, such as a language menu.
    *
    * @return
    *   The page.
    */
  def confirm
    (
      auth: AuthState,
      words: SignInWording,
      token: String,
      leave: () => Unit,
      title: String,
      corner: Modifier[HtmlElement] = emptyMod,
    )
    : HtmlElement =
    val answered = auth
      .notice
      .combineWith(auth.error)
      .map((notice, error) => notice.isDefined || error.isDefined)
      .distinct
    AuthForm.card(title, corner)(
      onMountCallback(_ => auth.clearMessages()),
      onSubmit.preventDefault --> (_ => auth.confirmEmail(token)),
      AuthForm.subtitle(
        auth
          .pending
          .combineWith(answered)
          .map:
            case (true, _) => words.confirmingEmailNote
            case (_, true) => ""
            case _         => words.confirmAddressNote,
      ),
      AuthForm.error(auth),
      child <-- answered.map:
        case true  => finished(auth, words, leave)
        case false => AuthForm.submitButton(
            auth,
            words,
            Val(words.confirmAddressButton),
          ),
    )

  private def finished
    (
      auth: AuthState,
      words: SignInWording,
      leave: () => Unit,
    )
    : HtmlElement = div(
    AuthForm.notice(auth),
    AuthForm.action(
      words.continueButton,
      primary = true,
      leave,
    ),
  )
