package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Polish. */
object Polish extends SignInWording:

  override val signInNote: String = "Zaloguj się, aby kontynuować."

  override val createAccountNote: String = "Załóż konto, aby zacząć."

  override val useRecoveryCodeNote: String =
    "Użyj jednego ze swoich kodów odzyskiwania, aby ustawić nowe hasło."

  override val forgotPasswordNote: String =
    "Wpisz adres e-mail swojego konta, a wyślemy ci link do ustawienia nowego hasła."

  override val choosePasswordNote: String =
    "Twoje hasło ustawił ktoś inny. Aby się zalogować, wybierz własne, inne niż obecne."

  override val invitedNote: String =
    "Masz zaproszenie. Zaloguj się albo kontynuuj jako gość, bez konta."

  override val guestNote: String =
    "Kontynuuj bez konta. Osoba, która cię zaprosiła, zobaczy imię, które wpiszesz."

  override val chooseNewPasswordNote: String =
    "Ustaw nowe hasło do swojego konta."

  override val confirmingEmailNote: String = "Potwierdzanie adresu e-mail…"

  override val confirmAddressNote: String =
    "Potwierdź ten adres e-mail tylko wtedy, gdy prośba o używanie go dla twojego konta pochodzi od ciebie."

  override val usernameLabel: String = "Nazwa użytkownika"

  override val recoveryCodeLabel: String = "Kod odzyskiwania"

  override val passwordLabel: String = "Hasło"

  override val newPasswordLabel: String = "Nowe hasło"

  override val emailLabel: String = "Adres e-mail"

  override val yourNameLabel: String = "Twoje imię"

  override val capsLockOn: String = "Caps Lock jest włączony."

  override val workingButton: String = "Przetwarzanie…"

  override val signInButton: String = "Zaloguj się"

  override val createAccountButton: String = "Załóż konto"

  override val resetPasswordButton: String = "Zresetuj hasło"

  override val choosePasswordButton: String = "Wybierz hasło i zaloguj się"

  override val needAccountButton: String = "Potrzebuję konta"

  override val forgotPasswordButton: String = "Nie pamiętasz hasła?"

  override val backToSignInButton: String = "Wróć do logowania"

  override val sendResetLinkButton: String = "Wyślij link"

  override val useRecoveryCodeButton: String =
    "Użyj zamiast tego kodu odzyskiwania"

  override val useEmailButton: String = "Użyj zamiast tego adresu e-mail"

  override val continueButton: String = "Kontynuuj"

  override val continueAsGuestButton: String = "Kontynuuj jako gość"

  override val confirmAddressButton: String = "Potwierdź adres e-mail"

  override def atLeastCharacters(count: Int): String =
    Language.Polish.plural(count) match
      case Plural.One => s"Co najmniej $count znak."
      case Plural.Few => s"Co najmniej $count znaki."
      case _          => s"Co najmniej $count znaków."
