package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Hebrew. */
object Hebrew extends SignInWording:

  override val signInNote: String = "יש להתחבר כדי להמשיך."

  override val createAccountNote: String = "יש ליצור חשבון כדי להתחיל."

  override val useRecoveryCodeNote: String =
    "ניתן להשתמש באחד מקודי השחזור שלך כדי לבחור סיסמה חדשה."

  override val forgotPasswordNote: String =
    "יש להזין את כתובת האימייל של החשבון, ונשלח אליה קישור לבחירת סיסמה חדשה."

  override val choosePasswordNote: String =
    "הסיסמה שלך הוגדרה על ידי מישהו אחר. כדי להתחבר, יש לבחור סיסמה משלך, שונה ממנה."

  override val invitedNote: String =
    "קיבלת הזמנה. ניתן להתחבר, או להמשיך עם חשבון אורח ללא הרשמה."

  override val guestNote: String =
    "ניתן להמשיך ללא הרשמה. מי שהזמין אותך יראה את השם שיוזן כאן."

  override val chooseNewPasswordNote: String = "יש לבחור סיסמה חדשה לחשבון שלך."

  override val confirmingEmailNote: String = "מאמתים את כתובת האימייל שלך…"

  override val confirmAddressNote: String =
    "יש לאשר את כתובת האימייל הזו רק אם ביקשת להשתמש בה עבור החשבון שלך."

  override val usernameLabel: String = "שם משתמש"

  override val recoveryCodeLabel: String = "קוד שחזור"

  override val passwordLabel: String = "סיסמה"

  override val newPasswordLabel: String = "סיסמה חדשה"

  override val emailLabel: String = "כתובת אימייל"

  override val yourNameLabel: String = "השם שלך"

  override val capsLockOn: String = "Caps Lock פועל."

  override val workingButton: String = "בתהליך…"

  override val signInButton: String = "להתחבר"

  override val createAccountButton: String = "ליצור חשבון"

  override val resetPasswordButton: String = "לאפס סיסמה"

  override val choosePasswordButton: String = "לבחור ולהתחבר"

  override val needAccountButton: String = "אין לי חשבון"

  override val forgotPasswordButton: String = "שכחת את הסיסמה?"

  override val backToSignInButton: String = "חזרה להתחברות"

  override val sendResetLinkButton: String = "לשלוח קישור"

  override val useRecoveryCodeButton: String = "להשתמש בקוד שחזור במקום זאת"

  override val useEmailButton: String = "להשתמש בכתובת האימייל במקום זאת"

  override val continueButton: String = "להמשיך"

  override val continueAsGuestButton: String = "להמשיך עם חשבון אורח"

  override val confirmAddressButton: String = "לאשר את כתובת האימייל"

  override def atLeastCharacters(count: Int): String = s"לפחות $count תווים."
