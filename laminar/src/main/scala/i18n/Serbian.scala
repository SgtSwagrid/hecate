package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Serbian. */
object Serbian extends SignInWording:

  override val signInNote: String = "Пријавите се да бисте наставили."

  override val createAccountNote: String = "Направите налог да бисте почели."

  override val useRecoveryCodeNote: String =
    "Искористите један од својих кодова за опоравак да бисте изабрали нову лозинку."

  override val forgotPasswordNote: String =
    "Унесите имејл адресу свог налога и послаћемо Вам линк за избор нове лозинке."

  override val choosePasswordNote: String =
    "Вашу лозинку је поставио неко други. Да бисте се пријавили, изаберите своју, другачију од ње."

  override val invitedNote: String =
    "Позвани сте. Пријавите се или наставите као гост, без налога."

  override val guestNote: String =
    "Наставите без налога. Онај ко Вас је позвао видеће име које унесете."

  override val chooseNewPasswordNote: String =
    "Изаберите нову лозинку за свој налог."

  override val confirmingEmailNote: String = "Потврђујемо Вашу имејл адресу…"

  override val confirmAddressNote: String =
    "Потврдите ову имејл адресу само ако сте затражили да се користи за Ваш налог."

  override val usernameLabel: String = "Корисничко име"

  override val recoveryCodeLabel: String = "Код за опоравак"

  override val passwordLabel: String = "Лозинка"

  override val newPasswordLabel: String = "Нова лозинка"

  override val emailLabel: String = "Имејл адреса"

  override val yourNameLabel: String = "Ваше име"

  override val capsLockOn: String = "Caps Lock је укључен."

  override val workingButton: String = "Обрада…"

  override val signInButton: String = "Пријави се"

  override val createAccountButton: String = "Направи налог"

  override val resetPasswordButton: String = "Ресетуј лозинку"

  override val choosePasswordButton: String = "Изабери и пријави се"

  override val needAccountButton: String = "Треба ми налог"

  override val forgotPasswordButton: String = "Заборављена лозинка?"

  override val backToSignInButton: String = "Назад на пријаву"

  override val sendResetLinkButton: String = "Пошаљи линк"

  override val useRecoveryCodeButton: String =
    "Искористи код за опоравак уместо тога"

  override val useEmailButton: String = "Искористи имејл адресу уместо тога"

  override val continueButton: String = "Настави"

  override val continueAsGuestButton: String = "Настави као гост"

  override val confirmAddressButton: String = "Потврди имејл адресу"

  override def atLeastCharacters(count: Int): String =
    Language.Serbian.plural(count) match
      case Plural.One => s"Најмање $count знак."
      case Plural.Few => s"Најмање $count знака."
      case _          => s"Најмање $count знакова."
