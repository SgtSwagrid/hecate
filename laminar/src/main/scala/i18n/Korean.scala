package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Korean. */
object Korean extends SignInWording:

  override val signInNote: String = "계속하려면 로그인하십시오."

  override val createAccountNote: String = "시작하려면 계정을 만드십시오."

  override val useRecoveryCodeNote: String = "복구 코드 중 하나를 사용하여 새 비밀번호를 정하십시오."

  override val forgotPasswordNote: String =
    "계정의 이메일 주소를 입력하시면 새 비밀번호를 정할 수 있는 링크를 보내 드립니다."

  override val choosePasswordNote: String =
    "다른 사람이 비밀번호를 설정했습니다. 로그인하려면 이 비밀번호와 다른 본인의 비밀번호를 정하십시오."

  override val invitedNote: String = "초대를 받았습니다. 로그인하거나, 계정 없이 게스트로 계속하십시오."

  override val guestNote: String = "계정 없이 계속합니다. 입력한 이름은 초대한 사람에게 표시됩니다."

  override val chooseNewPasswordNote: String = "계정의 새 비밀번호를 정하십시오."

  override val confirmingEmailNote: String = "이메일 주소를 확인하는 중…"

  override val confirmAddressNote: String =
    "계정에 이 이메일 주소를 사용하겠다고 직접 요청한 경우에만 확인하십시오."

  override val usernameLabel: String = "사용자 이름"

  override val recoveryCodeLabel: String = "복구 코드"

  override val passwordLabel: String = "비밀번호"

  override val newPasswordLabel: String = "새 비밀번호"

  override val emailLabel: String = "이메일 주소"

  override val yourNameLabel: String = "이름"

  override val capsLockOn: String = "Caps Lock이 켜져 있습니다."

  override val workingButton: String = "처리하는 중…"

  override val signInButton: String = "로그인"

  override val createAccountButton: String = "계정 만들기"

  override val resetPasswordButton: String = "비밀번호 재설정"

  override val choosePasswordButton: String = "설정하고 로그인"

  override val needAccountButton: String = "계정이 필요합니다"

  override val forgotPasswordButton: String = "비밀번호 찾기"

  override val backToSignInButton: String = "로그인으로 돌아가기"

  override val sendResetLinkButton: String = "링크 보내기"

  override val useRecoveryCodeButton: String = "대신 복구 코드 사용하기"

  override val useEmailButton: String = "대신 이메일 주소 사용하기"

  override val continueButton: String = "계속하기"

  override val continueAsGuestButton: String = "게스트로 계속하기"

  override val confirmAddressButton: String = "이메일 주소 확인"

  override def atLeastCharacters(count: Int): String = s"${ count }자 이상이어야 합니다."
