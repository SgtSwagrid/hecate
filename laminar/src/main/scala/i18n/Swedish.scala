package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Swedish. */
object Swedish extends SignInWording:

  override val signInNote: String = "Logga in för att fortsätta."

  override val createAccountNote: String = "Skapa ett konto för att börja."

  override val useRecoveryCodeNote: String =
    "Använd en av dina återställningskoder för att välja ett nytt lösenord."

  override val forgotPasswordNote: String =
    "Ange e-postadressen till ditt konto, så skickar vi en länk där du kan välja ett nytt lösenord."

  override val choosePasswordNote: String =
    "Någon annan har satt ditt lösenord. Välj ett eget, som skiljer sig från det, för att logga in."

  override val invitedNote: String =
    "Du har blivit inbjuden. Logga in, eller fortsätt som gäst utan konto."

  override val guestNote: String =
    "Fortsätt utan konto. Den som bjöd in dig ser namnet du anger."

  override val chooseNewPasswordNote: String =
    "Välj ett nytt lösenord för ditt konto."

  override val confirmingEmailNote: String = "Bekräftar din e-postadress…"

  override val confirmAddressNote: String =
    "Bekräfta bara den här e-postadressen om du har bett om att få använda den för ditt konto."

  override val usernameLabel: String = "Användarnamn"

  override val recoveryCodeLabel: String = "Återställningskod"

  override val passwordLabel: String = "Lösenord"

  override val newPasswordLabel: String = "Nytt lösenord"

  override val emailLabel: String = "E-postadress"

  override val yourNameLabel: String = "Ditt namn"

  override val capsLockOn: String = "Caps Lock är på."

  override val workingButton: String = "Arbetar…"

  override val signInButton: String = "Logga in"

  override val createAccountButton: String = "Skapa konto"

  override val resetPasswordButton: String = "Återställ lösenord"

  override val choosePasswordButton: String = "Välj och logga in"

  override val needAccountButton: String = "Jag behöver ett konto"

  override val forgotPasswordButton: String = "Glömt lösenordet?"

  override val backToSignInButton: String = "Tillbaka till inloggningen"

  override val sendResetLinkButton: String = "Skicka länk"

  override val useRecoveryCodeButton: String =
    "Använd en återställningskod i stället"

  override val useEmailButton: String = "Använd e-postadressen i stället"

  override val continueButton: String = "Fortsätt"

  override val continueAsGuestButton: String = "Fortsätt som gäst"

  override val confirmAddressButton: String = "Bekräfta e-postadress"

  override def atLeastCharacters(count: Int): String = s"Minst $count tecken."
