package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Cantonese. */
object Cantonese extends SignInWording:

  override val signInNote: String = "請登入以繼續。"

  override val createAccountNote: String = "請建立帳戶以開始。"

  override val useRecoveryCodeNote: String = "用你其中一個復原碼設定新密碼。"

  override val forgotPasswordNote: String = "輸入你帳戶嘅電郵地址，我哋會傳一條連結畀你，等你設定新密碼。"

  override val choosePasswordNote: String = "你嘅密碼係其他人設定嘅。請揀一個同佢唔同、屬於你自己嘅密碼嚟登入。"

  override val invitedNote: String = "你收到咗邀請。請登入，或者唔使帳戶，以訪客身份繼續。"

  override val guestNote: String = "唔使帳戶都可以繼續。邀請你嘅人會見到你填嘅名字。"

  override val chooseNewPasswordNote: String = "為你嘅帳戶設定一個新密碼。"

  override val confirmingEmailNote: String = "確認緊你嘅電郵地址…"

  override val confirmAddressNote: String = "只有你申請咗將呢個電郵地址用喺你嘅帳戶，先好確認佢。"

  override val usernameLabel: String = "用戶名稱"

  override val recoveryCodeLabel: String = "復原碼"

  override val passwordLabel: String = "密碼"

  override val newPasswordLabel: String = "新密碼"

  override val emailLabel: String = "電郵地址"

  override val yourNameLabel: String = "你嘅名字"

  override val capsLockOn: String = "Caps Lock 開咗。"

  override val workingButton: String = "處理緊…"

  override val signInButton: String = "登入"

  override val createAccountButton: String = "建立帳戶"

  override val resetPasswordButton: String = "重設密碼"

  override val choosePasswordButton: String = "揀好並登入"

  override val needAccountButton: String = "我需要一個帳戶"

  override val forgotPasswordButton: String = "唔記得密碼？"

  override val backToSignInButton: String = "返去登入"

  override val sendResetLinkButton: String = "傳送連結"

  override val useRecoveryCodeButton: String = "改用復原碼"

  override val useEmailButton: String = "改用電郵地址"

  override val continueButton: String = "繼續"

  override val continueAsGuestButton: String = "以訪客身份繼續"

  override val confirmAddressButton: String = "確認電郵地址"

  override def atLeastCharacters(count: Int): String = s"最少 $count 個字元。"
