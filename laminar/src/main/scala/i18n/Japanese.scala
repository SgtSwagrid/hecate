package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Japanese. */
object Japanese extends SignInWording:

  override val signInNote: String = "続けるにはログインしてください。"

  override val createAccountNote: String = "始めるにはアカウントを作成してください。"

  override val useRecoveryCodeNote: String = "回復コードのいずれかを使って、新しいパスワードを設定してください。"

  override val forgotPasswordNote: String =
    "アカウントのメールアドレスを入力すると、新しいパスワードを設定するためのリンクをお送りします。"

  override val choosePasswordNote: String =
    "パスワードはほかの人が設定したものです。ログインするには、それとは異なる自分のパスワードを設定してください。"

  override val invitedNote: String = "招待されました。ログインするか、アカウントなしでゲストとして続けてください。"

  override val guestNote: String = "アカウントなしで続けます。入力したお名前は、あなたを招待した人に表示されます。"

  override val chooseNewPasswordNote: String = "アカウントの新しいパスワードを設定してください。"

  override val confirmingEmailNote: String = "メールアドレスを確認しています…"

  override val confirmAddressNote: String =
    "このメールアドレスは、ご自身のアカウントで使用するようリクエストした場合にのみ確認してください。"

  override val usernameLabel: String = "ユーザー名"

  override val recoveryCodeLabel: String = "回復コード"

  override val passwordLabel: String = "パスワード"

  override val newPasswordLabel: String = "新しいパスワード"

  override val emailLabel: String = "メールアドレス"

  override val yourNameLabel: String = "お名前"

  override val capsLockOn: String = "Caps Lock がオンになっています。"

  override val workingButton: String = "処理中…"

  override val signInButton: String = "ログイン"

  override val createAccountButton: String = "アカウントを作成"

  override val resetPasswordButton: String = "パスワードを再設定"

  override val choosePasswordButton: String = "設定してログイン"

  override val needAccountButton: String = "アカウントを持っていません"

  override val forgotPasswordButton: String = "パスワードを忘れた場合"

  override val backToSignInButton: String = "ログインに戻る"

  override val sendResetLinkButton: String = "リンクを送信"

  override val useRecoveryCodeButton: String = "代わりに回復コードを使う"

  override val useEmailButton: String = "代わりにメールアドレスを使う"

  override val continueButton: String = "続ける"

  override val continueAsGuestButton: String = "ゲストとして続ける"

  override val confirmAddressButton: String = "メールアドレスを確認"

  override def atLeastCharacters(count: Int): String = s"${ count }文字以上にしてください。"
