package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Hungarian. */
object Hungarian extends SignInWording:

  override val signInNote: String = "A folytatáshoz jelentkezzen be."

  override val createAccountNote: String =
    "A kezdéshez hozzon létre egy fiókot."

  override val useRecoveryCodeNote: String =
    "Új jelszó választásához használja az egyik helyreállító kódját."

  override val forgotPasswordNote: String =
    "Adja meg a fiókja e-mail-címét, és küldünk egy linket, amellyel új jelszót választhat."

  override val choosePasswordNote: String =
    "Jelszavát valaki más állította be. A bejelentkezéshez válasszon egy saját jelszót, amely eltér tőle."

  override val invitedNote: String =
    "Meghívást kapott. Jelentkezzen be, vagy folytassa vendégként, fiók nélkül."

  override val guestNote: String =
    "Folytassa fiók nélkül. Aki meghívta, látni fogja a megadott nevét."

  override val chooseNewPasswordNote: String =
    "Válasszon új jelszót a fiókjához."

  override val confirmingEmailNote: String = "Az e-mail-címe megerősítése…"

  override val confirmAddressNote: String =
    "Csak akkor erősítse meg ezt az e-mail-címet, ha Ön kérte, hogy a fiókjához használjuk."

  override val usernameLabel: String = "Felhasználónév"

  override val recoveryCodeLabel: String = "Helyreállító kód"

  override val passwordLabel: String = "Jelszó"

  override val newPasswordLabel: String = "Új jelszó"

  override val emailLabel: String = "E-mail-cím"

  override val yourNameLabel: String = "Az Ön neve"

  override val capsLockOn: String = "A Caps Lock be van kapcsolva."

  override val workingButton: String = "Folyamatban…"

  override val signInButton: String = "Bejelentkezés"

  override val createAccountButton: String = "Fiók létrehozása"

  override val resetPasswordButton: String = "Jelszó visszaállítása"

  override val choosePasswordButton: String = "Választás és bejelentkezés"

  override val needAccountButton: String = "Még nincs fiókom"

  override val forgotPasswordButton: String = "Elfelejtette a jelszavát?"

  override val backToSignInButton: String = "Vissza a bejelentkezéshez"

  override val sendResetLinkButton: String = "Link küldése"

  override val useRecoveryCodeButton: String =
    "Inkább helyreállító kódot használok"

  override val useEmailButton: String = "Inkább az e-mail-címemet használom"

  override val continueButton: String = "Tovább"

  override val continueAsGuestButton: String = "Folytatás vendégként"

  override val confirmAddressButton: String = "E-mail-cím megerősítése"

  override def atLeastCharacters(count: Int): String =
    s"Legalább $count karakter."
