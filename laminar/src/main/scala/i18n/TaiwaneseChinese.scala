package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Taiwanese Chinese. */
object TaiwaneseChinese extends SignInWording:

  override val signInNote: String = "請登入以繼續。"

  override val createAccountNote: String = "請建立帳號以開始。"

  override val useRecoveryCodeNote: String = "使用您的一組復原碼來設定新密碼。"

  override val forgotPasswordNote: String = "輸入您帳號的電子郵件地址，我們會寄給您一個用來設定新密碼的連結。"

  override val choosePasswordNote: String = "您的密碼是由其他人設定的。請設定一個與它不同的新密碼來登入。"

  override val invitedNote: String = "您收到了邀請。請登入，或不使用帳號，以訪客身分繼續。"

  override val guestNote: String = "不需要帳號即可繼續。邀請您的人會看到您填寫的名字。"

  override val chooseNewPasswordNote: String = "為您的帳號設定新密碼。"

  override val confirmingEmailNote: String = "正在確認您的電子郵件地址…"

  override val confirmAddressNote: String = "請只在您申請將這個電子郵件地址用於您的帳號時確認它。"

  override val usernameLabel: String = "使用者名稱"

  override val recoveryCodeLabel: String = "復原碼"

  override val passwordLabel: String = "密碼"

  override val newPasswordLabel: String = "新密碼"

  override val emailLabel: String = "電子郵件地址"

  override val yourNameLabel: String = "您的名字"

  override val capsLockOn: String = "大寫鎖定已開啟。"

  override val workingButton: String = "處理中…"

  override val signInButton: String = "登入"

  override val createAccountButton: String = "建立帳號"

  override val resetPasswordButton: String = "重設密碼"

  override val choosePasswordButton: String = "設定並登入"

  override val needAccountButton: String = "我需要一個帳號"

  override val forgotPasswordButton: String = "忘記密碼？"

  override val backToSignInButton: String = "返回登入"

  override val sendResetLinkButton: String = "寄送連結"

  override val useRecoveryCodeButton: String = "改用復原碼"

  override val useEmailButton: String = "改用電子郵件地址"

  override val continueButton: String = "繼續"

  override val continueAsGuestButton: String = "以訪客身分繼續"

  override val confirmAddressButton: String = "確認電子郵件地址"

  override def atLeastCharacters(count: Int): String = s"至少${ count }個字元。"
