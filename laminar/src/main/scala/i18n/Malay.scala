package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Malay. */
object Malay extends SignInWording:

  override val signInNote: String = "Log masuk untuk meneruskan."

  override val createAccountNote: String = "Cipta akaun untuk bermula."

  override val useRecoveryCodeNote: String =
    "Gunakan salah satu kod pemulihan anda untuk memilih kata laluan baharu."

  override val forgotPasswordNote: String =
    "Masukkan alamat e-mel akaun anda, dan kami akan menghantar pautan kepada anda untuk memilih kata laluan baharu."

  override val choosePasswordNote: String =
    "Orang lain telah menetapkan kata laluan anda. Pilih kata laluan anda sendiri, yang berbeza daripadanya, untuk log masuk."

  override val invitedNote: String =
    "Anda telah dijemput. Log masuk, atau teruskan sebagai tetamu tanpa akaun."

  override val guestNote: String =
    "Teruskan tanpa akaun. Orang yang menjemput anda akan melihat nama yang anda masukkan."

  override val chooseNewPasswordNote: String =
    "Pilih kata laluan baharu untuk akaun anda."

  override val confirmingEmailNote: String = "Mengesahkan alamat e-mel anda…"

  override val confirmAddressNote: String =
    "Sahkan alamat e-mel ini hanya jika anda meminta untuk menggunakannya bagi akaun anda."

  override val usernameLabel: String = "Nama pengguna"

  override val recoveryCodeLabel: String = "Kod pemulihan"

  override val passwordLabel: String = "Kata laluan"

  override val newPasswordLabel: String = "Kata laluan baharu"

  override val emailLabel: String = "Alamat e-mel"

  override val yourNameLabel: String = "Nama anda"

  override val capsLockOn: String = "Caps Lock dihidupkan."

  override val workingButton: String = "Sedang diproses…"

  override val signInButton: String = "Log masuk"

  override val createAccountButton: String = "Cipta akaun"

  override val resetPasswordButton: String = "Tetapkan semula kata laluan"

  override val choosePasswordButton: String = "Pilih dan log masuk"

  override val needAccountButton: String = "Saya perlukan akaun"

  override val forgotPasswordButton: String = "Lupa kata laluan?"

  override val backToSignInButton: String = "Kembali ke log masuk"

  override val sendResetLinkButton: String = "Hantar pautan"

  override val useRecoveryCodeButton: String =
    "Gunakan kod pemulihan sebagai ganti"

  override val useEmailButton: String = "Gunakan alamat e-mel sebagai ganti"

  override val continueButton: String = "Teruskan"

  override val continueAsGuestButton: String = "Teruskan sebagai tetamu"

  override val confirmAddressButton: String = "Sahkan alamat e-mel"

  override def atLeastCharacters(count: Int): String =
    s"Sekurang-kurangnya $count aksara."
