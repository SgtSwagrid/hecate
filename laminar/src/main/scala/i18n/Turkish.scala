package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Turkish. */
object Turkish extends SignInWording:

  override val signInNote: String = "Devam etmek için oturum açın."

  override val createAccountNote: String = "Başlamak için bir hesap oluşturun."

  override val useRecoveryCodeNote: String =
    "Yeni bir parola seçmek için kurtarma kodlarınızdan birini kullanın."

  override val forgotPasswordNote: String =
    "Hesabınızın e-posta adresini girin; size yeni bir parola seçmeniz için bir bağlantı gönderelim."

  override val choosePasswordNote: String =
    "Parolanızı başka biri belirledi. Oturum açmak için ondan farklı, kendinize ait bir parola seçin."

  override val invitedNote: String =
    "Davet edildiniz. Oturum açın ya da hesap olmadan misafir olarak devam edin."

  override val guestNote: String =
    "Hesap olmadan devam edin. Sizi davet eden kişi, girdiğiniz adı görecek."

  override val chooseNewPasswordNote: String =
    "Hesabınız için yeni bir parola seçin."

  override val confirmingEmailNote: String = "E-posta adresiniz doğrulanıyor…"

  override val confirmAddressNote: String =
    "Bu e-posta adresini yalnızca hesabınız için kullanmak istediyseniz doğrulayın."

  override val usernameLabel: String = "Kullanıcı adı"

  override val recoveryCodeLabel: String = "Kurtarma kodu"

  override val passwordLabel: String = "Parola"

  override val newPasswordLabel: String = "Yeni parola"

  override val emailLabel: String = "E-posta adresi"

  override val yourNameLabel: String = "Adınız"

  override val capsLockOn: String = "Caps Lock açık."

  override val workingButton: String = "İşleniyor…"

  override val signInButton: String = "Oturum aç"

  override val createAccountButton: String = "Hesap oluştur"

  override val resetPasswordButton: String = "Parolayı sıfırla"

  override val choosePasswordButton: String = "Seç ve oturum aç"

  override val needAccountButton: String = "Bir hesaba ihtiyacım var"

  override val forgotPasswordButton: String = "Parolanızı mı unuttunuz?"

  override val backToSignInButton: String = "Oturum açmaya dön"

  override val sendResetLinkButton: String = "Bağlantıyı gönder"

  override val useRecoveryCodeButton: String =
    "Bunun yerine kurtarma kodu kullan"

  override val useEmailButton: String = "Bunun yerine e-posta adresini kullan"

  override val continueButton: String = "Devam et"

  override val continueAsGuestButton: String = "Misafir olarak devam et"

  override val confirmAddressButton: String = "E-posta adresini doğrula"

  override def atLeastCharacters(count: Int): String = s"En az $count karakter."
