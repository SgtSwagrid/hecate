package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Bengali. */
object Bengali extends SignInWording:

  override val signInNote: String = "চালিয়ে যেতে সাইন ইন করুন।"

  override val createAccountNote: String =
    "শুরু করতে একটি অ্যাকাউন্ট তৈরি করুন।"

  override val useRecoveryCodeNote: String =
    "নতুন পাসওয়ার্ড বেছে নিতে আপনার একটি রিকভারি কোড ব্যবহার করুন।"

  override val forgotPasswordNote: String =
    "আপনার অ্যাকাউন্টের ইমেল ঠিকানা লিখুন, আমরা আপনাকে নতুন পাসওয়ার্ড বেছে নেওয়ার জন্য একটি লিংক পাঠাব।"

  override val choosePasswordNote: String =
    "আপনার পাসওয়ার্ড অন্য কেউ সেট করেছেন। সাইন ইন করতে নিজের একটি পাসওয়ার্ড বেছে নিন, যা সেটির থেকে আলাদা।"

  override val invitedNote: String =
    "আপনাকে আমন্ত্রণ জানানো হয়েছে। সাইন ইন করুন, অথবা অ্যাকাউন্ট ছাড়াই অতিথি হিসেবে চালিয়ে যান।"

  override val guestNote: String =
    "অ্যাকাউন্ট ছাড়াই চালিয়ে যান। যিনি আপনাকে আমন্ত্রণ জানিয়েছেন, তিনি আপনার দেওয়া নামটি দেখতে পাবেন।"

  override val chooseNewPasswordNote: String =
    "আপনার অ্যাকাউন্টের জন্য একটি নতুন পাসওয়ার্ড বেছে নিন।"

  override val confirmingEmailNote: String =
    "আপনার ইমেল ঠিকানা নিশ্চিত করা হচ্ছে…"

  override val confirmAddressNote: String =
    "আপনার অ্যাকাউন্টের জন্য এই ইমেল ঠিকানা ব্যবহারের অনুরোধ আপনি করে থাকলে তবেই এটি নিশ্চিত করুন।"

  override val usernameLabel: String = "ব্যবহারকারীর নাম"

  override val recoveryCodeLabel: String = "রিকভারি কোড"

  override val passwordLabel: String = "পাসওয়ার্ড"

  override val newPasswordLabel: String = "নতুন পাসওয়ার্ড"

  override val emailLabel: String = "ইমেল ঠিকানা"

  override val yourNameLabel: String = "আপনার নাম"

  override val capsLockOn: String = "Caps Lock চালু আছে।"

  override val workingButton: String = "প্রক্রিয়া চলছে…"

  override val signInButton: String = "সাইন ইন করুন"

  override val createAccountButton: String = "অ্যাকাউন্ট তৈরি করুন"

  override val resetPasswordButton: String = "পাসওয়ার্ড রিসেট করুন"

  override val choosePasswordButton: String = "বেছে নিয়ে সাইন ইন করুন"

  override val needAccountButton: String = "আমার একটি অ্যাকাউন্ট দরকার"

  override val forgotPasswordButton: String = "পাসওয়ার্ড ভুলে গেছেন?"

  override val backToSignInButton: String = "সাইন ইনে ফিরে যান"

  override val sendResetLinkButton: String = "লিংক পাঠান"

  override val useRecoveryCodeButton: String =
    "এর বদলে রিকভারি কোড ব্যবহার করুন"

  override val useEmailButton: String = "এর বদলে ইমেল ঠিকানা ব্যবহার করুন"

  override val continueButton: String = "চালিয়ে যান"

  override val continueAsGuestButton: String = "অতিথি হিসেবে চালিয়ে যান"

  override val confirmAddressButton: String = "ইমেল ঠিকানা নিশ্চিত করুন"

  override def atLeastCharacters(count: Int): String = s"অন্তত $count অক্ষর।"
