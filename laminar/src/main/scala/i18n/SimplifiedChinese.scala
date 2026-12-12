package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Simplified Chinese. */
object SimplifiedChinese extends SignInWording:

  override val signInNote: String = "请登录以继续。"

  override val createAccountNote: String = "请创建账户以开始。"

  override val useRecoveryCodeNote: String = "使用您的一个恢复码来设置新密码。"

  override val forgotPasswordNote: String = "输入您账户的邮箱地址，我们会向您发送一个用于设置新密码的链接。"

  override val choosePasswordNote: String = "您的密码是他人设置的。请设置一个与之不同的新密码以登录。"

  override val invitedNote: String = "您收到了邀请。请登录，或者无需账户，以访客身份继续。"

  override val guestNote: String = "无需账户即可继续。邀请您的人会看到您填写的名字。"

  override val chooseNewPasswordNote: String = "为您的账户设置新密码。"

  override val confirmingEmailNote: String = "正在确认您的邮箱地址…"

  override val confirmAddressNote: String = "请仅在您申请将这个邮箱地址用于您的账户时确认它。"

  override val usernameLabel: String = "用户名"

  override val recoveryCodeLabel: String = "恢复码"

  override val passwordLabel: String = "密码"

  override val newPasswordLabel: String = "新密码"

  override val emailLabel: String = "邮箱地址"

  override val yourNameLabel: String = "您的名字"

  override val capsLockOn: String = "大写锁定已开启。"

  override val workingButton: String = "正在处理…"

  override val signInButton: String = "登录"

  override val createAccountButton: String = "创建账户"

  override val resetPasswordButton: String = "重置密码"

  override val choosePasswordButton: String = "设置并登录"

  override val needAccountButton: String = "我需要一个账户"

  override val forgotPasswordButton: String = "忘记密码？"

  override val backToSignInButton: String = "返回登录"

  override val sendResetLinkButton: String = "发送链接"

  override val useRecoveryCodeButton: String = "改用恢复码"

  override val useEmailButton: String = "改用邮箱地址"

  override val continueButton: String = "继续"

  override val continueAsGuestButton: String = "以访客身份继续"

  override val confirmAddressButton: String = "确认邮箱地址"

  override def atLeastCharacters(count: Int): String = s"至少${ count }个字符。"
