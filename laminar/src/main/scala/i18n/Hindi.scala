package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Hindi. */
object Hindi extends SignInWording:

  override val signInNote: String = "जारी रखने के लिए साइन इन करें।"

  override val createAccountNote: String = "शुरू करने के लिए खाता बनाएँ।"

  override val useRecoveryCodeNote: String =
    "नया पासवर्ड चुनने के लिए अपने किसी रिकवरी कोड का उपयोग करें।"

  override val forgotPasswordNote: String =
    "अपने खाते का ईमेल पता दर्ज करें, और हम आपको नया पासवर्ड चुनने के लिए एक लिंक भेज देंगे।"

  override val choosePasswordNote: String =
    "आपका पासवर्ड किसी और ने सेट किया है। साइन इन करने के लिए अपना खुद का पासवर्ड चुनें, जो उससे अलग हो।"

  override val invitedNote: String =
    "आपको आमंत्रित किया गया है। साइन इन करें, या बिना खाते के अतिथि के रूप में जारी रखें।"

  override val guestNote: String =
    "बिना खाते के जारी रखें। जिसने आपको आमंत्रित किया है, उसे वह नाम दिखेगा जो आप दर्ज करेंगे।"

  override val chooseNewPasswordNote: String =
    "अपने खाते के लिए नया पासवर्ड चुनें।"

  override val confirmingEmailNote: String =
    "आपके ईमेल पते की पुष्टि हो रही है…"

  override val confirmAddressNote: String =
    "इस ईमेल पते की पुष्टि तभी करें जब आपने इसे अपने खाते के लिए उपयोग करने का अनुरोध किया हो।"

  override val usernameLabel: String = "उपयोगकर्ता नाम"

  override val recoveryCodeLabel: String = "रिकवरी कोड"

  override val passwordLabel: String = "पासवर्ड"

  override val newPasswordLabel: String = "नया पासवर्ड"

  override val emailLabel: String = "ईमेल पता"

  override val yourNameLabel: String = "आपका नाम"

  override val capsLockOn: String = "Caps Lock चालू है।"

  override val workingButton: String = "प्रक्रिया जारी है…"

  override val signInButton: String = "साइन इन करें"

  override val createAccountButton: String = "खाता बनाएँ"

  override val resetPasswordButton: String = "पासवर्ड रीसेट करें"

  override val choosePasswordButton: String = "चुनें और साइन इन करें"

  override val needAccountButton: String = "मुझे खाता चाहिए"

  override val forgotPasswordButton: String = "पासवर्ड भूल गए?"

  override val backToSignInButton: String = "साइन इन पर वापस जाएँ"

  override val sendResetLinkButton: String = "लिंक भेजें"

  override val useRecoveryCodeButton: String =
    "इसके बजाय रिकवरी कोड का उपयोग करें"

  override val useEmailButton: String = "इसके बजाय ईमेल पते का उपयोग करें"

  override val continueButton: String = "जारी रखें"

  override val continueAsGuestButton: String = "अतिथि के रूप में जारी रखें"

  override val confirmAddressButton: String = "ईमेल पते की पुष्टि करें"

  override def atLeastCharacters(count: Int): String = s"कम से कम $count अक्षर।"
