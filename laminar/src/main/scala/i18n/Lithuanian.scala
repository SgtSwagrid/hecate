package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Lithuanian. */
object Lithuanian extends SignInWording:

  override val signInNote: String = "Prisijunkite, kad galėtumėte tęsti."

  override val createAccountNote: String =
    "Susikurkite paskyrą, kad galėtumėte pradėti."

  override val useRecoveryCodeNote: String =
    "Panaudokite vieną iš savo atkūrimo kodų ir pasirinkite naują slaptažodį."

  override val forgotPasswordNote: String =
    "Įveskite savo paskyros el. pašto adresą ir atsiųsime jums nuorodą naujam slaptažodžiui pasirinkti."

  override val choosePasswordNote: String =
    "Jūsų slaptažodį nustatė kažkas kitas. Kad prisijungtumėte, pasirinkite savo slaptažodį, kitokį nei šis."

  override val invitedNote: String =
    "Jus pakvietė. Prisijunkite arba tęskite kaip svečias be paskyros."

  override val guestNote: String =
    "Tęskite be paskyros. Tas, kas jus pakvietė, matys vardą, kurį įvesite."

  override val chooseNewPasswordNote: String =
    "Pasirinkite naują savo paskyros slaptažodį."

  override val confirmingEmailNote: String =
    "Tvirtinamas jūsų el. pašto adresas…"

  override val confirmAddressNote: String =
    "Patvirtinkite šį el. pašto adresą, tik jei prašėte jį naudoti savo paskyrai."

  override val usernameLabel: String = "Naudotojo vardas"

  override val recoveryCodeLabel: String = "Atkūrimo kodas"

  override val passwordLabel: String = "Slaptažodis"

  override val newPasswordLabel: String = "Naujas slaptažodis"

  override val emailLabel: String = "El. pašto adresas"

  override val yourNameLabel: String = "Jūsų vardas"

  override val capsLockOn: String = "Įjungtas Caps Lock."

  override val workingButton: String = "Vykdoma…"

  override val signInButton: String = "Prisijungti"

  override val createAccountButton: String = "Sukurti paskyrą"

  override val resetPasswordButton: String = "Atkurti slaptažodį"

  override val choosePasswordButton: String = "Pasirinkti ir prisijungti"

  override val needAccountButton: String = "Man reikia paskyros"

  override val forgotPasswordButton: String = "Pamiršote slaptažodį?"

  override val backToSignInButton: String = "Grįžti į prisijungimą"

  override val sendResetLinkButton: String = "Siųsti nuorodą"

  override val useRecoveryCodeButton: String = "Verčiau naudoti atkūrimo kodą"

  override val useEmailButton: String = "Verčiau naudoti el. pašto adresą"

  override val continueButton: String = "Tęsti"

  override val continueAsGuestButton: String = "Tęsti kaip svečias"

  override val confirmAddressButton: String = "Patvirtinti el. pašto adresą"

  override def atLeastCharacters(count: Int): String =
    Language.Lithuanian.plural(count) match
      case Plural.One => s"Bent $count simbolis."
      case Plural.Few => s"Bent $count simboliai."
      case _          => s"Bent $count simbolių."
