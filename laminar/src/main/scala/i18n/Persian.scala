package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Persian. */
object Persian extends SignInWording:

  override val signInNote: String = "برای ادامه وارد شوید."

  override val createAccountNote: String = "برای شروع یک حساب کاربری بسازید."

  override val useRecoveryCodeNote: String =
    "با یکی از کدهای بازیابی خود، گذرواژهٔ تازه‌ای انتخاب کنید."

  override val forgotPasswordNote: String =
    "نشانی ایمیل حساب کاربری خود را وارد کنید تا پیوندی برای انتخاب گذرواژهٔ جدید برایتان بفرستیم."

  override val choosePasswordNote: String =
    "گذرواژهٔ شما را کس دیگری تعیین کرده است. برای ورود، گذرواژه‌ای از خودتان انتخاب کنید که با آن فرق داشته باشد."

  override val invitedNote: String =
    "دعوت شده‌اید. وارد شوید، یا بدون حساب کاربری به‌عنوان مهمان ادامه دهید."

  override val guestNote: String =
    "بدون حساب کاربری ادامه دهید. کسی که شما را دعوت کرده، نامی را که وارد می‌کنید خواهد دید."

  override val chooseNewPasswordNote: String =
    "گذرواژهٔ جدیدی برای حساب کاربری خود انتخاب کنید."

  override val confirmingEmailNote: String = "در حال تأیید نشانی ایمیل شما…"

  override val confirmAddressNote: String =
    "این نشانی ایمیل را تنها در صورتی تأیید کنید که خواسته‌اید از آن برای حساب کاربری خود استفاده کنید."

  override val usernameLabel: String = "نام کاربری"

  override val recoveryCodeLabel: String = "کد بازیابی"

  override val passwordLabel: String = "گذرواژه"

  override val newPasswordLabel: String = "گذرواژهٔ جدید"

  override val emailLabel: String = "نشانی ایمیل"

  override val yourNameLabel: String = "نام شما"

  override val capsLockOn: String = "Caps Lock روشن است."

  override val workingButton: String = "در حال انجام…"

  override val signInButton: String = "ورود"

  override val createAccountButton: String = "ساختن حساب کاربری"

  override val resetPasswordButton: String = "بازنشانی گذرواژه"

  override val choosePasswordButton: String = "انتخاب و ورود"

  override val needAccountButton: String = "به حساب کاربری نیاز دارم"

  override val forgotPasswordButton: String = "گذرواژه را فراموش کرده‌اید؟"

  override val backToSignInButton: String = "بازگشت به ورود"

  override val sendResetLinkButton: String = "فرستادن پیوند"

  override val useRecoveryCodeButton: String = "استفاده از کد بازیابی به‌جای آن"

  override val useEmailButton: String = "استفاده از نشانی ایمیل به‌جای آن"

  override val continueButton: String = "ادامه"

  override val continueAsGuestButton: String = "ادامه به‌عنوان مهمان"

  override val confirmAddressButton: String = "تأیید نشانی ایمیل"

  override def atLeastCharacters(count: Int): String = s"دست‌کم $count نویسه."
