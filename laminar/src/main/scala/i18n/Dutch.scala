package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Dutch. */
object Dutch extends SignInWording:

  override val signInNote: String = "Meld u aan om verder te gaan."

  override val createAccountNote: String =
    "Maak een account aan om te beginnen."

  override val useRecoveryCodeNote: String =
    "Gebruik een van uw herstelcodes om een nieuw wachtwoord te kiezen."

  override val forgotPasswordNote: String =
    "Vul het e-mailadres van uw account in, dan sturen we u een link om een nieuw wachtwoord te kiezen."

  override val choosePasswordNote: String =
    "Iemand anders heeft uw wachtwoord ingesteld. Kies een eigen wachtwoord, anders dan dat, om u aan te melden."

  override val invitedNote: String =
    "U bent uitgenodigd. Meld u aan, of ga als gast verder zonder account."

  override val guestNote: String =
    "Ga verder zonder account. Wie u heeft uitgenodigd, ziet de naam die u invoert."

  override val chooseNewPasswordNote: String =
    "Kies een nieuw wachtwoord voor uw account."

  override val confirmingEmailNote: String = "Uw e-mailadres wordt bevestigd…"

  override val confirmAddressNote: String =
    "Bevestig dit e-mailadres alleen als u hebt gevraagd om het voor uw account te gebruiken."

  override val usernameLabel: String = "Gebruikersnaam"

  override val recoveryCodeLabel: String = "Herstelcode"

  override val passwordLabel: String = "Wachtwoord"

  override val newPasswordLabel: String = "Nieuw wachtwoord"

  override val emailLabel: String = "E-mailadres"

  override val yourNameLabel: String = "Uw naam"

  override val capsLockOn: String = "Caps Lock staat aan."

  override val workingButton: String = "Bezig…"

  override val signInButton: String = "Aanmelden"

  override val createAccountButton: String = "Account aanmaken"

  override val resetPasswordButton: String = "Wachtwoord opnieuw instellen"

  override val choosePasswordButton: String = "Kiezen en aanmelden"

  override val needAccountButton: String = "Ik heb een account nodig"

  override val forgotPasswordButton: String = "Wachtwoord vergeten?"

  override val backToSignInButton: String = "Terug naar aanmelden"

  override val sendResetLinkButton: String = "Link versturen"

  override val useRecoveryCodeButton: String =
    "In plaats daarvan een herstelcode gebruiken"

  override val useEmailButton: String =
    "In plaats daarvan uw e-mailadres gebruiken"

  override val continueButton: String = "Doorgaan"

  override val continueAsGuestButton: String = "Doorgaan als gast"

  override val confirmAddressButton: String = "E-mailadres bevestigen"

  override def atLeastCharacters(count: Int): String =
    s"Minstens $count tekens."
