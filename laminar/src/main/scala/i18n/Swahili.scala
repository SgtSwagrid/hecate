package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Swahili. */
object Swahili extends SignInWording:

  override val signInNote: String = "Ingia ili kuendelea."

  override val createAccountNote: String = "Fungua akaunti ili kuanza."

  override val useRecoveryCodeNote: String =
    "Tumia mojawapo ya misimbo yako ya urejeshaji kuchagua nenosiri jipya."

  override val forgotPasswordNote: String =
    "Weka anwani ya barua pepe ya akaunti yako, nasi tutakutumia kiungo cha kuchagua nenosiri jipya."

  override val choosePasswordNote: String =
    "Nenosiri lako liliwekwa na mtu mwingine. Chagua lako mwenyewe, tofauti na hilo, ili uingie."

  override val invitedNote: String =
    "Umealikwa. Ingia, au endelea kama mgeni bila akaunti."

  override val guestNote: String =
    "Endelea bila akaunti. Aliyekualika ataona jina utakaloweka."

  override val chooseNewPasswordNote: String =
    "Chagua nenosiri jipya la akaunti yako."

  override val confirmingEmailNote: String =
    "Inathibitisha anwani yako ya barua pepe…"

  override val confirmAddressNote: String =
    "Thibitisha anwani hii ya barua pepe ikiwa tu uliomba kuitumia kwa akaunti yako."

  override val usernameLabel: String = "Jina la mtumiaji"

  override val recoveryCodeLabel: String = "Msimbo wa urejeshaji"

  override val passwordLabel: String = "Nenosiri"

  override val newPasswordLabel: String = "Nenosiri jipya"

  override val emailLabel: String = "Anwani ya barua pepe"

  override val yourNameLabel: String = "Jina lako"

  override val capsLockOn: String = "Caps Lock imewashwa."

  override val workingButton: String = "Inashughulikia…"

  override val signInButton: String = "Ingia"

  override val createAccountButton: String = "Fungua akaunti"

  override val resetPasswordButton: String = "Weka nenosiri jipya"

  override val choosePasswordButton: String = "Chagua na uingie"

  override val needAccountButton: String = "Nahitaji akaunti"

  override val forgotPasswordButton: String = "Umesahau nenosiri?"

  override val backToSignInButton: String = "Rudi kwenye kuingia"

  override val sendResetLinkButton: String = "Tuma kiungo"

  override val useRecoveryCodeButton: String =
    "Tumia msimbo wa urejeshaji badala yake"

  override val useEmailButton: String =
    "Tumia anwani yako ya barua pepe badala yake"

  override val continueButton: String = "Endelea"

  override val continueAsGuestButton: String = "Endelea kama mgeni"

  override val confirmAddressButton: String = "Thibitisha anwani ya barua pepe"

  override def atLeastCharacters(count: Int): String = s"Angalau herufi $count."
