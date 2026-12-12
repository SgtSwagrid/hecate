package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Slovenian. */
object Slovenian extends SignInWording:

  override val signInNote: String = "Za nadaljevanje se prijavite."

  override val createAccountNote: String = "Za začetek ustvarite račun."

  override val useRecoveryCodeNote: String =
    "Z eno od svojih obnovitvenih kod izberite novo geslo."

  override val forgotPasswordNote: String =
    "Vnesite e-poštni naslov svojega računa in poslali vam bomo povezavo za izbiro novega gesla."

  override val choosePasswordNote: String =
    "Vaše geslo je nastavil nekdo drug. Za prijavo izberite svoje, drugačno od njega."

  override val invitedNote: String =
    "Imate povabilo. Prijavite se ali nadaljujte kot gost brez računa."

  override val guestNote: String =
    "Nadaljujte brez računa. Kdor vas je povabil, bo videl ime, ki ga vnesete."

  override val chooseNewPasswordNote: String =
    "Izberite novo geslo za svoj račun."

  override val confirmingEmailNote: String = "Potrjujemo vaš e-poštni naslov…"

  override val confirmAddressNote: String =
    "Ta e-poštni naslov potrdite le, če ste zahtevali, da se uporablja za vaš račun."

  override val usernameLabel: String = "Uporabniško ime"

  override val recoveryCodeLabel: String = "Obnovitvena koda"

  override val passwordLabel: String = "Geslo"

  override val newPasswordLabel: String = "Novo geslo"

  override val emailLabel: String = "E-poštni naslov"

  override val yourNameLabel: String = "Vaše ime"

  override val capsLockOn: String = "Caps Lock je vklopljen."

  override val workingButton: String = "Obdelava…"

  override val signInButton: String = "Prijava"

  override val createAccountButton: String = "Ustvari račun"

  override val resetPasswordButton: String = "Ponastavi geslo"

  override val choosePasswordButton: String = "Izberi in se prijavi"

  override val needAccountButton: String = "Potrebujem račun"

  override val forgotPasswordButton: String = "Ste pozabili geslo?"

  override val backToSignInButton: String = "Nazaj na prijavo"

  override val sendResetLinkButton: String = "Pošlji povezavo"

  override val useRecoveryCodeButton: String =
    "Namesto tega uporabi obnovitveno kodo"

  override val useEmailButton: String = "Namesto tega uporabi e-poštni naslov"

  override val continueButton: String = "Nadaljuj"

  override val continueAsGuestButton: String = "Nadaljuj kot gost"

  override val confirmAddressButton: String = "Potrdi e-poštni naslov"

  override def atLeastCharacters(count: Int): String =
    Language.Slovenian.plural(count) match
      case Plural.One => s"Vsebovati mora vsaj $count znak."
      case Plural.Two => s"Vsebovati mora vsaj $count znaka."
      case Plural.Few => s"Vsebovati mora vsaj $count znake."
      case _          => s"Vsebovati mora vsaj $count znakov."
