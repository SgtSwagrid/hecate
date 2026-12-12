package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Filipino. */
object Filipino extends SignInWording:

  override val signInNote: String = "Mag-sign in upang magpatuloy."

  override val createAccountNote: String = "Gumawa ng account upang magsimula."

  override val useRecoveryCodeNote: String =
    "Gumamit ng isa sa inyong mga recovery code upang pumili ng bagong password."

  override val forgotPasswordNote: String =
    "Ilagay ang email address ng inyong account, at padadalhan namin kayo ng link upang pumili ng bagong password."

  override val choosePasswordNote: String =
    "Iba ang nagtakda ng inyong password. Pumili ng sarili ninyong password, na iba rito, upang makapag-sign in."

  override val invitedNote: String =
    "Inimbitahan kayo. Mag-sign in, o magpatuloy bilang bisita nang walang account."

  override val guestNote: String =
    "Magpatuloy nang walang account. Makikita ng nag-imbita sa inyo ang pangalang ilalagay ninyo."

  override val chooseNewPasswordNote: String =
    "Pumili ng bagong password para sa inyong account."

  override val confirmingEmailNote: String =
    "Kinukumpirma ang inyong email address…"

  override val confirmAddressNote: String =
    "Kumpirmahin lamang ang email address na ito kung hiniling ninyong gamitin ito para sa inyong account."

  override val usernameLabel: String = "Username"

  override val recoveryCodeLabel: String = "Recovery code"

  override val passwordLabel: String = "Password"

  override val newPasswordLabel: String = "Bagong password"

  override val emailLabel: String = "Email address"

  override val yourNameLabel: String = "Ang inyong pangalan"

  override val capsLockOn: String = "Naka-on ang Caps Lock."

  override val workingButton: String = "Pinoproseso…"

  override val signInButton: String = "Mag-sign in"

  override val createAccountButton: String = "Gumawa ng account"

  override val resetPasswordButton: String = "I-reset ang password"

  override val choosePasswordButton: String = "Pumili at mag-sign in"

  override val needAccountButton: String = "Kailangan ko ng account"

  override val forgotPasswordButton: String = "Nakalimutan ang password?"

  override val backToSignInButton: String = "Bumalik sa pag-sign in"

  override val sendResetLinkButton: String = "Ipadala ang link"

  override val useRecoveryCodeButton: String =
    "Gumamit na lamang ng recovery code"

  override val useEmailButton: String =
    "Gamitin na lamang ang inyong email address"

  override val continueButton: String = "Magpatuloy"

  override val continueAsGuestButton: String = "Magpatuloy bilang bisita"

  override val confirmAddressButton: String = "Kumpirmahin ang email address"

  override def atLeastCharacters(count: Int): String =
    s"Hindi bababa sa $count character."
