package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Swiss German. */
object SwissGerman extends SignInWording:

  override val signInNote: String = "Mälded Si sich aa, zum wiiterzmache."

  override val createAccountNote: String = "Leged Si es Konto aa, zum aazfange."

  override val useRecoveryCodeNote: String =
    "Bruuched Si eine vo Ihre Wiederherstelligscodes, zum es neus Passwort z wääle."

  override val forgotPasswordNote: String =
    "Gänd Si d E-Mail-Adrässe vo Ihrem Konto ii, und mir schicked Ihne en Link, mit dem Si es neus Passwort wääle chönd."

  override val choosePasswordNote: String =
    "Öpper anders hät Ihres Passwort feschtgleit. Wääled Si es eigets, wo andersch isch, zum sich aazmälde."

  override val invitedNote: String =
    "Si sind iiglade worde. Mälded Si sich aa oder mached Si ohni Konto als Gascht wiiter."

  override val guestNote: String =
    "Mached Si ohni Konto wiiter. Wer Si iiglade hät, gseht de Name, wo Si iigänd."

  override val chooseNewPasswordNote: String =
    "Wääled Si es neus Passwort für Ihres Konto."

  override val confirmingEmailNote: String =
    "Ihri E-Mail-Adrässe wird bstätiget…"

  override val confirmAddressNote: String =
    "Bstätiged Si die E-Mail-Adrässe nur, wänn Si drum bätte händ, sie für Ihres Konto z bruuche."

  override val usernameLabel: String = "Benutzername"

  override val recoveryCodeLabel: String = "Wiederherstelligscode"

  override val passwordLabel: String = "Passwort"

  override val newPasswordLabel: String = "Neus Passwort"

  override val emailLabel: String = "E-Mail-Adrässe"

  override val yourNameLabel: String = "Ihre Name"

  override val capsLockOn: String = "D Feschtstelltaschte isch aktiviert."

  override val workingButton: String = "Wird bearbeitet…"

  override val signInButton: String = "Aamälde"

  override val createAccountButton: String = "Konto aaläge"

  override val resetPasswordButton: String = "Passwort zruggsetze"

  override val choosePasswordButton: String = "Wääle und aamälde"

  override val needAccountButton: String = "Ich bruuch es Konto"

  override val forgotPasswordButton: String = "Passwort vergässe?"

  override val backToSignInButton: String = "Zrugg zur Aamäldig"

  override val sendResetLinkButton: String = "Link schicke"

  override val useRecoveryCodeButton: String =
    "Stattdesse en Wiederherstelligscode bruuche"

  override val useEmailButton: String = "Stattdesse Ihri E-Mail-Adrässe bruuche"

  override val continueButton: String = "Wiiter"

  override val continueAsGuestButton: String = "Als Gascht wiitermache"

  override val confirmAddressButton: String = "E-Mail-Adrässe bstätige"

  override def atLeastCharacters(count: Int): String =
    s"Mindeschtens $count Zeiche."
