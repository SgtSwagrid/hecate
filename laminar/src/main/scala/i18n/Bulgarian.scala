package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Bulgarian. */
object Bulgarian extends SignInWording:

  override val signInNote: String = "Влезте, за да продължите."

  override val createAccountNote: String = "Създайте профил, за да започнете."

  override val useRecoveryCodeNote: String =
    "Използвайте един от кодовете си за възстановяване, за да изберете нова парола."

  override val forgotPasswordNote: String =
    "Въведете имейл адреса на профила си и ще ви изпратим линк, за да изберете нова парола."

  override val choosePasswordNote: String =
    "Паролата ви е зададена от някой друг. За да влезете, изберете своя собствена парола, различна от нея."

  override val invitedNote: String =
    "Поканени сте. Влезте или продължете като гост без профил."

  override val guestNote: String =
    "Продължете без профил. Който ви е поканил, ще вижда името, което въведете."

  override val chooseNewPasswordNote: String =
    "Изберете нова парола за профила си."

  override val confirmingEmailNote: String = "Потвърждаване на имейл адреса…"

  override val confirmAddressNote: String =
    "Потвърдете този имейл адрес само ако сте поискали да го използвате за профила си."

  override val usernameLabel: String = "Потребителско име"

  override val recoveryCodeLabel: String = "Код за възстановяване"

  override val passwordLabel: String = "Парола"

  override val newPasswordLabel: String = "Нова парола"

  override val emailLabel: String = "Имейл адрес"

  override val yourNameLabel: String = "Вашето име"

  override val capsLockOn: String = "Caps Lock е включен."

  override val workingButton: String = "Обработва се…"

  override val signInButton: String = "Вход"

  override val createAccountButton: String = "Създаване на профил"

  override val resetPasswordButton: String = "Възстановяване на паролата"

  override val choosePasswordButton: String = "Избор на парола и вход"

  override val needAccountButton: String = "Нямам профил"

  override val forgotPasswordButton: String = "Забравена парола?"

  override val backToSignInButton: String = "Обратно към входа"

  override val sendResetLinkButton: String = "Изпращане на линк"

  override val useRecoveryCodeButton: String =
    "Използване на код за възстановяване"

  override val useEmailButton: String = "Използване на имейл адреса"

  override val continueButton: String = "Продължаване"

  override val continueAsGuestButton: String = "Продължаване като гост"

  override val confirmAddressButton: String = "Потвърждаване на имейл адреса"

  override def atLeastCharacters(count: Int): String =
    Language.Bulgarian.plural(count) match
      case Plural.One => s"Поне $count знак."
      case _          => s"Поне $count знака."
