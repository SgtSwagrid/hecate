package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in British English. */
object BritishEnglish extends SignInWording:

  override val signInNote: String = "Sign in to continue."

  override val createAccountNote: String = "Create an account to begin."

  override val useRecoveryCodeNote: String =
    "Use one of your recovery codes to choose a new password."

  override val forgotPasswordNote: String =
    "Enter your account's email address, and we will send you a link to choose a new password."

  override val choosePasswordNote: String =
    "Someone else set your password. Choose one of your own, different from it, to sign in."

  override val invitedNote: String =
    "You have been invited. Sign in, or continue as a guest without an account."

  override val guestNote: String =
    "Continue without an account. Whoever invited you will see the name you enter."

  override val chooseNewPasswordNote: String =
    "Choose a new password for your account."

  override val confirmingEmailNote: String = "Confirming your email address…"

  override val confirmAddressNote: String =
    "Confirm this email address only if you asked to use it for your account."

  override val usernameLabel: String = "Username"

  override val recoveryCodeLabel: String = "Recovery code"

  override val passwordLabel: String = "Password"

  override val newPasswordLabel: String = "New password"

  override val emailLabel: String = "Email address"

  override val yourNameLabel: String = "Your name"

  override val capsLockOn: String = "Caps Lock is on."

  override val workingButton: String = "Working…"

  override val signInButton: String = "Sign in"

  override val createAccountButton: String = "Create account"

  override val resetPasswordButton: String = "Reset password"

  override val choosePasswordButton: String = "Choose and sign in"

  override val needAccountButton: String = "I need an account"

  override val forgotPasswordButton: String = "Forgot password?"

  override val backToSignInButton: String = "Back to sign in"

  override val sendResetLinkButton: String = "Send link"

  override val useRecoveryCodeButton: String = "Use a recovery code instead"

  override val useEmailButton: String = "Use your email address instead"

  override val continueButton: String = "Continue"

  override val continueAsGuestButton: String = "Continue as a guest"

  override val confirmAddressButton: String = "Confirm email address"

  override def atLeastCharacters(count: Int): String =
    s"At least $count characters."
