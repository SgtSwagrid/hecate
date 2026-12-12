package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Croatian. */
object Croatian extends SignInWording:

  override val signInNote: String = "Prijavite se za nastavak."

  override val createAccountNote: String = "Za početak izradite račun."

  override val useRecoveryCodeNote: String =
    "Upotrijebite jedan od svojih kodova za oporavak da biste odabrali novu lozinku."

  override val forgotPasswordNote: String =
    "Upišite adresu e-pošte svojeg računa i poslat ćemo Vam poveznicu za odabir nove lozinke."

  override val choosePasswordNote: String =
    "Vašu je lozinku postavio netko drugi. Za prijavu odaberite vlastitu, drukčiju od nje."

  override val invitedNote: String =
    "Pozvani ste. Prijavite se ili nastavite kao gost, bez računa."

  override val guestNote: String =
    "Nastavite bez računa. Onaj tko Vas je pozvao vidjet će ime koje unesete."

  override val chooseNewPasswordNote: String =
    "Odaberite novu lozinku za svoj račun."

  override val confirmingEmailNote: String = "Potvrđujemo Vašu adresu e-pošte…"

  override val confirmAddressNote: String =
    "Potvrdite ovu adresu e-pošte samo ako ste zatražili da se koristi za Vaš račun."

  override val usernameLabel: String = "Korisničko ime"

  override val recoveryCodeLabel: String = "Kod za oporavak"

  override val passwordLabel: String = "Lozinka"

  override val newPasswordLabel: String = "Nova lozinka"

  override val emailLabel: String = "Adresa e-pošte"

  override val yourNameLabel: String = "Vaše ime"

  override val capsLockOn: String = "Caps Lock je uključen."

  override val workingButton: String = "Obrada…"

  override val signInButton: String = "Prijava"

  override val createAccountButton: String = "Izradi račun"

  override val resetPasswordButton: String = "Ponovno postavi lozinku"

  override val choosePasswordButton: String = "Odaberi i prijavi se"

  override val needAccountButton: String = "Trebam račun"

  override val forgotPasswordButton: String = "Zaboravljena lozinka?"

  override val backToSignInButton: String = "Natrag na prijavu"

  override val sendResetLinkButton: String = "Pošalji poveznicu"

  override val useRecoveryCodeButton: String =
    "Umjesto toga upotrijebi kod za oporavak"

  override val useEmailButton: String = "Umjesto toga upotrijebi adresu e-pošte"

  override val continueButton: String = "Nastavi"

  override val continueAsGuestButton: String = "Nastavi kao gost"

  override val confirmAddressButton: String = "Potvrdi adresu e-pošte"

  override def atLeastCharacters(count: Int): String =
    Language.Croatian.plural(count) match
      case Plural.One => s"Najmanje $count znak."
      case Plural.Few => s"Najmanje $count znaka."
      case _          => s"Najmanje $count znakova."
