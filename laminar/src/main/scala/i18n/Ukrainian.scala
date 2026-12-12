package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Ukrainian. */
object Ukrainian extends SignInWording:

  override val signInNote: String = "Увійдіть, щоб продовжити."

  override val createAccountNote: String =
    "Створіть обліковий запис, щоб почати."

  override val useRecoveryCodeNote: String =
    "Скористайтеся одним зі своїх кодів відновлення, щоб задати новий пароль."

  override val forgotPasswordNote: String =
    "Введіть адресу електронної пошти свого облікового запису, і ми надішлемо вам посилання, щоб задати новий пароль."

  override val choosePasswordNote: String =
    "Ваш пароль задав хтось інший. Щоб увійти, задайте власний пароль, відмінний від нього."

  override val invitedNote: String =
    "Вас запросили. Увійдіть або продовжте як гість без облікового запису."

  override val guestNote: String =
    "Продовжте без облікового запису. Той, хто вас запросив, бачитиме ім’я, яке ви вкажете."

  override val chooseNewPasswordNote: String =
    "Задайте новий пароль для свого облікового запису."

  override val confirmingEmailNote: String =
    "Підтвердження адреси електронної пошти…"

  override val confirmAddressNote: String =
    "Підтвердьте цю адресу електронної пошти, лише якщо ви просили використовувати її для свого облікового запису."

  override val usernameLabel: String = "Ім’я користувача"

  override val recoveryCodeLabel: String = "Код відновлення"

  override val passwordLabel: String = "Пароль"

  override val newPasswordLabel: String = "Новий пароль"

  override val emailLabel: String = "Адреса електронної пошти"

  override val yourNameLabel: String = "Ваше ім’я"

  override val capsLockOn: String = "Увімкнено Caps Lock."

  override val workingButton: String = "Зачекайте…"

  override val signInButton: String = "Увійти"

  override val createAccountButton: String = "Створити обліковий запис"

  override val resetPasswordButton: String = "Скинути пароль"

  override val choosePasswordButton: String = "Задати пароль і увійти"

  override val needAccountButton: String = "Мені потрібен обліковий запис"

  override val forgotPasswordButton: String = "Забули пароль?"

  override val backToSignInButton: String = "Назад до входу"

  override val sendResetLinkButton: String = "Надіслати посилання"

  override val useRecoveryCodeButton: String = "Скористатися кодом відновлення"

  override val useEmailButton: String = "Скористатися адресою електронної пошти"

  override val continueButton: String = "Продовжити"

  override val continueAsGuestButton: String = "Продовжити як гість"

  override val confirmAddressButton: String =
    "Підтвердити адресу електронної пошти"

  override def atLeastCharacters(count: Int): String =
    Language.Ukrainian.plural(count) match
      case Plural.One => s"Щонайменше $count символ."
      case Plural.Few => s"Щонайменше $count символи."
      case _          => s"Щонайменше $count символів."
