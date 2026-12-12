package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Czech. */
object Czech extends SignInWording:

  override val signInNote: String = "Pokračujte přihlášením."

  override val createAccountNote: String = "Začněte vytvořením účtu."

  override val useRecoveryCodeNote: String =
    "Použijte jeden ze svých obnovovacích kódů a zvolte si nové heslo."

  override val forgotPasswordNote: String =
    "Zadejte e-mailovou adresu svého účtu a pošleme vám odkaz, přes který si zvolíte nové heslo."

  override val choosePasswordNote: String =
    "Vaše heslo nastavil někdo jiný. Pro přihlášení si zvolte vlastní, jiné než toto."

  override val invitedNote: String =
    "Máte pozvánku. Přihlaste se, nebo pokračujte jako host bez účtu."

  override val guestNote: String =
    "Pokračujte bez účtu. Ten, kdo vás pozval, uvidí jméno, které zadáte."

  override val chooseNewPasswordNote: String =
    "Zvolte si nové heslo ke svému účtu."

  override val confirmingEmailNote: String =
    "Vaše e-mailová adresa se potvrzuje…"

  override val confirmAddressNote: String =
    "Tuto e-mailovou adresu potvrďte, jen pokud jste o její použití pro svůj účet požádali vy."

  override val usernameLabel: String = "Uživatelské jméno"

  override val recoveryCodeLabel: String = "Obnovovací kód"

  override val passwordLabel: String = "Heslo"

  override val newPasswordLabel: String = "Nové heslo"

  override val emailLabel: String = "E-mailová adresa"

  override val yourNameLabel: String = "Vaše jméno"

  override val capsLockOn: String = "Je zapnutý Caps Lock."

  override val workingButton: String = "Zpracovává se…"

  override val signInButton: String = "Přihlásit se"

  override val createAccountButton: String = "Vytvořit účet"

  override val resetPasswordButton: String = "Obnovit heslo"

  override val choosePasswordButton: String = "Zvolit a přihlásit se"

  override val needAccountButton: String = "Potřebuji účet"

  override val forgotPasswordButton: String = "Zapomenuté heslo?"

  override val backToSignInButton: String = "Zpět k přihlášení"

  override val sendResetLinkButton: String = "Poslat odkaz"

  override val useRecoveryCodeButton: String = "Použít raději obnovovací kód"

  override val useEmailButton: String = "Použít raději e-mailovou adresu"

  override val continueButton: String = "Pokračovat"

  override val continueAsGuestButton: String = "Pokračovat jako host"

  override val confirmAddressButton: String = "Potvrdit e-mailovou adresu"

  override def atLeastCharacters(count: Int): String =
    Language.Czech.plural(count) match
      case Plural.One => s"Aspoň $count znak."
      case Plural.Few => s"Aspoň $count znaky."
      case _          => s"Aspoň $count znaků."
