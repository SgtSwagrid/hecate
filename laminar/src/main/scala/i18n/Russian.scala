package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Russian. */
object Russian extends SignInWording:

  override val signInNote: String = "Войдите, чтобы продолжить."

  override val createAccountNote: String =
    "Создайте учётную запись, чтобы начать."

  override val useRecoveryCodeNote: String =
    "Воспользуйтесь одним из своих кодов восстановления, чтобы задать новый пароль."

  override val forgotPasswordNote: String =
    "Введите адрес электронной почты своей учётной записи, и мы пришлём вам ссылку, чтобы задать новый пароль."

  override val choosePasswordNote: String =
    "Ваш пароль задал кто-то другой. Чтобы войти, задайте собственный пароль, отличный от него."

  override val invitedNote: String =
    "Вас пригласили. Войдите или продолжите как гость без учётной записи."

  override val guestNote: String =
    "Продолжите без учётной записи. Тот, кто вас пригласил, увидит имя, которое вы укажете."

  override val chooseNewPasswordNote: String =
    "Задайте новый пароль для своей учётной записи."

  override val confirmingEmailNote: String =
    "Подтверждение адреса электронной почты…"

  override val confirmAddressNote: String =
    "Подтвердите этот адрес электронной почты, только если вы просили использовать его для своей учётной записи."

  override val usernameLabel: String = "Имя пользователя"

  override val recoveryCodeLabel: String = "Код восстановления"

  override val passwordLabel: String = "Пароль"

  override val newPasswordLabel: String = "Новый пароль"

  override val emailLabel: String = "Адрес электронной почты"

  override val yourNameLabel: String = "Ваше имя"

  override val capsLockOn: String = "Включён Caps Lock."

  override val workingButton: String = "Подождите…"

  override val signInButton: String = "Войти"

  override val createAccountButton: String = "Создать учётную запись"

  override val resetPasswordButton: String = "Сбросить пароль"

  override val choosePasswordButton: String = "Задать пароль и войти"

  override val needAccountButton: String = "Мне нужна учётная запись"

  override val forgotPasswordButton: String = "Забыли пароль?"

  override val backToSignInButton: String = "Назад ко входу"

  override val sendResetLinkButton: String = "Отправить ссылку"

  override val useRecoveryCodeButton: String = "Использовать код восстановления"

  override val useEmailButton: String = "Использовать адрес электронной почты"

  override val continueButton: String = "Продолжить"

  override val continueAsGuestButton: String = "Продолжить как гость"

  override val confirmAddressButton: String =
    "Подтвердить адрес электронной почты"

  override def atLeastCharacters(count: Int): String =
    Language.Russian.plural(count) match
      case Plural.One => s"Не менее $count символа."
      case _          => s"Не менее $count символов."
