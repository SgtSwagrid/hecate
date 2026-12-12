package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Arabic. */
object Arabic extends SignInWording:

  override val signInNote: String = "سجّل الدخول للمتابعة."

  override val createAccountNote: String = "أنشئ حسابًا لتبدأ."

  override val useRecoveryCodeNote: String =
    "استخدم أحد رموز الاسترداد الخاصة بك لاختيار كلمة مرور جديدة."

  override val forgotPasswordNote: String =
    "أدخل عنوان البريد الإلكتروني لحسابك، وسنرسل إليك رابطًا لاختيار كلمة مرور جديدة."

  override val choosePasswordNote: String =
    "عيّن شخص آخر كلمة مرورك. اختر كلمة مرور خاصة بك، مختلفة عنها، لتسجيل الدخول."

  override val invitedNote: String =
    "تلقّيت دعوة. سجّل الدخول، أو تابع كضيف من دون حساب."

  override val guestNote: String =
    "تابع من دون حساب. سيرى من دعاك الاسم الذي تُدخله."

  override val chooseNewPasswordNote: String = "اختر كلمة مرور جديدة لحسابك."

  override val confirmingEmailNote: String =
    "جارٍ تأكيد عنوان بريدك الإلكتروني…"

  override val confirmAddressNote: String =
    "لا تؤكّد عنوان البريد الإلكتروني هذا إلا إذا طلبت استخدامه لحسابك."

  override val usernameLabel: String = "اسم المستخدم"

  override val recoveryCodeLabel: String = "رمز الاسترداد"

  override val passwordLabel: String = "كلمة المرور"

  override val newPasswordLabel: String = "كلمة المرور الجديدة"

  override val emailLabel: String = "عنوان البريد الإلكتروني"

  override val yourNameLabel: String = "اسمك"

  override val capsLockOn: String = "مفتاح Caps Lock مفعّل."

  override val workingButton: String = "جارٍ العمل…"

  override val signInButton: String = "تسجيل الدخول"

  override val createAccountButton: String = "إنشاء حساب"

  override val resetPasswordButton: String = "إعادة تعيين كلمة المرور"

  override val choosePasswordButton: String = "الاختيار وتسجيل الدخول"

  override val needAccountButton: String = "أحتاج إلى حساب"

  override val forgotPasswordButton: String = "هل نسيت كلمة المرور؟"

  override val backToSignInButton: String = "العودة إلى تسجيل الدخول"

  override val sendResetLinkButton: String = "إرسال الرابط"

  override val useRecoveryCodeButton: String =
    "استخدام رمز استرداد بدلًا من ذلك"

  override val useEmailButton: String =
    "استخدام عنوان البريد الإلكتروني بدلًا من ذلك"

  override val continueButton: String = "متابعة"

  override val continueAsGuestButton: String = "متابعة كضيف"

  override val confirmAddressButton: String = "تأكيد عنوان البريد الإلكتروني"

  override def atLeastCharacters(count: Int): String =
    s"لا يقل عدد الأحرف عن $count."
