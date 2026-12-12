package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Indonesian. */
object Indonesian extends SignInWording:

  override val signInNote: String = "Masuk untuk melanjutkan."

  override val createAccountNote: String = "Buat akun untuk memulai."

  override val useRecoveryCodeNote: String =
    "Gunakan salah satu kode pemulihan Anda untuk memilih kata sandi baru."

  override val forgotPasswordNote: String =
    "Masukkan alamat email akun Anda, dan kami akan mengirimkan tautan untuk memilih kata sandi baru."

  override val choosePasswordNote: String =
    "Orang lain mengatur kata sandi Anda. Pilih kata sandi Anda sendiri, yang berbeda dari kata sandi itu, untuk masuk."

  override val invitedNote: String =
    "Anda telah diundang. Masuk, atau lanjutkan sebagai tamu tanpa akun."

  override val guestNote: String =
    "Lanjutkan tanpa akun. Orang yang mengundang Anda akan melihat nama yang Anda masukkan."

  override val chooseNewPasswordNote: String =
    "Pilih kata sandi baru untuk akun Anda."

  override val confirmingEmailNote: String = "Mengonfirmasi alamat email Anda…"

  override val confirmAddressNote: String =
    "Konfirmasi alamat email ini hanya jika Anda meminta untuk menggunakannya pada akun Anda."

  override val usernameLabel: String = "Nama pengguna"

  override val recoveryCodeLabel: String = "Kode pemulihan"

  override val passwordLabel: String = "Kata sandi"

  override val newPasswordLabel: String = "Kata sandi baru"

  override val emailLabel: String = "Alamat email"

  override val yourNameLabel: String = "Nama Anda"

  override val capsLockOn: String = "Caps Lock aktif."

  override val workingButton: String = "Memproses…"

  override val signInButton: String = "Masuk"

  override val createAccountButton: String = "Buat akun"

  override val resetPasswordButton: String = "Atur ulang kata sandi"

  override val choosePasswordButton: String = "Pilih dan masuk"

  override val needAccountButton: String = "Saya perlu akun"

  override val forgotPasswordButton: String = "Lupa kata sandi?"

  override val backToSignInButton: String = "Kembali ke halaman masuk"

  override val sendResetLinkButton: String = "Kirim tautan"

  override val useRecoveryCodeButton: String =
    "Gunakan kode pemulihan sebagai gantinya"

  override val useEmailButton: String = "Gunakan alamat email sebagai gantinya"

  override val continueButton: String = "Lanjutkan"

  override val continueAsGuestButton: String = "Lanjutkan sebagai tamu"

  override val confirmAddressButton: String = "Konfirmasi alamat email"

  override def atLeastCharacters(count: Int): String =
    s"Minimal $count karakter."
