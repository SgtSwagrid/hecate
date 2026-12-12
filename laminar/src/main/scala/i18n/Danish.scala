package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Danish. */
object Danish extends SignInWording:

  override val signInNote: String = "Log ind for at fortsætte."

  override val createAccountNote: String = "Opret en konto for at begynde."

  override val useRecoveryCodeNote: String =
    "Brug en af dine gendannelseskoder til at vælge en ny adgangskode."

  override val forgotPasswordNote: String =
    "Indtast din kontos e-mailadresse, så sender vi dig et link, hvor du kan vælge en ny adgangskode."

  override val choosePasswordNote: String =
    "En anden har angivet din adgangskode. Vælg din egen, som er forskellig fra den, for at logge ind."

  override val invitedNote: String =
    "Du er blevet inviteret. Log ind, eller fortsæt som gæst uden en konto."

  override val guestNote: String =
    "Fortsæt uden en konto. Den, der inviterede dig, kan se det navn, du angiver."

  override val chooseNewPasswordNote: String =
    "Vælg en ny adgangskode til din konto."

  override val confirmingEmailNote: String = "Bekræfter din e-mailadresse…"

  override val confirmAddressNote: String =
    "Bekræft kun denne e-mailadresse, hvis du har bedt om at bruge den til din konto."

  override val usernameLabel: String = "Brugernavn"

  override val recoveryCodeLabel: String = "Gendannelseskode"

  override val passwordLabel: String = "Adgangskode"

  override val newPasswordLabel: String = "Ny adgangskode"

  override val emailLabel: String = "E-mailadresse"

  override val yourNameLabel: String = "Dit navn"

  override val capsLockOn: String = "Caps Lock er slået til."

  override val workingButton: String = "Arbejder…"

  override val signInButton: String = "Log ind"

  override val createAccountButton: String = "Opret konto"

  override val resetPasswordButton: String = "Nulstil adgangskode"

  override val choosePasswordButton: String = "Vælg og log ind"

  override val needAccountButton: String = "Jeg har brug for en konto"

  override val forgotPasswordButton: String = "Glemt adgangskode?"

  override val backToSignInButton: String = "Tilbage til log ind"

  override val sendResetLinkButton: String = "Send link"

  override val useRecoveryCodeButton: String =
    "Brug en gendannelseskode i stedet"

  override val useEmailButton: String = "Brug din e-mailadresse i stedet"

  override val continueButton: String = "Fortsæt"

  override val continueAsGuestButton: String = "Fortsæt som gæst"

  override val confirmAddressButton: String = "Bekræft e-mailadresse"

  override def atLeastCharacters(count: Int): String = s"Mindst $count tegn."
