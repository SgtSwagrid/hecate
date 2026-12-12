package com.alecdorrington.hecate
package laminar

import com.alecdorrington.megalingual.{Language, Localised}

/**
  * Everything [[SignIn]] and [[EmailLinks]] say, in one language. Hecate words
  * them in every language it has text for ([[SignInWording.localised]]), so
  * that a host gets the screens in its readers' languages without translating
  * them. What the server answers, such as why a sign-in was refused, is worded
  * by the host's [[i18n.Wording]] instead.
  */
trait SignInWording:

  /** Atop the sign-in form. */
  val signInNote: String

  /** Atop the form while it creates an account. */
  val createAccountNote: String

  /** Atop the form while it regains an account with a recovery code. */
  val useRecoveryCodeNote: String

  /** Atop the form while it asks for the address to send a reset link to. */
  val forgotPasswordNote: String

  /**
    * Atop the form after signing in to an account whose password someone else
    * set, which asks for one of the user's own, different from it.
    */
  val choosePasswordNote: String

  /**
    * Atop the sign-in form an invite link opens, where its follower may sign in
    * or continue as a guest.
    */
  val invitedNote: String

  /**
    * Atop the form while it asks a guest for their name, which whoever invited
    * them sees.
    */
  val guestNote: String

  /** Atop the page a reset link leads to. */
  val chooseNewPasswordNote: String

  /** Atop the page a confirmation link leads to, while it confirms. */
  val confirmingEmailNote: String

  /**
    * Atop the page a confirmation link leads to, which confirms only when
    * asked, as mail scanners open every link.
    */
  val confirmAddressNote: String

  /** The field for a username. */
  val usernameLabel: String

  /** The field for a recovery code. */
  val recoveryCodeLabel: String

  /** The field for a password. */
  val passwordLabel: String

  /** The field for a password replacing another. */
  val newPasswordLabel: String

  /** The field for an email address. */
  val emailLabel: String

  /** The field for a guest's name. */
  val yourNameLabel: String

  /**
    * Words the server's rule for passwords, beneath a field for a new one.
    *
    * @param count
    *   The fewest characters a password may have.
    *
    * @return
    *   A sentence stating the fewest characters allowed.
    */
  def atLeastCharacters(count: Int): String

  /** The warning beneath a password field while Caps Lock is on. */
  val capsLockOn: String

  /** A submit button's label while its request is on its way. */
  val workingButton: String

  /** Signs in. */
  val signInButton: String

  /** Creates an account and signs in. */
  val createAccountButton: String

  /** Sets a new password, from a recovery code or a reset link. */
  val resetPasswordButton: String

  /** Signs in with a password of the user's own, replacing the one given. */
  val choosePasswordButton: String

  /** Switches the form to creating an account. */
  val needAccountButton: String

  /** Switches the form to regaining an account. */
  val forgotPasswordButton: String

  /** Switches the form back to signing in. */
  val backToSignInButton: String

  /** Sends a reset link to the address given. */
  val sendResetLinkButton: String

  /** Switches the form to regaining an account with a recovery code. */
  val useRecoveryCodeButton: String

  /** Switches the form to having a reset link sent. */
  val useEmailButton: String

  /** Moves on: from a guest's name to the invitation, or from a done link. */
  val continueButton: String

  /** Switches the form to continuing as a guest, without an account. */
  val continueAsGuestButton: String

  /** Confirms the address a confirmation link was sent to. */
  val confirmAddressButton: String

object SignInWording:

  /** The language read where nothing chooses another. */
  val default: Language = Language.BritishEnglish

  /**
    * The languages the screens have text in, each with its text. Any other is
    * read in its nearest: its first variety with text, else its parent's
    * nearest, else [[default]].
    */
  val localised: Localised[SignInWording] = Localised(default):
    case Language.Arabic               => i18n.Arabic
    case Language.Bengali              => i18n.Bengali
    case Language.Bulgarian            => i18n.Bulgarian
    case Language.Catalan              => i18n.Catalan
    case Language.SimplifiedChinese    => i18n.SimplifiedChinese
    case Language.TaiwaneseChinese     => i18n.TaiwaneseChinese
    case Language.Cantonese            => i18n.Cantonese
    case Language.Croatian             => i18n.Croatian
    case Language.Czech                => i18n.Czech
    case Language.Danish               => i18n.Danish
    case Language.Dutch                => i18n.Dutch
    case Language.BritishEnglish       => i18n.BritishEnglish
    case Language.Estonian             => i18n.Estonian
    case Language.Filipino             => i18n.Filipino
    case Language.Finnish              => i18n.Finnish
    case Language.French               => i18n.French
    case Language.SwissGerman          => i18n.SwissGerman
    case Language.Greek                => i18n.Greek
    case Language.Hebrew               => i18n.Hebrew
    case Language.Hindi                => i18n.Hindi
    case Language.Hungarian            => i18n.Hungarian
    case Language.Indonesian           => i18n.Indonesian
    case Language.Italian              => i18n.Italian
    case Language.Japanese             => i18n.Japanese
    case Language.Korean               => i18n.Korean
    case Language.Latvian              => i18n.Latvian
    case Language.Lithuanian           => i18n.Lithuanian
    case Language.Malay                => i18n.Malay
    case Language.Norwegian            => i18n.Norwegian
    case Language.Persian              => i18n.Persian
    case Language.Polish               => i18n.Polish
    case Language.BrazilianPortuguese  => i18n.BrazilianPortuguese
    case Language.EuropeanPortuguese   => i18n.EuropeanPortuguese
    case Language.Romanian             => i18n.Romanian
    case Language.Russian              => i18n.Russian
    case Language.Serbian              => i18n.Serbian
    case Language.Slovak               => i18n.Slovak
    case Language.Slovenian            => i18n.Slovenian
    case Language.EuropeanSpanish      => i18n.EuropeanSpanish
    case Language.LatinAmericanSpanish => i18n.LatinAmericanSpanish
    case Language.Swahili              => i18n.Swahili
    case Language.Swedish              => i18n.Swedish
    case Language.Tamil                => i18n.Tamil
    case Language.Thai                 => i18n.Thai
    case Language.Turkish              => i18n.Turkish
    case Language.Ukrainian            => i18n.Ukrainian
    case Language.Urdu                 => i18n.Urdu
    case Language.Vietnamese           => i18n.Vietnamese
    case Language.GermanGerman | Language.SwissStandardGerman =>
      i18n.GermanGerman

  /** The words in British English. */
  val english: SignInWording = i18n.BritishEnglish

  /**
    * Finds the words for a language.
    *
    * @param language
    *   The language wanted.
    *
    * @return
    *   The words in the language, or in its nearest with text.
    */
  def of(language: Language): SignInWording = localised(language)

  /**
    * Finds the words for a language code or locale tag, such as the value of
    * the `language` cookie.
    *
    * @param tag
    *   The code or tag, such as `de` or `pt-BR`.
    *
    * @return
    *   The words in the language it names, or in British English for none.
    */
  def forTag(tag: String): SignInWording =
    of(Language.fromTag(tag).getOrElse(default))
