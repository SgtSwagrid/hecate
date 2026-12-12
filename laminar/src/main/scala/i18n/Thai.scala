package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Thai. */
object Thai extends SignInWording:

  override val signInNote: String = "ลงชื่อเข้าใช้เพื่อดำเนินการต่อ"

  override val createAccountNote: String = "สร้างบัญชีเพื่อเริ่มต้น"

  override val useRecoveryCodeNote: String =
    "ใช้รหัสกู้คืนรหัสใดรหัสหนึ่งของคุณเพื่อตั้งรหัสผ่านใหม่"

  override val forgotPasswordNote: String =
    "กรอกที่อยู่อีเมลของบัญชีคุณ แล้วเราจะส่งลิงก์สำหรับตั้งรหัสผ่านใหม่ไปให้คุณ"

  override val choosePasswordNote: String =
    "ผู้อื่นเป็นผู้ตั้งรหัสผ่านของคุณ โปรดตั้งรหัสผ่านของคุณเองที่ต่างจากรหัสผ่านนั้นเพื่อลงชื่อเข้าใช้"

  override val invitedNote: String =
    "คุณได้รับคำเชิญ ลงชื่อเข้าใช้ หรือดำเนินการต่อในฐานะผู้เยี่ยมชมโดยไม่ต้องมีบัญชี"

  override val guestNote: String =
    "ดำเนินการต่อโดยไม่ต้องมีบัญชี ผู้ที่เชิญคุณจะเห็นชื่อที่คุณกรอก"

  override val chooseNewPasswordNote: String =
    "ตั้งรหัสผ่านใหม่สำหรับบัญชีของคุณ"

  override val confirmingEmailNote: String = "กำลังยืนยันที่อยู่อีเมลของคุณ…"

  override val confirmAddressNote: String =
    "ยืนยันที่อยู่อีเมลนี้เฉพาะเมื่อคุณขอใช้ที่อยู่นี้กับบัญชีของคุณเท่านั้น"

  override val usernameLabel: String = "ชื่อผู้ใช้"

  override val recoveryCodeLabel: String = "รหัสกู้คืน"

  override val passwordLabel: String = "รหัสผ่าน"

  override val newPasswordLabel: String = "รหัสผ่านใหม่"

  override val emailLabel: String = "ที่อยู่อีเมล"

  override val yourNameLabel: String = "ชื่อของคุณ"

  override val capsLockOn: String = "Caps Lock เปิดอยู่"

  override val workingButton: String = "กำลังดำเนินการ…"

  override val signInButton: String = "ลงชื่อเข้าใช้"

  override val createAccountButton: String = "สร้างบัญชี"

  override val resetPasswordButton: String = "ตั้งรหัสผ่านใหม่"

  override val choosePasswordButton: String = "ตั้งรหัสผ่านและลงชื่อเข้าใช้"

  override val needAccountButton: String = "ฉันต้องการบัญชี"

  override val forgotPasswordButton: String = "ลืมรหัสผ่าน?"

  override val backToSignInButton: String = "กลับไปหน้าลงชื่อเข้าใช้"

  override val sendResetLinkButton: String = "ส่งลิงก์"

  override val useRecoveryCodeButton: String = "ใช้รหัสกู้คืนแทน"

  override val useEmailButton: String = "ใช้ที่อยู่อีเมลแทน"

  override val continueButton: String = "ดำเนินการต่อ"

  override val continueAsGuestButton: String = "ดำเนินการต่อในฐานะผู้เยี่ยมชม"

  override val confirmAddressButton: String = "ยืนยันที่อยู่อีเมล"

  override def atLeastCharacters(count: Int): String =
    s"อย่างน้อย $count ตัวอักษร"
