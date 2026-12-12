package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Romanian. */
object Romanian extends SignInWording:

  override val signInNote: String = "Conectați-vă pentru a continua."

  override val createAccountNote: String = "Creați un cont pentru a începe."

  override val useRecoveryCodeNote: String =
    "Folosiți unul dintre codurile de recuperare pentru a alege o parolă nouă."

  override val forgotPasswordNote: String =
    "Introduceți adresa de e-mail a contului dumneavoastră și vă vom trimite un link pentru a alege o parolă nouă."

  override val choosePasswordNote: String =
    "Parola dumneavoastră a fost setată de altcineva. Alegeți una proprie, diferită de aceasta, pentru a vă conecta."

  override val invitedNote: String =
    "Ați primit o invitație. Conectați-vă sau continuați ca invitat, fără cont."

  override val guestNote: String =
    "Continuați fără cont. Persoana care v-a invitat va vedea numele pe care îl introduceți."

  override val chooseNewPasswordNote: String =
    "Alegeți o parolă nouă pentru contul dumneavoastră."

  override val confirmingEmailNote: String =
    "Se confirmă adresa dumneavoastră de e-mail…"

  override val confirmAddressNote: String =
    "Confirmați această adresă de e-mail numai dacă ați cerut să o folosiți pentru contul dumneavoastră."

  override val usernameLabel: String = "Nume de utilizator"

  override val recoveryCodeLabel: String = "Cod de recuperare"

  override val passwordLabel: String = "Parolă"

  override val newPasswordLabel: String = "Parolă nouă"

  override val emailLabel: String = "Adresă de e-mail"

  override val yourNameLabel: String = "Numele dumneavoastră"

  override val capsLockOn: String = "Caps Lock este activat."

  override val workingButton: String = "Se procesează…"

  override val signInButton: String = "Conectare"

  override val createAccountButton: String = "Creați un cont"

  override val resetPasswordButton: String = "Resetați parola"

  override val choosePasswordButton: String = "Alegeți și conectați-vă"

  override val needAccountButton: String = "Am nevoie de un cont"

  override val forgotPasswordButton: String = "Ați uitat parola?"

  override val backToSignInButton: String = "Înapoi la conectare"

  override val sendResetLinkButton: String = "Trimiteți linkul"

  override val useRecoveryCodeButton: String =
    "Folosiți în schimb un cod de recuperare"

  override val useEmailButton: String = "Folosiți în schimb adresa de e-mail"

  override val continueButton: String = "Continuați"

  override val continueAsGuestButton: String = "Continuați ca invitat"

  override val confirmAddressButton: String = "Confirmați adresa de e-mail"

  override def atLeastCharacters(count: Int): String =
    Language.Romanian.plural(count) match
      case Plural.One => s"Cel puțin $count caracter."
      case Plural.Few => s"Cel puțin $count caractere."
      case _          => s"Cel puțin $count de caractere."
