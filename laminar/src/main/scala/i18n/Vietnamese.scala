package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Vietnamese. */
object Vietnamese extends SignInWording:

  override val signInNote: String = "Đăng nhập để tiếp tục."

  override val createAccountNote: String = "Tạo tài khoản để bắt đầu."

  override val useRecoveryCodeNote: String =
    "Dùng một trong các mã khôi phục của bạn để đặt mật khẩu mới."

  override val forgotPasswordNote: String =
    "Nhập địa chỉ email của tài khoản, và chúng tôi sẽ gửi cho bạn một liên kết để đặt mật khẩu mới."

  override val choosePasswordNote: String =
    "Người khác đã đặt mật khẩu của bạn. Vui lòng chọn một mật khẩu của riêng bạn, khác với mật khẩu đó, để đăng nhập."

  override val invitedNote: String =
    "Bạn đã được mời. Vui lòng đăng nhập, hoặc tiếp tục với tư cách khách mà không cần tài khoản."

  override val guestNote: String =
    "Tiếp tục mà không cần tài khoản. Người đã mời bạn sẽ thấy tên bạn nhập."

  override val chooseNewPasswordNote: String =
    "Đặt mật khẩu mới cho tài khoản của bạn."

  override val confirmingEmailNote: String =
    "Đang xác nhận địa chỉ email của bạn…"

  override val confirmAddressNote: String =
    "Chỉ xác nhận địa chỉ email này nếu bạn đã yêu cầu dùng nó cho tài khoản của mình."

  override val usernameLabel: String = "Tên đăng nhập"

  override val recoveryCodeLabel: String = "Mã khôi phục"

  override val passwordLabel: String = "Mật khẩu"

  override val newPasswordLabel: String = "Mật khẩu mới"

  override val emailLabel: String = "Địa chỉ email"

  override val yourNameLabel: String = "Tên của bạn"

  override val capsLockOn: String = "Caps Lock đang bật."

  override val workingButton: String = "Đang xử lý…"

  override val signInButton: String = "Đăng nhập"

  override val createAccountButton: String = "Tạo tài khoản"

  override val resetPasswordButton: String = "Đặt lại mật khẩu"

  override val choosePasswordButton: String = "Chọn mật khẩu và đăng nhập"

  override val needAccountButton: String = "Tôi cần một tài khoản"

  override val forgotPasswordButton: String = "Quên mật khẩu?"

  override val backToSignInButton: String = "Quay lại đăng nhập"

  override val sendResetLinkButton: String = "Gửi liên kết"

  override val useRecoveryCodeButton: String = "Dùng mã khôi phục thay thế"

  override val useEmailButton: String = "Dùng địa chỉ email thay thế"

  override val continueButton: String = "Tiếp tục"

  override val continueAsGuestButton: String = "Tiếp tục với tư cách khách"

  override val confirmAddressButton: String = "Xác nhận địa chỉ email"

  override def atLeastCharacters(count: Int): String = s"Ít nhất $count ký tự."
