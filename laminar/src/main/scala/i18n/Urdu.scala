package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Urdu. */
object Urdu extends SignInWording:

  override val signInNote: String = "جاری رکھنے کے لیے سائن ان کریں۔"

  override val createAccountNote: String = "شروع کرنے کے لیے اکاؤنٹ بنائیں۔"

  override val useRecoveryCodeNote: String =
    "نیا پاس ورڈ منتخب کرنے کے لیے اپنے کسی ریکوری کوڈ کا استعمال کریں۔"

  override val forgotPasswordNote: String =
    "اپنے اکاؤنٹ کا ای میل ایڈریس درج کریں، اور ہم آپ کو نیا پاس ورڈ منتخب کرنے کے لیے ایک لنک بھیج دیں گے۔"

  override val choosePasswordNote: String =
    "آپ کا پاس ورڈ کسی اور نے مقرر کیا ہے۔ سائن ان کرنے کے لیے اپنا ایک پاس ورڈ منتخب کریں، جو اس سے مختلف ہو۔"

  override val invitedNote: String =
    "آپ کو دعوت دی گئی ہے۔ سائن ان کریں، یا اکاؤنٹ کے بغیر مہمان کے طور پر جاری رکھیں۔"

  override val guestNote: String =
    "اکاؤنٹ کے بغیر جاری رکھیں۔ جس نے آپ کو دعوت دی ہے، اسے وہ نام دکھائی دے گا جو آپ درج کریں گے۔"

  override val chooseNewPasswordNote: String =
    "اپنے اکاؤنٹ کے لیے نیا پاس ورڈ منتخب کریں۔"

  override val confirmingEmailNote: String =
    "آپ کے ای میل ایڈریس کی تصدیق ہو رہی ہے…"

  override val confirmAddressNote: String =
    "اس ای میل ایڈریس کی تصدیق صرف اسی صورت میں کریں جب آپ نے اسے اپنے اکاؤنٹ کے لیے استعمال کرنے کی درخواست کی ہو۔"

  override val usernameLabel: String = "صارف نام"

  override val recoveryCodeLabel: String = "ریکوری کوڈ"

  override val passwordLabel: String = "پاس ورڈ"

  override val newPasswordLabel: String = "نیا پاس ورڈ"

  override val emailLabel: String = "ای میل ایڈریس"

  override val yourNameLabel: String = "آپ کا نام"

  override val capsLockOn: String = "Caps Lock آن ہے۔"

  override val workingButton: String = "کارروائی جاری ہے…"

  override val signInButton: String = "سائن ان کریں"

  override val createAccountButton: String = "اکاؤنٹ بنائیں"

  override val resetPasswordButton: String = "پاس ورڈ ری سیٹ کریں"

  override val choosePasswordButton: String = "منتخب کر کے سائن ان کریں"

  override val needAccountButton: String = "مجھے اکاؤنٹ چاہیے"

  override val forgotPasswordButton: String = "پاس ورڈ بھول گئے؟"

  override val backToSignInButton: String = "سائن ان پر واپس جائیں"

  override val sendResetLinkButton: String = "لنک بھیجیں"

  override val useRecoveryCodeButton: String =
    "اس کے بجائے ریکوری کوڈ استعمال کریں"

  override val useEmailButton: String = "اس کے بجائے ای میل ایڈریس استعمال کریں"

  override val continueButton: String = "جاری رکھیں"

  override val continueAsGuestButton: String = "مہمان کے طور پر جاری رکھیں"

  override val confirmAddressButton: String = "ای میل ایڈریس کی تصدیق کریں"

  override def atLeastCharacters(count: Int): String = s"کم از کم $count حروف۔"
