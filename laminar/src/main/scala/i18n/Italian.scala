package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Italian. */
object Italian extends SignInWording:

  override val signInNote: String = "Acceda per continuare."

  override val createAccountNote: String = "Crei un account per iniziare."

  override val useRecoveryCodeNote: String =
    "Usi uno dei Suoi codici di recupero per scegliere una nuova password."

  override val forgotPasswordNote: String =
    "Inserisca l'indirizzo email del Suo account e Le invieremo un link per scegliere una nuova password."

  override val choosePasswordNote: String =
    "La Sua password è stata impostata da qualcun altro. Per accedere, ne scelga una Sua, diversa da quella."

  override val invitedNote: String =
    "Ha ricevuto un invito. Acceda, oppure continui come ospite senza un account."

  override val guestNote: String =
    "Continui senza un account. La persona che ha inviato l'invito vedrà il nome che inserisce."

  override val chooseNewPasswordNote: String =
    "Scelga una nuova password per il Suo account."

  override val confirmingEmailNote: String =
    "Conferma del Suo indirizzo email in corso…"

  override val confirmAddressNote: String =
    "Confermi questo indirizzo email solo se ha chiesto di usarlo per il Suo account."

  override val usernameLabel: String = "Nome utente"

  override val recoveryCodeLabel: String = "Codice di recupero"

  override val passwordLabel: String = "Password"

  override val newPasswordLabel: String = "Nuova password"

  override val emailLabel: String = "Indirizzo email"

  override val yourNameLabel: String = "Il Suo nome"

  override val capsLockOn: String = "Il blocco maiuscole è attivo."

  override val workingButton: String = "Attendere…"

  override val signInButton: String = "Accedi"

  override val createAccountButton: String = "Crea account"

  override val resetPasswordButton: String = "Reimposta la password"

  override val choosePasswordButton: String = "Scegli e accedi"

  override val needAccountButton: String = "Ho bisogno di un account"

  override val forgotPasswordButton: String = "Password dimenticata?"

  override val backToSignInButton: String = "Torna all'accesso"

  override val sendResetLinkButton: String = "Invia link"

  override val useRecoveryCodeButton: String =
    "Usa invece un codice di recupero"

  override val useEmailButton: String = "Usa invece l'indirizzo email"

  override val continueButton: String = "Continua"

  override val continueAsGuestButton: String = "Continua come ospite"

  override val confirmAddressButton: String = "Conferma indirizzo email"

  override def atLeastCharacters(count: Int): String =
    s"Almeno $count caratteri."
