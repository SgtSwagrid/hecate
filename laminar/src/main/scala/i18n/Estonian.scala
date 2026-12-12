package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Estonian. */
object Estonian extends SignInWording:

  override val signInNote: String = "Jätkamiseks logige sisse."

  override val createAccountNote: String = "Alustamiseks looge konto."

  override val useRecoveryCodeNote: String =
    "Uue parooli valimiseks kasutage üht oma taastekoodidest."

  override val forgotPasswordNote: String =
    "Sisestage oma konto e-posti aadress ja me saadame teile lingi, millega saate valida uue parooli."

  override val choosePasswordNote: String =
    "Teie parooli määras keegi teine. Sisselogimiseks valige oma parool, mis erineb sellest."

  override val invitedNote: String =
    "Teid on kutsutud. Logige sisse või jätkake külalisena ilma kontota."

  override val guestNote: String =
    "Jätkake ilma kontota. See, kes teid kutsus, näeb nime, mille sisestate."

  override val chooseNewPasswordNote: String = "Valige oma kontole uus parool."

  override val confirmingEmailNote: String =
    "Teie e-posti aadressi kinnitamine…"

  override val confirmAddressNote: String =
    "Kinnitage see e-posti aadress ainult siis, kui palusite seda oma konto jaoks kasutada."

  override val usernameLabel: String = "Kasutajanimi"

  override val recoveryCodeLabel: String = "Taastekood"

  override val passwordLabel: String = "Parool"

  override val newPasswordLabel: String = "Uus parool"

  override val emailLabel: String = "E-posti aadress"

  override val yourNameLabel: String = "Teie nimi"

  override val capsLockOn: String = "Caps Lock on sees."

  override val workingButton: String = "Töötlemine…"

  override val signInButton: String = "Logi sisse"

  override val createAccountButton: String = "Loo konto"

  override val resetPasswordButton: String = "Lähtesta parool"

  override val choosePasswordButton: String = "Vali ja logi sisse"

  override val needAccountButton: String = "Mul on vaja kontot"

  override val forgotPasswordButton: String = "Unustasite parooli?"

  override val backToSignInButton: String = "Tagasi sisselogimise juurde"

  override val sendResetLinkButton: String = "Saada link"

  override val useRecoveryCodeButton: String = "Kasuta hoopis taastekoodi"

  override val useEmailButton: String = "Kasuta hoopis e-posti aadressi"

  override val continueButton: String = "Jätka"

  override val continueAsGuestButton: String = "Jätka külalisena"

  override val confirmAddressButton: String = "Kinnita e-posti aadress"

  override def atLeastCharacters(count: Int): String =
    Language.Estonian.plural(count) match
      case Plural.One => s"Vähemalt $count tähemärk."
      case _          => s"Vähemalt $count tähemärki."
