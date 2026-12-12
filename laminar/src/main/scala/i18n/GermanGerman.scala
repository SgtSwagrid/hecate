package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in German German. */
object GermanGerman extends SignInWording:

  override val signInNote: String = "Melden Sie sich an, um fortzufahren."

  override val createAccountNote: String =
    "Legen Sie ein Konto an, um zu beginnen."

  override val useRecoveryCodeNote: String =
    "Verwenden Sie einen Ihrer Wiederherstellungscodes, um ein neues Passwort zu wählen."

  override val forgotPasswordNote: String =
    "Geben Sie die E-Mail-Adresse Ihres Kontos ein, dann senden wir Ihnen einen Link, mit dem Sie ein neues Passwort wählen können."

  override val choosePasswordNote: String =
    "Jemand anderes hat Ihr Passwort festgelegt. Wählen Sie ein eigenes, das sich davon unterscheidet, um sich anzumelden."

  override val invitedNote: String =
    "Sie wurden eingeladen. Melden Sie sich an, oder fahren Sie ohne Konto als Gast fort."

  override val guestNote: String =
    "Fahren Sie ohne Konto fort. Wer Sie eingeladen hat, sieht den Namen, den Sie eingeben."

  override val chooseNewPasswordNote: String =
    "Wählen Sie ein neues Passwort für Ihr Konto."

  override val confirmingEmailNote: String =
    "Ihre E-Mail-Adresse wird bestätigt…"

  override val confirmAddressNote: String =
    "Bestätigen Sie diese E-Mail-Adresse nur, wenn Sie darum gebeten haben, sie für Ihr Konto zu verwenden."

  override val usernameLabel: String = "Benutzername"

  override val recoveryCodeLabel: String = "Wiederherstellungscode"

  override val passwordLabel: String = "Passwort"

  override val newPasswordLabel: String = "Neues Passwort"

  override val emailLabel: String = "E-Mail-Adresse"

  override val yourNameLabel: String = "Ihr Name"

  override val capsLockOn: String = "Die Feststelltaste ist aktiviert."

  override val workingButton: String = "Bitte warten…"

  override val signInButton: String = "Anmelden"

  override val createAccountButton: String = "Konto anlegen"

  override val resetPasswordButton: String = "Passwort zurücksetzen"

  override val choosePasswordButton: String = "Wählen und anmelden"

  override val needAccountButton: String = "Ich benötige ein Konto"

  override val forgotPasswordButton: String = "Passwort vergessen?"

  override val backToSignInButton: String = "Zurück zur Anmeldung"

  override val sendResetLinkButton: String = "Link senden"

  override val useRecoveryCodeButton: String =
    "Stattdessen einen Wiederherstellungscode verwenden"

  override val useEmailButton: String =
    "Stattdessen Ihre E-Mail-Adresse verwenden"

  override val continueButton: String = "Weiter"

  override val continueAsGuestButton: String = "Als Gast fortfahren"

  override val confirmAddressButton: String = "E-Mail-Adresse bestätigen"

  override def atLeastCharacters(count: Int): String =
    s"Mindestens $count Zeichen."
