package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Latvian. */
object Latvian extends SignInWording:

  override val signInNote: String = "Pieslēdzieties, lai turpinātu."

  override val createAccountNote: String = "Izveidojiet kontu, lai sāktu."

  override val useRecoveryCodeNote: String =
    "Izmantojiet kādu no saviem atkopšanas kodiem, lai izvēlētos jaunu paroli."

  override val forgotPasswordNote: String =
    "Ievadiet sava konta e-pasta adresi, un mēs jums nosūtīsim saiti, lai izvēlētos jaunu paroli."

  override val choosePasswordNote: String =
    "Jūsu paroli iestatīja kāds cits. Lai pieslēgtos, izvēlieties savu paroli, kas atšķiras no šīs."

  override val invitedNote: String =
    "Jums ir ielūgums. Pieslēdzieties vai turpiniet kā viesis bez konta."

  override val guestNote: String =
    "Turpiniet bez konta. Tas, kurš jūs ielūdza, redzēs vārdu, ko ievadīsiet."

  override val chooseNewPasswordNote: String =
    "Izvēlieties jaunu paroli savam kontam."

  override val confirmingEmailNote: String = "Apstiprinām jūsu e-pasta adresi…"

  override val confirmAddressNote: String =
    "Apstipriniet šo e-pasta adresi tikai tad, ja jūs lūdzāt to izmantot savam kontam."

  override val usernameLabel: String = "Lietotājvārds"

  override val recoveryCodeLabel: String = "Atkopšanas kods"

  override val passwordLabel: String = "Parole"

  override val newPasswordLabel: String = "Jaunā parole"

  override val emailLabel: String = "E-pasta adrese"

  override val yourNameLabel: String = "Jūsu vārds"

  override val capsLockOn: String = "Ieslēgts Caps Lock."

  override val workingButton: String = "Lūdzu, uzgaidiet…"

  override val signInButton: String = "Pieslēgties"

  override val createAccountButton: String = "Izveidot kontu"

  override val resetPasswordButton: String = "Atiestatīt paroli"

  override val choosePasswordButton: String = "Izvēlēties un pieslēgties"

  override val needAccountButton: String = "Man vajag kontu"

  override val forgotPasswordButton: String = "Aizmirsāt paroli?"

  override val backToSignInButton: String = "Atpakaļ uz pieslēgšanos"

  override val sendResetLinkButton: String = "Sūtīt saiti"

  override val useRecoveryCodeButton: String =
    "Tā vietā izmantot atkopšanas kodu"

  override val useEmailButton: String = "Tā vietā izmantot e-pasta adresi"

  override val continueButton: String = "Turpināt"

  override val continueAsGuestButton: String = "Turpināt kā viesis"

  override val confirmAddressButton: String = "Apstiprināt e-pasta adresi"

  override def atLeastCharacters(count: Int): String =
    Language.Latvian.plural(count) match
      case Plural.One => s"Vismaz $count rakstzīme."
      case _          => s"Vismaz $count rakstzīmes."
