package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Slovak. */
object Slovak extends SignInWording:

  override val signInNote: String = "Prihláste sa a pokračujte."

  override val createAccountNote: String = "Na začiatok si vytvorte účet."

  override val useRecoveryCodeNote: String =
    "Použite jeden zo svojich obnovovacích kódov a zvoľte si nové heslo."

  override val forgotPasswordNote: String =
    "Zadajte e-mailovú adresu svojho účtu a pošleme vám odkaz, cez ktorý si zvolíte nové heslo."

  override val choosePasswordNote: String =
    "Vaše heslo nastavil niekto iný. Na prihlásenie si zvoľte vlastné, iné ako toto."

  override val invitedNote: String =
    "Máte pozvánku. Prihláste sa alebo pokračujte ako hosť bez účtu."

  override val guestNote: String =
    "Pokračujte bez účtu. Ten, kto vás pozval, uvidí meno, ktoré zadáte."

  override val chooseNewPasswordNote: String =
    "Zvoľte si nové heslo k svojmu účtu."

  override val confirmingEmailNote: String =
    "Potvrdzuje sa vaša e-mailová adresa…"

  override val confirmAddressNote: String =
    "Túto e-mailovú adresu potvrďte, len ak ste o jej použitie pre svoj účet požiadali vy."

  override val usernameLabel: String = "Používateľské meno"

  override val recoveryCodeLabel: String = "Obnovovací kód"

  override val passwordLabel: String = "Heslo"

  override val newPasswordLabel: String = "Nové heslo"

  override val emailLabel: String = "E-mailová adresa"

  override val yourNameLabel: String = "Vaše meno"

  override val capsLockOn: String = "Je zapnutý Caps Lock."

  override val workingButton: String = "Spracúva sa…"

  override val signInButton: String = "Prihlásiť sa"

  override val createAccountButton: String = "Vytvoriť účet"

  override val resetPasswordButton: String = "Obnoviť heslo"

  override val choosePasswordButton: String = "Zvoliť a prihlásiť sa"

  override val needAccountButton: String = "Potrebujem účet"

  override val forgotPasswordButton: String = "Zabudnuté heslo?"

  override val backToSignInButton: String = "Späť na prihlásenie"

  override val sendResetLinkButton: String = "Poslať odkaz"

  override val useRecoveryCodeButton: String = "Použiť radšej obnovovací kód"

  override val useEmailButton: String = "Použiť radšej e-mailovú adresu"

  override val continueButton: String = "Pokračovať"

  override val continueAsGuestButton: String = "Pokračovať ako hosť"

  override val confirmAddressButton: String = "Potvrdiť e-mailovú adresu"

  override def atLeastCharacters(count: Int): String =
    Language.Slovak.plural(count) match
      case Plural.One => s"Aspoň $count znak."
      case Plural.Few => s"Aspoň $count znaky."
      case _          => s"Aspoň $count znakov."
