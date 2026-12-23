package com.alecdorrington.hecate
package laminar

import com.alecdorrington.hecate.client.AuthState
import com.alecdorrington.laminarcomponents.{FieldText, Theme, Visible}
import com.alecdorrington.laminarcss.{CssVariable, Stylesheet}
import com.alecdorrington.laminarcss.Css.rule
import com.alecdorrington.laminarcss.CssProps.{
  inset, insetInlineEnd, marginInlineEnd,
}
import com.raquo.laminar.api.L.*

/**
  * The parts every form of [[SignIn]] and [[EmailLinks]] is made of, for a
  * host's own forms about accounts to match them. Each takes its words from the
  * [[client.AuthState]]'s wording.
  *
  * Its classes, each beginning `hecate-`, are in the `hecate` cascade layer, so
  * that any rule of the host's outweighs them: `hecate-backdrop` (the screen),
  * `hecate-corner` (its top corner), `hecate-card`, `hecate-title`,
  * `hecate-subtitle`, `hecate-field`, `hecate-label`, `hecate-input`,
  * `hecate-hint`, `hecate-warning`, `hecate-error`, `hecate-notice`,
  * `hecate-button`, `hecate-button-primary`, `hecate-button-secondary`,
  * `hecate-links`, `hecate-link` and `hecate-guest`. Colours and shapes are
  * Laminar Components' [[Theme]] tokens, beside [[AuthForm.backdrop]] and
  * [[AuthForm.success]].
  */
