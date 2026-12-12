package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Tamil. */
object Tamil extends SignInWording:

  override val signInNote: String = "தொடர உள்நுழையவும்."

  override val createAccountNote: String = "தொடங்க ஒரு கணக்கை உருவாக்கவும்."

  override val useRecoveryCodeNote: String =
    "புதிய கடவுச்சொல்லைத் தேர்ந்தெடுக்க, உங்கள் மீட்புக் குறியீடுகளில் ஒன்றைப் பயன்படுத்தவும்."

  override val forgotPasswordNote: String =
    "உங்கள் கணக்கின் மின்னஞ்சல் முகவரியை உள்ளிடவும்; புதிய கடவுச்சொல்லைத் தேர்ந்தெடுப்பதற்கான இணைப்பை உங்களுக்கு அனுப்புவோம்."

  override val choosePasswordNote: String =
    "உங்கள் கடவுச்சொல்லை வேறொருவர் அமைத்தார். உள்நுழைய, அதிலிருந்து வேறுபட்ட உங்கள் சொந்தக் கடவுச்சொல்லைத் தேர்வுசெய்யவும்."

  override val invitedNote: String =
    "நீங்கள் அழைக்கப்பட்டுள்ளீர்கள். உள்நுழையவும், அல்லது கணக்கு இல்லாமல் விருந்தினராகத் தொடரவும்."

  override val guestNote: String =
    "கணக்கு இல்லாமல் தொடரவும். உங்களை அழைத்தவர், நீங்கள் உள்ளிடும் பெயரைப் பார்ப்பார்."

  override val chooseNewPasswordNote: String =
    "உங்கள் கணக்கிற்குப் புதிய கடவுச்சொல்லைத் தேர்ந்தெடுக்கவும்."

  override val confirmingEmailNote: String =
    "உங்கள் மின்னஞ்சல் முகவரி உறுதிப்படுத்தப்படுகிறது…"

  override val confirmAddressNote: String =
    "உங்கள் கணக்கிற்கு இந்த மின்னஞ்சல் முகவரியைப் பயன்படுத்த நீங்கள் கோரியிருந்தால் மட்டுமே இதை உறுதிப்படுத்தவும்."

  override val usernameLabel: String = "பயனர்பெயர்"

  override val recoveryCodeLabel: String = "மீட்புக் குறியீடு"

  override val passwordLabel: String = "கடவுச்சொல்"

  override val newPasswordLabel: String = "புதிய கடவுச்சொல்"

  override val emailLabel: String = "மின்னஞ்சல் முகவரி"

  override val yourNameLabel: String = "உங்கள் பெயர்"

  override val capsLockOn: String = "Caps Lock இயக்கத்தில் உள்ளது."

  override val workingButton: String = "செயல்படுகிறது…"

  override val signInButton: String = "உள்நுழை"

  override val createAccountButton: String = "கணக்கை உருவாக்கு"

  override val resetPasswordButton: String = "கடவுச்சொல்லை மீட்டமை"

  override val choosePasswordButton: String = "தேர்வுசெய்து உள்நுழை"

  override val needAccountButton: String = "எனக்குக் கணக்கு வேண்டும்"

  override val forgotPasswordButton: String = "கடவுச்சொல் மறந்துவிட்டதா?"

  override val backToSignInButton: String = "உள்நுழைவுக்குத் திரும்பு"

  override val sendResetLinkButton: String = "இணைப்பை அனுப்பு"

  override val useRecoveryCodeButton: String =
    "பதிலாக மீட்புக் குறியீட்டைப் பயன்படுத்து"

  override val useEmailButton: String =
    "பதிலாக மின்னஞ்சல் முகவரியைப் பயன்படுத்து"

  override val continueButton: String = "தொடர்"

  override val continueAsGuestButton: String = "விருந்தினராகத் தொடர்"

  override val confirmAddressButton: String =
    "மின்னஞ்சல் முகவரியை உறுதிப்படுத்து"

  override def atLeastCharacters(count: Int): String =
    s"குறைந்தது $count எழுத்துகள்."
