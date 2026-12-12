package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Norwegian. */
object Norwegian extends SignInWording:

  override val signInNote: String = "Logg inn for å fortsette."

  override val createAccountNote: String = "Opprett en konto for å begynne."

  override val useRecoveryCodeNote: String =
    "Bruk en av gjenopprettingskodene dine for å velge et nytt passord."

  override val forgotPasswordNote: String =
    "Skriv inn e-postadressen til kontoen din, så sender vi deg en lenke for å velge et nytt passord."

  override val choosePasswordNote: String =
    "Noen andre har satt passordet ditt. Velg ditt eget, som er forskjellig fra det, for å logge inn."

  override val invitedNote: String =
    "Du er invitert. Logg inn, eller fortsett som gjest uten konto."

  override val guestNote: String =
    "Fortsett uten konto. Den som inviterte deg, ser navnet du oppgir."

  override val chooseNewPasswordNote: String =
    "Velg et nytt passord for kontoen din."

  override val confirmingEmailNote: String = "Bekrefter e-postadressen din…"

  override val confirmAddressNote: String =
    "Bekreft denne e-postadressen bare hvis du har bedt om å bruke den for kontoen din."

  override val usernameLabel: String = "Brukernavn"

  override val recoveryCodeLabel: String = "Gjenopprettingskode"

  override val passwordLabel: String = "Passord"

  override val newPasswordLabel: String = "Nytt passord"

  override val emailLabel: String = "E-postadresse"

  override val yourNameLabel: String = "Navnet ditt"

  override val capsLockOn: String = "Caps Lock er på."

  override val workingButton: String = "Arbeider…"

  override val signInButton: String = "Logg inn"

  override val createAccountButton: String = "Opprett konto"

  override val resetPasswordButton: String = "Tilbakestill passord"

  override val choosePasswordButton: String = "Velg og logg inn"

  override val needAccountButton: String = "Jeg trenger en konto"

  override val forgotPasswordButton: String = "Glemt passordet?"

  override val backToSignInButton: String = "Tilbake til innlogging"

  override val sendResetLinkButton: String = "Send lenke"

  override val useRecoveryCodeButton: String =
    "Bruk en gjenopprettingskode i stedet"

  override val useEmailButton: String = "Bruk e-postadressen i stedet"

  override val continueButton: String = "Fortsett"

  override val continueAsGuestButton: String = "Fortsett som gjest"

  override val confirmAddressButton: String = "Bekreft e-postadresse"

  override def atLeastCharacters(count: Int): String = s"Minst $count tegn."