object AuthForm:

  /** The colour behind the card, `--hecate-backdrop`. */
  val backdrop: CssVariable = CssVariable("--hecate-backdrop", "#f4f5f7")

  /** The colour of a notice that something worked, `--hecate-success`. */
  val success: CssVariable = CssVariable("--hecate-success", "#067647")

  /**
    * Draws the card a form is drawn on, covering the page: a form, so that
    * Enter submits it.
    *
    * @param title
    *   The heading atop the card, such as the site's name.
    *
    * @param corner
    *   What stands in the screen's top corner, such as a language menu.
    *
    * @param contents
    *   The form's contents.
    *
    * @return
    *   The screen holding the card.
    */
  def card
    (
      title: String,
      corner: Modifier[HtmlElement] = emptyMod,
    )
    (contents: Modifier[HtmlElement]*)
    : HtmlElement = div(
    cls := "hecate-backdrop",
    div(cls := "hecate-corner", corner),
    form(
      cls := "hecate-card",
      h1(title, cls := "hecate-title"),
      contents,
    ),
  )

  /**
    * Draws the sentence beneath a card's title.
    *
    * @param text
    *   The sentence.
    *
    * @return
    *   The sentence's paragraph.
    */
  def subtitle(text: Signal[String]): HtmlElement = p(
    cls := "hecate-subtitle",
    child.text <-- text,
  )

  /**
    * Draws a labelled field.
    *
    * @param name
    *   The field's label.
    *
    * @param kind
    *   The input's type, such as `text` or `email`.
    *
    * @param autocomplete
    *   The input's `autocomplete` value, such as `username`.
    *
    * @param into
    *   The text typed into it.
    *
    * @return
    *   The labelled field.
    */
  def field
    (
      name: String,
      kind: String,
      autocomplete: String,
      into: FieldText,
    )
    : HtmlElement = label(
    cls := "hecate-field",
    span(name, cls := "hecate-label"),
    input(
      typ          := kind,
      cls          := "hecate-input",
      autoComplete := autocomplete,
      into.control,
    ),
  )

  /**
    * Draws a labelled password field, telling whether Caps Lock is on.
    *
    * @param name
    *   The field's label.
    *
    * @param autocomplete
    *   The input's `autocomplete` value: `current-password` or `new-password`.
    *
    * @param into
    *   The password typed into it.
    *
    * @param capsLock
    *   Told whether Caps Lock is on, as keys are pressed.
    *
    * @return
    *   The labelled field.
    */
  def passwordField
    (
      name: Signal[String],
      autocomplete: Signal[String],
      into: FieldText,
      capsLock: Observer[Boolean],
    )
    : HtmlElement = label(
    cls := "hecate-field",
    span(cls := "hecate-label", child.text <-- name),
    input(
      typ := "password",
      cls := "hecate-input",
      autoComplete <-- autocomplete,
      into.control,
      onKeyDown.map(_.getModifierState("CapsLock")) --> capsLock,
      onKeyUp.map(_.getModifierState("CapsLock")) --> capsLock,
      onBlur.mapTo(false) --> capsLock,
    ),
  )

  /**
    * Draws the server's rule for passwords, beneath a field for a new one.
    *
    * @param auth
    *   The state reading the rules.
    *
    * @param words
    *   The words the rule is written in.
    *
    * @return
    *   The rule's hint, empty until the rules are read.
    */
  def passwordRule(auth: AuthState, words: SignInWording): HtmlElement = p(
    cls := "hecate-hint",
    child.text <--
      auth
        .rules
        .map(
          _.fold("")(rules => words.atLeastCharacters(rules.minPasswordLength)),
        ),
  )

  /**
    * Draws a warning shown while Caps Lock is on.
    *
    * @param words
    *   The words the warning is written in.
    *
    * @param capsLock
    *   Whether Caps Lock is on.
    *
    * @return
    *   The warning.
    */
  def capsLockHint
    (
      words: SignInWording,
      capsLock: Signal[Boolean],
    )
    : HtmlElement = p(
    cls := "hecate-hint hecate-warning",
    Visible.when(capsLock),
    words.capsLockOn,
  )

  /**
    * Draws the state's error, if it has one.
    *
    * @param auth
    *   The state.
    *
    * @return
    *   The error's line, which keeps its height while empty.
    */
  def error(auth: AuthState): HtmlElement = div(
    cls := "hecate-error",
    child.maybe <-- auth.error.map(_.map(span(_))),
  )

  /**
    * Draws the state's notice, if it has one.
    *
    * @param auth
    *   The state.
    *
    * @return
    *   The notice.
    */
  def notice(auth: AuthState): HtmlElement =
    div(child.maybe <-- auth.notice.map(_.map(p(_, cls := "hecate-notice"))))

  /**
    * Draws the button submitting a form, disabled while a request is on its
    * way.
    *
    * @param auth
    *   The state making the request.
    *
    * @param words
    *   The words the button says while a request is on its way in.
    *
    * @param label
    *   The button's label while no request is on its way.
    *
    * @return
    *   The button.
    */
  def submitButton
    (
      auth: AuthState,
      words: SignInWording,
      label: Signal[String],
    )
    : HtmlElement = button(
    typ := "submit",
    cls := "hecate-button hecate-button-primary",
    disabled <-- auth.pending,
    child.text <--
      auth
        .pending
        .combineWith(label)
        .map((busy, idle) => if busy then words.workingButton else idle),
  )

  /**
    * Draws a button the width of the card that submits nothing.
    *
    * @param label
    *   The button's label.
    *
    * @param primary
    *   Whether it is the card's main action, rather than another way on.
    *
    * @param press
    *   What pressing it does.
    *
    * @return
    *   The button.
    */
  def action
    (
      label: String,
      primary: Boolean,
      press: () => Unit,
    )
    : HtmlElement = button(
    typ := "button",
    cls := "hecate-button",
    cls(if primary then "hecate-button-primary" else "hecate-button-secondary"),
    label,
    onClick --> (_ => press()),
  )

  /**
    * Draws a row of links to other forms, the first at the start and the rest
    * at the end.
    *
    * @param links
    *   The links, each made by [[link]].
    *
    * @return
    *   The row.
    */
  def links(links: Modifier[HtmlElement]*): HtmlElement =
    div(cls := "hecate-links", links)

  /**
    * Draws a link to another form.
    *
    * @param label
    *   The link's label.
    *
    * @param press
    *   What pressing it does.
    *
    * @return
    *   The link, a button.
    */
  def link(label: String, press: () => Unit): HtmlElement = button(
    typ := "button",
    cls := "hecate-link",
    label,
    onClick --> (_ => press()),
  )

  // Added as the object is first used, which every form here does.
  private val styles = Stylesheet
    .layered("hecate")(
      rule(".hecate-backdrop")(
        position       := "fixed",
        inset          := "0",
        zIndex         := "40",
        display        := "flex",
        alignItems     := "center",
        justifyContent := "center",
        padding.px(24),
        background := backdrop.value,
        color      := Theme.text.value,
      ),
      rule(".hecate-corner")(
        position := "absolute",
        top.px(12),
        insetInlineEnd := "16px",
      ),
      rule(".hecate-card")(
        display       := "flex",
        flexDirection := "column",
        width         := "100%",
        maxWidth.px(360),
        padding      := "28px 30px 24px",
        background   := Theme.surface.value,
        border       := s"1px solid ${ Theme.border.value }",
        borderRadius := Theme.radius.value,
        boxShadow    := Theme.shadow.value,
      ),
      rule(".hecate-title")(
        margin := "0 0 2px 0",
        fontSize.px(20),
        fontWeight    := "700",
        letterSpacing := "-0.02em",
      ),
      rule(".hecate-subtitle")(
        margin  := "0",
        padding := "4px 0 18px 0",
        fontSize.px(14),
        color := Theme.textMuted.value,
      ),
      rule(".hecate-field")(
        display       := "flex",
        flexDirection := "column",
        gap.px(5),
        marginBottom.px(14),
      ),
      rule(".hecate-label")(
        fontSize.px(13),
        fontWeight := "500",
        color      := Theme.textMuted.value,
      ),
      rule(".hecate-input")(
        boxSizing := "border-box",
        width     := "100%",
        padding   := "9px 12px",
        fontSize.px(14),
        fontFamily   := "inherit",
        color        := Theme.text.value,
        background   := Theme.field.value,
        border       := s"1px solid ${ Theme.border.value }",
        borderRadius := Theme.radiusSmall.value,
        outline      := "none",
        transition   := "border-color 0.15s ease, box-shadow 0.15s ease",
        rule("&:focus")(
          borderColor := Theme.accent.value,
          boxShadow   := Theme.focusRing.value,
          background  := Theme.surface.value,
        ),
      ),
      rule(".hecate-hint")(
        margin := "-8px 0 12px 0",
        fontSize.px(12),
        color := Theme.textFaint.value,
        rule("&:empty")(display := "none"),
      ),
      rule(".hecate-warning")(color := Theme.danger.value),
      rule(".hecate-error")(
        minHeight.px(18),
        marginBottom.px(8),
        fontSize.px(13),
        lineHeight := "1.4",
        color      := Theme.danger.value,
      ),
      rule(".hecate-notice")(
        margin := "0 0 12px 0",
        fontSize.px(13),
        lineHeight := "1.4",
        color      := success.value,
      ),
      rule(".hecate-button")(
        width    := "100%",
        maxWidth := "100%",
        padding  := "9px 16px",
        fontSize.px(14),
        fontWeight   := "600",
        fontFamily   := "inherit",
        border       := "1px solid transparent",
        borderRadius := Theme.radiusSmall.value,
        cursor       := "pointer",
        transition   := "background 0.15s ease, border-color 0.15s ease",
        rule("&:disabled")(opacity := 0.6, cursor := "default"),
      ),
      rule(".hecate-button-primary")(
        color      := "#ffffff",
        background := Theme.accent.value,
        rule("&:hover:not(:disabled)")(background := Theme.accentHover.value),
      ),
      rule(".hecate-button-secondary")(
        color       := Theme.text.value,
        background  := Theme.surface.value,
        borderColor := Theme.borderStrong.value,
        rule("&:hover:not(:disabled)")(background := Theme.surfaceHover.value),
      ),
      rule(".hecate-links")(
        display  := "flex",
        flexWrap := "wrap",
        columnGap.px(12),
        // The first link's end margin, not the second's start, parts them, so
        // that each wrapped line keeps its link at the start.
        rule("> .hecate-link:first-child")(marginInlineEnd := "auto"),
      ),
      rule(".hecate-link")(
        marginTop.px(12),
        padding := "4px 0",
        fontSize.px(13),
        fontFamily := "inherit",
        color      := Theme.textMuted.value,
        background := "transparent",
        border     := "none",
        cursor     := "pointer",
        transition := "color 0.15s ease",
        rule("&:hover")(color := Theme.accent.value),
      ),
      rule(".hecate-guest")(
        marginTop.px(16),
        paddingTop.px(16),
        borderTop := s"1px solid ${ Theme.border.value }",
      ),
    )
    .added
